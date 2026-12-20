package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique.Strike;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import net.minecraft.nbt.CompoundTag;

/** World-space dimensions shared by the server's hit tests and client telegraphs. */
public final class MountedRanges {
    public enum Key {
        PHYSICAL_HEIGHT(4.6, 0.25, 12.0),
        SPIT_HEIGHT(2.5, 0.25, 10.0),
        SWEEP_RADIUS(10.8, 0.5, 32.0),
        SWEEP_HALF_ANGLE(78.0, 5.0, 180.0),
        BACKSWING_RADIUS(11.0, 0.5, 32.0),
        BACKSWING_HALF_ANGLE(88.0, 5.0, 180.0),
        CHASE_RADIUS(4.2, 0.25, 16.0),
        SLAM_RADIUS(3.0, 0.25, 16.0),
        SLAM_REACH(13.0, 2.0, 48.0),
        CRUSH_RADIUS(4.3, 0.25, 16.0),
        CRUSH_REACH(13.5, 2.0, 48.0),
        COUNTER_RADIUS(8.4, 0.5, 32.0),
        COUNTER_HALF_ANGLE(94.0, 5.0, 180.0),
        WIDE_COUNTER_RADIUS(12.4, 0.5, 32.0),
        WIDE_COUNTER_HALF_ANGLE(115.0, 5.0, 180.0),
        GLIDE_RADIUS(4.1, 0.25, 16.0),
        CUTBACK_RADIUS(3.9, 0.25, 16.0),
        HOOK_RADIUS(10.5, 0.5, 32.0),
        HOOK_HALF_ANGLE(110.0, 5.0, 180.0),
        SPIT_RADIUS(2.5, 0.25, 16.0),
        SPIT_REACH(38.0, 3.5, 60.0),
        BREAKOUT_RADIUS(4.0, 0.25, 16.0),
        REENTRY_RADIUS(4.2, 0.25, 16.0),
        WHIRL_FIRST_RADIUS(10.5, 0.5, 32.0),
        WHIRL_FIRST_HALF_ANGLE(110.0, 5.0, 180.0),
        WHIRL_SECOND_RADIUS(11.5, 0.5, 32.0),
        WHIRL_SECOND_HALF_ANGLE(135.0, 5.0, 180.0),
        WHIRL_FINISH_RADIUS(12.6, 0.5, 32.0),
        WHIRL_FINISH_HALF_ANGLE(100.0, 5.0, 180.0),
        SPLIT_IMPACT_RADIUS(7.0, 0.5, 32.0),
        ROLL_RADIUS(4.5, 0.25, 16.0),
        CHARGE_RADIUS(3.2, 0.25, 16.0),
        FINISH_RADIUS(11.2, 0.5, 32.0),
        FINISH_HALF_ANGLE(80.0, 5.0, 180.0),
        OUTBOUND_RADIUS(2.2, 0.25, 12.0),
        RETURNING_RADIUS(2.1, 0.25, 12.0),
        RUSH_THROW_RADIUS(4.0, 0.25, 16.0),
        STOMP_RADIUS(6.25, 0.5, 32.0),
        PUNISH_RADIUS(3.6, 0.25, 16.0),
        PUNISH_REACH(14.5, 2.0, 48.0),
        PULSE_WIDTH(2.2, 0.25, 8.0),
        PULSE_HEIGHT(0.9, 0.25, 5.0),
        UNDERTOW_WIDTH(2.3, 0.25, 8.0),
        UNDERTOW_HEIGHT(0.9, 0.25, 5.0),
        UNDERTOW_GAP_HALF_ANGLE(22.5, 5.0, 60.0),
        FAN_WIDTH(2.1, 0.25, 8.0),
        FAN_HEIGHT(0.9, 0.25, 5.0),
        FAN_HALF_ANGLE(70.0, 25.0, 85.0),
        FAN_CHANNEL_HALF_WIDTH(2.5, 0.5, 8.0);

        private final double defaultValue, min, max;
        private final String key;

        Key(double defaultValue, double min, double max) {
            this.defaultValue = defaultValue;
            this.min = min;
            this.max = max;
            this.key = name().toLowerCase(Locale.ROOT);
        }

        public double defaultValue() { return defaultValue; }
        public double min() { return min; }
        public double max() { return max; }
        public String key() { return key; }
    }

    public static final MountedRanges DEFAULTS = read(Key::defaultValue);
    private final EnumMap<Key, Double> values;
    private final EnumMap<Move, Strike[]> attacks;
    private final double gapSlope;
    private final double fanSlope;

    public MountedRanges(Map<Key, Double> values) {
        this.values = new EnumMap<>(Key.class);
        for (Key key : Key.values()) {
            Double value = values.get(key);
            if (value == null || !Double.isFinite(value) || value < key.min || value > key.max) {
                throw new IllegalArgumentException("Invalid mounted hitbox " + key.key);
            }
            this.values.put(key, value);
        }
        attacks = MountedTechnique.build(this);
        gapSlope = Math.tan(angle(Key.UNDERTOW_GAP_HALF_ANGLE));
        fanSlope = Math.tan(angle(Key.FAN_HALF_ANGLE));
    }

    public static MountedRanges read(ToDoubleFunction<Key> source) {
        var values = new EnumMap<Key, Double>(Key.class);
        for (Key key : Key.values()) values.put(key, source.applyAsDouble(key));
        return new MountedRanges(values);
    }

    public double get(Key key) { return values.get(key); }
    public double angle(Key key) { return Math.toRadians(get(key)); }
    double gapSlope() { return gapSlope; }
    double fanSlope() { return fanSlope; }

    public double waveHeight(Move move) {
        return get(move == Move.UNDERTOW ? Key.UNDERTOW_HEIGHT : move == Move.FAN ? Key.FAN_HEIGHT : Key.PULSE_HEIGHT);
    }

    public double waveWidth(Move move) {
        return get(move == Move.UNDERTOW ? Key.UNDERTOW_WIDTH : move == Move.FAN ? Key.FAN_WIDTH : Key.PULSE_WIDTH);
    }

    public double relayRadius(boolean returning) {
        return get(returning ? Key.RETURNING_RADIUS : Key.OUTBOUND_RADIUS);
    }

    /** The active strike or the next one to warn for. No allocations on the tick or render path. */
    public Strike strike(Move move, int tick) {
        Strike[] strikes = attacks.get(move);
        if (strikes != null) {
            for (Strike strike : strikes) if (tick < strike.end()) return strike;
        }
        return null;
    }

    /** Only changed values go over the wire. A reset to defaults sends an empty tag. */
    CompoundTag encode() {
        var data = new CompoundTag();
        values.forEach((key, value) -> {
            if (value != key.defaultValue) data.putDouble(key.key, value);
        });
        return data;
    }

    static MountedRanges decode(CompoundTag data) {
        if (data.isEmpty()) return DEFAULTS;
        return read(key -> data.contains(key.key) ? data.getDouble(key.key) : key.defaultValue);
    }

    @Override public boolean equals(Object other) {
        return other instanceof MountedRanges ranges && values.equals(ranges.values);
    }

    @Override public int hashCode() { return values.hashCode(); }
}
