package com.tonywww.elder_bosses.client.indicator;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.client.state.ClientIndicatorStateStore;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.ArrayList;
import java.util.OptionalDouble;
import java.util.Map;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.Set;

public final class ClientIndicatorRenderer {
    private static final double FILL_OPACITY_MULTIPLIER = 0.34;
    private static final RenderType TRANSLUCENT_FILLS = IndicatorRenderType.createTranslucentFills(false);
    private static final RenderType CONSORT_FILLS = IndicatorRenderType.createTranslucentFills(true);
    private static final RenderType GUARD_CUE = IndicatorRenderType.createGuardCue();
    private record GeometryKey(String id,IndicatorSnapshotPacket.ShapeType shape,IndicatorSnapshotPacket.Point anchor,
                               float yaw,List<Float> ranges,List<IndicatorSnapshotPacket.Point> path,int segments,boolean flat,boolean persistent) {}
    private static final Map<GeometryKey,ClientIndicatorGeometry.Mesh> GEOMETRY = new HashMap<>();
    private static final Map<IndicatorSnapshotPacket,ClientIndicatorGeometry.Mesh> FRAME_GEOMETRY = new IdentityHashMap<>();
    private static final Set<GeometryKey> USED_GEOMETRY = new HashSet<>();

    private ClientIndicatorRenderer() {
    }

    public static void clear() {
        GEOMETRY.clear();FRAME_GEOMETRY.clear();USED_GEOMETRY.clear();
    }

    public static void render(
            PoseStack poseStack,
            Camera camera,
            long gameTick,
            float partialTick,
            ElderBossesCommonConfig.IndicatorValues config
    ) {
        FRAME_GEOMETRY.clear();USED_GEOMETRY.clear();
        Vec3 cameraPosition = camera.getPosition();
        double renderDistanceSquared = config.renderDistance() * config.renderDistance();
        List<IndicatorSnapshotPacket> snapshots = java.util.stream.Stream.concat(ClientIndicatorStateStore
            .activeSnapshots(gameTick, partialTick).stream(),
                config.rangeEnabled(true)
                        ? com.tonywww.elder_bosses.client.vfx.ClientConsortGreatLight.indicators(gameTick,partialTick,config.renderDistance()).stream()
                        : java.util.stream.Stream.empty())
                .filter(snapshot -> config.rangeEnabled(isConsort(snapshot)) || snapshot.instantGuardCue())
                .filter(snapshot -> distanceSquared(cameraPosition, snapshot.anchor()) <= renderDistanceSquared)
                .toList();
        // Aeonia sends an instantaneous bloom and a pool with the same footprint.
        // Keep both effect clocks, but draw their common boundary only once.
        if (snapshots.stream().anyMatch(s -> s.indicatorId().endsWith(":scarlet_aeonia:explosion"))) {
            var all = snapshots;
            snapshots = all.stream().filter(s -> {
                if (!s.indicatorId().endsWith(":scarlet_aeonia:explosion")) return true;
                String zone = s.indicatorId().substring(0, s.indicatorId().lastIndexOf(':')) + ":rot_zone";
                return all.stream().noneMatch(other -> other.bossEntityId() == s.bossEntityId()
                        && other.indicatorId().equals(zone) && other.anchor().equals(s.anchor())
                        && other.ranges().equals(s.ranges()));
            }).toList();
        }
        if (snapshots.size() > config.maxActiveIndicators()) {
            // Great Light is generated locally, outside the network snapshot budget.
            var player = Minecraft.getInstance().player;
            Vec3 feet = player == null ? cameraPosition : player.position();
            snapshots = snapshots.stream().sorted(java.util.Comparator
                    .comparingInt((IndicatorSnapshotPacket s) -> priority(s, feet, gameTick))
                    .thenComparingLong(IndicatorSnapshotPacket::activeTick)
                    .thenComparingDouble(s -> distanceSquared(feet, s.anchor())))
                    .limit(config.maxActiveIndicators()).toList();
        }
        if (snapshots.isEmpty()) {
            GEOMETRY.clear();
            return;
        }
        double now = gameTick + (double) Math.max(0, Math.min(1, partialTick));
        List<Warning> consort = new ArrayList<>();
        List<Warning> regular = new ArrayList<>();
        for (var snapshot : snapshots) {
            Warning warning = Warning.at(snapshot, gameTick, now);
            if (isConsort(snapshot)) consort.add(warning);
            else if (snapshot.indicatorId().contains(":waterfowl_dance:")) addFlurry(regular, warning);
            else regular.add(warning);
        }

        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        poseStack.pushPose();
        poseStack.translate(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
        try {
            drawFills(poseStack.last(), buffers, regular, gameTick, config, false);
            buffers.endBatch(TRANSLUCENT_FILLS);
            if (config.rangeEnabled(false)) drawArt(poseStack.last(), buffers, regular, config, false);
            // NO_DEPTH_TEST may leave the current GL state untouched. Disable it across the actual flush.
            RenderSystem.disableDepthTest();
            drawFills(poseStack.last(), buffers, consort, gameTick, config, true);
            buffers.endBatch(CONSORT_FILLS);
            if (config.rangeEnabled(true)) drawArt(poseStack.last(), buffers, consort, config, true);
            drawGuardCues(poseStack.last(), buffers, consort, gameTick, config);
        } finally {
            // Retain only geometry used by this frame; never retain entities or expired warnings.
            GEOMETRY.keySet().retainAll(USED_GEOMETRY);FRAME_GEOMETRY.clear();USED_GEOMETRY.clear();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            poseStack.popPose();
        }
    }

    private static ClientIndicatorGeometry.Mesh geometry(IndicatorSnapshotPacket snapshot,int segments,boolean flat) {
        var mesh=FRAME_GEOMETRY.get(snapshot);if(mesh!=null) return mesh;
        var key=new GeometryKey(snapshot.indicatorId(),snapshot.shapeType(),snapshot.anchor(),snapshot.directionYawDegrees(),
                snapshot.ranges(),snapshot.pathPoints(),segments,flat,snapshot.state()==IndicatorSnapshotPacket.IndicatorState.PERSISTENT);
        USED_GEOMETRY.add(key);
        mesh=GEOMETRY.computeIfAbsent(key,k->{
            var result=ClientIndicatorGeometry.create(snapshot,segments);
            return flat?ClientIndicatorGeometry.flat(result,snapshot.anchor().y()):result;
        });
        FRAME_GEOMETRY.put(snapshot,mesh);return mesh;
    }

    private static boolean isConsort(IndicatorSnapshotPacket snapshot) {
        var level = Minecraft.getInstance().level;
        return level != null && level.getEntity(snapshot.bossEntityId()) instanceof PromisedConsortEntity;
    }

    private record Warning(IndicatorSnapshotPacket snapshot, IndicatorProgress progress, float visibility) {
        static Warning at(IndicatorSnapshotPacket s, long tick, double now) {
            float opacity = ClientIndicatorRenderer.visibility(s, tick);
            // The light's expanding rim is already in flight. Its disk owns the countdown.
            if (expired(s, tick) || s.indicatorId().endsWith(":front")) {
                return new Warning(s, IndicatorProgress.ACTIVE, opacity);
            }
            var clock = ClientIndicatorStateStore.windup(s);
            var progress = clock.sample(now);
            if (progress.active()) return new Warning(s, progress, opacity);
            // A lock or a promotion from NEXT to CURRENT must not flash the outline.
            float strength = clock.strength(now) * (float) (0.72 + 0.28 * progress.fill());
            return new Warning(s, progress, strength);
        }

        int fillColor() {
            if (progress.red()) return IndicatorProgress.RED_RGB;
            return progress.fill() < 1 ? IndicatorProgress.WARM_RGB : snapshot.styleRole().rgb();
        }

        double fillOpacity() {
            if (progress.red()) return 0.87;
            if (progress.fill() < 1) {
                return 0.70 * visibility;
            }
            return visibility * (dangerous(snapshot) ? FILL_OPACITY_MULTIPLIER : 0.21);
        }
    }

    /** Consecutive slashes can have the very same circle. Show one advancing rim for the next impact. */
    private static void addFlurry(List<Warning> warnings, Warning next) {
        var s = next.snapshot();
        for (int i = warnings.size() - 1; i >= 0; i--) {
            Warning existing = warnings.get(i);
            var old = existing.snapshot();
            if (old.bossEntityId() != s.bossEntityId()) break;
            if (s.shapeType() != IndicatorSnapshotPacket.ShapeType.CIRCLE || old.shapeType() != s.shapeType()
                    || !old.anchor().equals(s.anchor()) || !old.ranges().equals(s.ranges())
                    || !old.indicatorId().contains(":waterfowl_dance:")) continue;
            boolean replace = existing.progress().active()
                    ? !next.progress().active() || s.activeTick() > old.activeTick()
                    : !next.progress().active() && s.activeTick() < old.activeTick();
            if (replace) warnings.set(i, next);
            return;
        }
        warnings.add(next);
    }

    private static void drawArt(PoseStack.Pose pose, MultiBufferSource.BufferSource buffers,
                                List<Warning> warnings, ElderBossesCommonConfig.IndicatorValues config,
                                boolean consort) {
        if (warnings.isEmpty()) return;
        IndicatorArt art = new IndicatorArt();
        for (var warning : warnings) {
            var s = warning.snapshot();
            float strength = warning.visibility();
            if (strength <= 0) continue;
            var mesh = geometry(s, config.maxSegmentsPerShape(), consort);
            IndicatorPattern.decorate(art, s, mesh, warning.progress(), alpha(strength, config.opacity() * 1.72));
        }
        art.draw(pose, buffers, config.surfaceOffset(), consort, config.occludedOutlineOpacityMultiplier());
    }

    private static void drawGuardCues(PoseStack.Pose pose, MultiBufferSource.BufferSource buffers,
                                      List<Warning> warnings, long tick, ElderBossesCommonConfig.IndicatorValues config) {
        VertexConsumer out = null;
        for (var warning : warnings) {
            var s = warning.snapshot();
            if (!s.instantGuardCue()) continue;
            if (out == null) out = buffers.getBuffer(GUARD_CUE);
            drawInstantGuardCue(out, pose, s, tick, alpha(visibility(s, tick), config.opacity()*1.65), config.surfaceOffset());
        }
        if (out != null) buffers.endBatch(GUARD_CUE);
    }

    private static void drawFills(
            PoseStack.Pose pose,
            MultiBufferSource.BufferSource buffers,
            List<Warning> snapshots,
            long gameTick,
            ElderBossesCommonConfig.IndicatorValues config,
            boolean promisedConsort
    ) {
        if (!config.rangeEnabled(promisedConsort)) return;
        VertexConsumer consumer = buffers.getBuffer(promisedConsort ? CONSORT_FILLS : TRANSLUCENT_FILLS);
        for (Warning warning : snapshots) {
            var snapshot = warning.snapshot();
            double progress = warning.progress().fill();
            if (progress <= 0 || expired(snapshot, gameTick) || snapshot.indicatorId().endsWith(":front")
                    || snapshot.semantic() == IndicatorSnapshotPacket.Semantic.MOVEMENT && warning.progress().active()) continue;
            var mesh = geometry(snapshot, config.maxSegmentsPerShape(), promisedConsort);
            int alpha = alpha(1, config.opacity() * warning.fillOpacity());
            int rgb = warning.fillColor();
            for (var quad : mesh.fills()) {
                double t = quad.fraction(progress);
                if (t <= 0) continue;
                fillVertex(consumer, pose, quad.first(), rgb, alpha, config.surfaceOffset());
                fillVertex(consumer, pose, quad.second(), rgb, alpha, config.surfaceOffset());
                fillVertex(consumer, pose, quad.second().towards(quad.third(), t), rgb, alpha, config.surfaceOffset());
                fillVertex(consumer, pose, quad.first().towards(quad.fourth(), t), rgb, alpha, config.surfaceOffset());
            }
        }
    }

    private static void drawInstantGuardCue(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            IndicatorSnapshotPacket snapshot,
            long gameTick,
            int alpha,
            double surfaceOffset
    ) {
        long cueStartTick = snapshot.lockTick();
        if (gameTick < cueStartTick || gameTick >= snapshot.activeTick()) {
            return;
        }
        long cueDuration = snapshot.activeTick() - cueStartTick;
        if (cueDuration <= 0L) {
            return;
        }
        long elapsedTicks = gameTick - cueStartTick;
        double pulseProgress = (double) elapsedTicks * snapshot.cuePulseCount() / cueDuration;
        double pulsePhase = pulseProgress - Math.floor(pulseProgress);
        double radius = 0.55 + 0.25 * (1.0 - pulsePhase);
        int pulseAlpha = Math.max(
                1,
                (int) Math.round(alpha * (0.45 + 0.55 * (1.0 - pulsePhase)))
        );
        ClientIndicatorGeometry.Vertex center = new ClientIndicatorGeometry.Vertex(
                snapshot.anchor().x(),
                snapshot.anchor().y(),
                snapshot.anchor().z()
        );
        ClientIndicatorGeometry.Vertex west = new ClientIndicatorGeometry.Vertex(
                center.x() - radius,
                center.y(),
                center.z()
        );
        ClientIndicatorGeometry.Vertex east = new ClientIndicatorGeometry.Vertex(
                center.x() + radius,
                center.y(),
                center.z()
        );
        ClientIndicatorGeometry.Vertex north = new ClientIndicatorGeometry.Vertex(
                center.x(),
                center.y(),
                center.z() - radius
        );
        ClientIndicatorGeometry.Vertex south = new ClientIndicatorGeometry.Vertex(
                center.x(),
                center.y(),
                center.z() + radius
        );
        double yaw = Math.toRadians(snapshot.directionYawDegrees());
        double directionX = -Math.sin(yaw);
        double directionZ = Math.cos(yaw);
        ClientIndicatorGeometry.Vertex weaponBase = new ClientIndicatorGeometry.Vertex(
            center.x() - directionX * 0.35,
            center.y(),
            center.z() - directionZ * 0.35
        );
        ClientIndicatorGeometry.Vertex weaponTip = new ClientIndicatorGeometry.Vertex(
            center.x() + directionX * (1.6 + radius * 0.5),
            center.y(),
            center.z() + directionZ * (1.6 + radius * 0.5)
        );
        drawLine(consumer, pose, west, east, snapshot.cueRgb(), pulseAlpha, surfaceOffset);
        drawLine(consumer, pose, north, south, snapshot.cueRgb(), pulseAlpha, surfaceOffset);
        drawLine(
            consumer,
            pose,
            weaponBase,
            weaponTip,
            snapshot.cueRgb(),
            pulseAlpha,
            surfaceOffset
        );
    }

    private static double distanceSquared(Vec3 position, IndicatorSnapshotPacket.Point anchor) {
        double deltaX = position.x - anchor.x();
        double deltaY = position.y - anchor.y();
        double deltaZ = position.z - anchor.z();
        return deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
    }

    private static int alpha(float visibility, double opacity) {
        return Math.max(0, Math.min(255, (int) Math.round(255.0 * visibility * opacity)));
    }

    private static int priority(IndicatorSnapshotPacket s, Vec3 feet, long tick) {
        if (expired(s, tick)) return 6;
        if (s.semantic() == IndicatorSnapshotPacket.Semantic.MOVEMENT) return 5;
        if (!dangerous(s)) return s.state() == IndicatorSnapshotPacket.IndicatorState.IMMINENT ? 2
                : s.slot() == IndicatorSnapshotPacket.SegmentSlot.NEXT ? 4 : 3;
        // At peak rain density a large active area may have a much more distant center.
        if (s.shapeType() == IndicatorSnapshotPacket.ShapeType.CIRCLE || s.shapeType() == IndicatorSnapshotPacket.ShapeType.ZONE) {
            double dx = feet.x - s.anchor().x(), dz = feet.z - s.anchor().z(), radius = s.ranges().get(0);
            if (dx * dx + dz * dz <= radius * radius) return 0;
        }
        return 1;
    }

    private static boolean dangerous(IndicatorSnapshotPacket snapshot) {
        return snapshot.state() == IndicatorSnapshotPacket.IndicatorState.ACTIVE
                || snapshot.state() == IndicatorSnapshotPacket.IndicatorState.PERSISTENT;
    }

    private static boolean expired(IndicatorSnapshotPacket snapshot, long tick) {
        return tick >= snapshot.endTick() || snapshot.state() == IndicatorSnapshotPacket.IndicatorState.EXPIRED;
    }

    private static float visibility(IndicatorSnapshotPacket snapshot, long gameTick) {
        boolean expired = snapshot.state() == IndicatorSnapshotPacket.IndicatorState.EXPIRED
                || gameTick >= snapshot.endTick();
        float stateVisibility = expired ? 0.32F : switch (snapshot.state()) {
            case TRACKING -> 0.48F;
            case LOCKED -> 0.68F;
            case IMMINENT -> 0.88F;
            case ACTIVE -> 1.0F;
            case PERSISTENT -> 0.72F;
            case EXPIRED -> throw new IllegalStateException("expired state was handled above");
        };
        if (expired) {
            long elapsedFadeTicks = Math.max(0L, gameTick - snapshot.endTick());
            float fade = Math.max(
                    0.0F,
                    (IndicatorSnapshotPacket.EXPIRED_FADE_TICKS - elapsedFadeTicks)
                            / (float) IndicatorSnapshotPacket.EXPIRED_FADE_TICKS
            );
            stateVisibility *= fade;
        }
        return !dangerous(snapshot) && snapshot.slot() == IndicatorSnapshotPacket.SegmentSlot.NEXT
                ? stateVisibility * 0.55F
                : stateVisibility;
    }

    private static void fillVertex(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            ClientIndicatorGeometry.Vertex vertex,
            int rgb,
            int alpha,
            double surfaceOffset
    ) {
        int red = rgb >> 16 & 0xFF;
        int green = rgb >> 8 & 0xFF;
        int blue = rgb & 0xFF;
        PlatformVertexConsumer.addPositionColor(
            consumer,
            pose,
            (float) vertex.x(),
            (float) (vertex.y() + surfaceOffset),
            (float) vertex.z(),
            red,
            green,
            blue,
            alpha
        );
    }

        private static void drawLine(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            ClientIndicatorGeometry.Vertex from,
            ClientIndicatorGeometry.Vertex to,
            int rgb,
            int alpha,
            double surfaceOffset
        ) {
        double deltaX = to.x() - from.x();
        double deltaY = to.y() - from.y();
        double deltaZ = to.z() - from.z();
        double length = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        if (length == 0.0) {
            return;
        }
        float normalX = (float) (deltaX / length);
        float normalY = (float) (deltaY / length);
        float normalZ = (float) (deltaZ / length);
        lineVertex(consumer, pose, from, rgb, alpha, normalX, normalY, normalZ, surfaceOffset);
        lineVertex(consumer, pose, to, rgb, alpha, normalX, normalY, normalZ, surfaceOffset);
        }

        private static void lineVertex(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            ClientIndicatorGeometry.Vertex vertex,
            int rgb,
            int alpha,
            float normalX,
            float normalY,
            float normalZ,
            double surfaceOffset
    ) {
        int red = rgb >> 16 & 0xFF;
        int green = rgb >> 8 & 0xFF;
        int blue = rgb & 0xFF;
        PlatformVertexConsumer.addPositionColorNormal(
            consumer,
            pose,
            (float) vertex.x(),
            (float) (vertex.y() + surfaceOffset),
            (float) vertex.z(),
            red,
            green,
            blue,
            alpha,
            normalX,
            normalY,
            normalZ
        );
    }

    private static final class IndicatorRenderType extends RenderType {
        private IndicatorRenderType(
                String name,
                VertexFormat format,
                VertexFormat.Mode mode,
                int bufferSize,
                boolean affectsCrumbling,
                boolean sortOnUpload,
                Runnable setupState,
                Runnable clearState
        ) {
            super(
                    name,
                    format,
                    mode,
                    bufferSize,
                    affectsCrumbling,
                    sortOnUpload,
                    setupState,
                    clearState
            );
        }

        private static RenderType createTranslucentFills(boolean throughWalls) {
            return RenderType.create(
                throughWalls ? "elder_bosses_consort_indicator_fills" : "elder_bosses_indicator_translucent_fills",
                DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS,
                256,
                false,
                true,
                CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(throughWalls ? NO_DEPTH_TEST : LEQUAL_DEPTH_TEST)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(true)
            );
        }

        private static RenderType createGuardCue() {
            return RenderType.create(
                    "elder_bosses_instant_guard",
                    DefaultVertexFormat.POSITION_COLOR_NORMAL,
                    VertexFormat.Mode.LINES,
                    256,
                    false,
                    false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_LINES_SHADER)
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(NO_DEPTH_TEST)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setLineState(new LineStateShard(OptionalDouble.of(2.75)))
                            .createCompositeState(false)
            );
        }
    }
}
