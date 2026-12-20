package com.tonywww.elder_bosses.client.state;

import com.tonywww.elder_bosses.client.indicator.IndicatorWindup;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ClientIndicatorStateStore {
    private static final Map<IndicatorKey, IndicatorHistory> SNAPSHOTS = new LinkedHashMap<>();
    private static int maxActiveIndicators = Integer.MAX_VALUE;
    private static long renderTick = Long.MIN_VALUE;
    private static int renderPartialBits;
    private static List<IndicatorSnapshotPacket> renderSnapshots = List.of();

    private ClientIndicatorStateStore() {
    }

    public static boolean update(IndicatorSnapshotPacket snapshot, long gameTick) {
        Objects.requireNonNull(snapshot, "snapshot");
        removePastRetention(gameTick);
        IndicatorKey key = new IndicatorKey(snapshot.bossEntityId(), snapshot.indicatorId());
        if (gameTick >= 0L && pastRetention(snapshot, gameTick)) {
            if (SNAPSHOTS.remove(key) != null) invalidateRenderSnapshots();
            return false;
        }
        IndicatorHistory previousHistory = SNAPSHOTS.get(key);
        SNAPSHOTS.put(key, previousHistory == null || previousHistory.current.activeTick() != snapshot.activeTick()
                || previousHistory.current.state() == IndicatorSnapshotPacket.IndicatorState.EXPIRED
            ? IndicatorHistory.initial(snapshot, gameTick)
            : previousHistory.advance(snapshot, gameTick));
        invalidateRenderSnapshots();
        trimToCapacity(gameTick);
        return SNAPSHOTS.containsKey(key);
    }

    public static void setMaxActiveIndicators(int maximum, long gameTick) {
        maxActiveIndicators = Math.max(1, maximum);
        removePastRetention(gameTick);
        trimToCapacity(gameTick);
    }

    public static Optional<IndicatorSnapshotPacket> get(int bossEntityId, String indicatorId) {
        return Optional.ofNullable(SNAPSHOTS.get(new IndicatorKey(bossEntityId, indicatorId)))
                .map(IndicatorHistory::current);
    }

    public static boolean hasSnapshots() { return !SNAPSHOTS.isEmpty(); }

    /** Locally sampled Great Light has no network history. Use its cast clock directly. */
    public static IndicatorWindup windup(IndicatorSnapshotPacket snapshot) {
        var history = SNAPSHOTS.get(new IndicatorKey(snapshot.bossEntityId(), snapshot.indicatorId()));
        return history != null && history.current.activeTick() == snapshot.activeTick()
                ? history.windup : IndicatorWindup.from(snapshot, snapshot.startTick());
    }

    private static IndicatorWindup initialWindup(IndicatorSnapshotPacket snapshot, long received) {
        var clock = IndicatorWindup.from(snapshot, received);
        // In Waterfowl Dance several damage contacts belong to one burst.
        // Share the advancing rim only for the same circle in that action.
        // Keep the actual packets separate for parry cues, sounds and hits.
        int split = snapshot.indicatorId().indexOf(":waterfowl_dance:");
        if (split < 0 || snapshot.shapeType() != IndicatorSnapshotPacket.ShapeType.CIRCLE) return clock;
        String action = snapshot.indicatorId().substring(0, split + ":waterfowl_dance:".length());
        IndicatorHistory previous = null;
        for (var other : SNAPSHOTS.values()) {
            var old = other.current;
            if (old.bossEntityId() != snapshot.bossEntityId() || !old.indicatorId().startsWith(action)
                    || old.shapeType() != snapshot.shapeType() || old.activeTick() >= snapshot.activeTick()
                    || !old.ranges().equals(snapshot.ranges()) || !old.anchor().equals(snapshot.anchor())
                    || old.state() == IndicatorSnapshotPacket.IndicatorState.EXPIRED) continue;
            if (previous == null || previous.current.activeTick() < old.activeTick()) previous = other;
        }
        if (previous == null) return clock;
        if (clock.impact() - previous.current.activeTick() <= 5) return previous.windup;
        // A later, independent burst only becomes visible when the first rim clears.
        return new IndicatorWindup(Math.max(clock.start(), previous.current.activeTick()), clock.impact());
    }

    public static List<IndicatorSnapshotPacket> snapshots() {
        return SNAPSHOTS.values().stream()
                .map(IndicatorHistory::current)
                .toList();
    }

    public static List<IndicatorSnapshotPacket> activeSnapshots(long gameTick, float partialTick) {
        if (gameTick < 0L) {
            return List.of();
        }
        removePastRetention(gameTick);
        int partialBits = Float.floatToIntBits(partialTick);
        if (renderTick == gameTick && renderPartialBits == partialBits) return renderSnapshots;
        renderSnapshots = SNAPSHOTS.values().stream()
                .filter(history -> history.current().startTick() <= gameTick)
                .map(history -> history.snapshotForRender(gameTick, partialTick))
                .sorted(Comparator
                        .comparingInt(IndicatorSnapshotPacket::bossEntityId)
                        .thenComparing(IndicatorSnapshotPacket::indicatorId))
                .toList();
        renderTick = gameTick;
        renderPartialBits = partialBits;
        return renderSnapshots;
    }

    public static void remove(int bossEntityId, String indicatorId) {
        if (SNAPSHOTS.remove(new IndicatorKey(bossEntityId, indicatorId)) != null) invalidateRenderSnapshots();
    }

    public static void onTrackingEnd(int bossEntityId) {
        if (SNAPSHOTS.keySet().removeIf(key -> key.bossEntityId() == bossEntityId)) invalidateRenderSnapshots();
    }

    public static void onDimensionChanged() {
        clear();
    }

    public static void onDisconnect() {
        clear();
    }

    public static void clear() {
        SNAPSHOTS.clear();
        invalidateRenderSnapshots();
    }

    private static void invalidateRenderSnapshots() {
        renderTick = Long.MIN_VALUE;
        renderSnapshots = List.of();
    }

    private static void removePastRetention(long gameTick) {
        if (gameTick < 0L) {
            return;
        }
        if (SNAPSHOTS.entrySet().removeIf(entry -> pastRetention(entry.getValue().current(), gameTick))) invalidateRenderSnapshots();
    }

    private static boolean pastRetention(IndicatorSnapshotPacket snapshot, long gameTick) {
        long fadeEndTick = snapshot.endTick() > Long.MAX_VALUE
                - IndicatorSnapshotPacket.EXPIRED_FADE_TICKS
                ? Long.MAX_VALUE
                : snapshot.endTick() + IndicatorSnapshotPacket.EXPIRED_FADE_TICKS;
        return gameTick >= fadeEndTick;
    }

    private static void trimToCapacity(long gameTick) {
        Comparator<IndicatorSnapshotPacket> retentionPriority = Comparator
            .<IndicatorSnapshotPacket>comparingInt(
                snapshot -> phaseUrgency(snapshot, gameTick)
            )
                .thenComparing(Comparator.comparingLong(
                        IndicatorSnapshotPacket::activeTick
                ).reversed());
        while (SNAPSHOTS.size() > maxActiveIndicators) {
            Map.Entry<IndicatorKey, IndicatorHistory> leastUrgent = null;
            for (Map.Entry<IndicatorKey, IndicatorHistory> entry : SNAPSHOTS.entrySet()) {
                if (leastUrgent == null
                        || retentionPriority.compare(
                        entry.getValue().current(),
                        leastUrgent.getValue().current()
                ) < 0) {
                    leastUrgent = entry;
                }
            }
            if (leastUrgent == null) {
                return;
            }
            SNAPSHOTS.remove(leastUrgent.getKey());
            invalidateRenderSnapshots();
        }
    }

    private static int phaseUrgency(IndicatorSnapshotPacket snapshot, long gameTick) {
        if (gameTick >= 0L && gameTick >= snapshot.endTick()) {
            return 1;
        }
        return switch (snapshot.state()) {
            case ACTIVE, PERSISTENT -> 5;
            case IMMINENT -> 4;
            case LOCKED -> 3;
            case TRACKING -> 2;
            case EXPIRED -> 1;
        };
    }

    private static IndicatorSnapshotPacket interpolate(
            IndicatorSnapshotPacket previous,
            IndicatorSnapshotPacket current,
            double progress
    ) {
        List<Float> ranges = java.util.stream.IntStream.range(0, current.ranges().size())
                .mapToObj(index -> (float) lerp(
                        previous.ranges().get(index),
                        current.ranges().get(index),
                        progress
                ))
                .toList();
        List<IndicatorSnapshotPacket.Point> pathPoints = java.util.stream.IntStream
                .range(0, current.pathPoints().size())
                .mapToObj(index -> interpolatePoint(
                        previous.pathPoints().get(index),
                        current.pathPoints().get(index),
                        progress
                ))
                .toList();
        return new IndicatorSnapshotPacket(
                current.bossEntityId(),
                current.indicatorId(),
                current.slot(),
                current.styleRole(),
                current.semantic(),
                current.state(),
                current.shapeType(),
                interpolatePoint(previous.anchor(), current.anchor(), progress),
                interpolateYaw(previous.directionYawDegrees(), current.directionYawDegrees(), progress),
                ranges,
                pathPoints,
                current.startTick(),
                current.lockTick(),
                current.activeTick(),
                current.endTick(),
                current.instantGuardCue(),
                current.cuePulseCount(),
                current.cueRgb()
        );
    }

    private static IndicatorSnapshotPacket.Point interpolatePoint(
            IndicatorSnapshotPacket.Point previous,
            IndicatorSnapshotPacket.Point current,
            double progress
    ) {
        return new IndicatorSnapshotPacket.Point(
                lerp(previous.x(), current.x(), progress),
                lerp(previous.y(), current.y(), progress),
                lerp(previous.z(), current.z(), progress)
        );
    }

    private static float interpolateYaw(float previous, float current, double progress) {
        double delta = (current - previous) % 360.0;
        if (delta > 180.0) {
            delta -= 360.0;
        } else if (delta < -180.0) {
            delta += 360.0;
        }
        return (float) (previous + delta * progress);
    }

    private static double lerp(double previous, double current, double progress) {
        return previous + (current - previous) * progress;
    }

    private record IndicatorHistory(
            IndicatorSnapshotPacket previous,
            long previousReceivedTick,
            IndicatorSnapshotPacket current,
            long currentReceivedTick,
            IndicatorWindup windup
    ) {
        private static IndicatorHistory initial(IndicatorSnapshotPacket snapshot, long gameTick) {
            return new IndicatorHistory(null, gameTick, snapshot, gameTick, initialWindup(snapshot, gameTick));
        }

        private IndicatorHistory advance(IndicatorSnapshotPacket snapshot, long gameTick) {
            return new IndicatorHistory(current, currentReceivedTick, snapshot, gameTick, windup);
        }

        private IndicatorSnapshotPacket snapshotForRender(long gameTick, float partialTick) {
            if (gameTick >= current.endTick() || !canInterpolate()) {
                return current;
            }
            long intervalTicks = currentReceivedTick - previousReceivedTick;
            double renderTick = gameTick + Math.max(0.0F, Math.min(1.0F, partialTick));
            double progress = Math.max(
                    0.0,
                    Math.min(1.0, (renderTick - currentReceivedTick) / intervalTicks)
            );
            if (progress >= 1.0) {
                return current;
            }
            return interpolate(previous, current, progress);
        }

        private boolean canInterpolate() {
            return previous != null
                    && previousReceivedTick >= 0L
                    && currentReceivedTick > previousReceivedTick
                    && previous.state() == IndicatorSnapshotPacket.IndicatorState.TRACKING
                    && current.state() == IndicatorSnapshotPacket.IndicatorState.TRACKING
                    && previous.shapeType() == current.shapeType()
                    && previous.ranges().size() == current.ranges().size()
                    && previous.pathPoints().size() == current.pathPoints().size();
        }
    }

    private record IndicatorKey(int bossEntityId, String indicatorId) {
        private IndicatorKey {
            Objects.requireNonNull(indicatorId, "indicatorId");
        }
    }
}
