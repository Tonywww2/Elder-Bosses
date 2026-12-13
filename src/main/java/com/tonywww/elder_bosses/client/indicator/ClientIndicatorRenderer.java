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
    private static final RenderType MALENIA_BACKDROP = IndicatorRenderType.createConsortLines("malenia_backdrop", 6.0);
    private static final RenderType VISIBLE_LINES = IndicatorRenderType.createVisibleLines();
    private static final RenderType OCCLUDED_LINES = IndicatorRenderType.createOccludedLines();
    private static final RenderType CONSORT_BACKDROP = IndicatorRenderType.createConsortLines("backdrop", 5.0);
    private static final RenderType CONSORT_OUTLINE = IndicatorRenderType.createConsortLines("outline", 2.75);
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
                .filter(snapshot -> !(gameTick < snapshot.lockTick() && snapshot.startTick() < snapshot.lockTick()
                        && snapshot.indicatorId().contains(":scarlet_phantoms:phantom_")))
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
        List<IndicatorSnapshotPacket> consort = snapshots.stream().filter(ClientIndicatorRenderer::isConsort).toList();
        List<IndicatorSnapshotPacket> regular = snapshots.stream().filter(snapshot -> !isConsort(snapshot)).toList();

        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        poseStack.pushPose();
        poseStack.translate(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
        try {
            drawFills(poseStack.last(), buffers, regular, gameTick, config, false);
            drawFills(poseStack.last(), buffers, consort, gameTick, config, true);
            buffers.endBatch(TRANSLUCENT_FILLS);
            buffers.endBatch(CONSORT_FILLS);
            drawBorders(poseStack.last(), buffers, regular, MALENIA_BACKDROP, false, gameTick, config);
            buffers.endBatch(MALENIA_BACKDROP);
            drawBorders(poseStack.last(), buffers, regular, VISIBLE_LINES, false, gameTick, config);
            buffers.endBatch(VISIBLE_LINES);

            drawBorders(poseStack.last(), buffers, regular, OCCLUDED_LINES, true, gameTick, config);
            buffers.endBatch(OCCLUDED_LINES);
            drawConsortBorders(poseStack.last(), buffers, consort, gameTick, config);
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

    private static void drawConsortBorders(PoseStack.Pose pose, MultiBufferSource.BufferSource buffers,
                                          List<IndicatorSnapshotPacket> snapshots, long gameTick,
                                          ElderBossesCommonConfig.IndicatorValues config) {
        if (snapshots.isEmpty()) return;
        for (boolean backdrop : new boolean[]{true, false}) {
            RenderType type = backdrop ? CONSORT_BACKDROP : CONSORT_OUTLINE;
            VertexConsumer consumer = buffers.getBuffer(type);
            for (var snapshot : snapshots) {
                drawConsortBorder(consumer, pose, snapshot, backdrop, gameTick, config);
            }
            RenderSystem.disableDepthTest();
            buffers.endBatch(type);
        }
        RenderSystem.enableDepthTest();
    }

    private static void drawConsortBorder(VertexConsumer consumer, PoseStack.Pose pose, IndicatorSnapshotPacket snapshot,
                                          boolean backdrop, long gameTick, ElderBossesCommonConfig.IndicatorValues config) {
        float visibility = visibility(snapshot, gameTick);
        int alpha = alpha(visibility, config.opacity() * (backdrop ? 1.2 : 1.65));
        int color = backdrop ? 0x15131B : highlighted(snapshot.styleRole().rgb());
        boolean dashed = dashed(snapshot, gameTick);
        if (config.rangeEnabled(true)) {
            var mesh = geometry(snapshot, config.maxSegmentsPerShape(),true);
            drawLines(consumer, pose, mesh.borders(), color, alpha, dashed, config.surfaceOffset());
            if (!backdrop) drawLines(consumer, pose, mesh.accents(), color, alpha, true, config.surfaceOffset());
            drawApproachMarks(consumer, pose, snapshot, gameTick, color, alpha, config.surfaceOffset());
        }
        if (!backdrop && snapshot.instantGuardCue()) drawInstantGuardCue(consumer, pose, snapshot, gameTick, alpha, config.surfaceOffset());
    }

    private static int highlighted(int color) {
        int red = (int) ((color >> 16 & 255) * 0.72 + 255 * 0.28);
        int green = (int) ((color >> 8 & 255) * 0.72 + 250 * 0.28);
        int blue = (int) ((color & 255) * 0.72 + 231 * 0.28);
        return red << 16 | green << 8 | blue;
    }

    private static void drawFills(
            PoseStack.Pose pose,
            MultiBufferSource.BufferSource buffers,
            List<IndicatorSnapshotPacket> snapshots,
            long gameTick,
            ElderBossesCommonConfig.IndicatorValues config,
            boolean promisedConsort
    ) {
        if (!config.rangeEnabled(promisedConsort)) return;
        VertexConsumer consumer = buffers.getBuffer(promisedConsort ? CONSORT_FILLS : TRANSLUCENT_FILLS);
        for (IndicatorSnapshotPacket snapshot : snapshots) {
            if (expired(snapshot, gameTick) || snapshot.indicatorId().endsWith(":front")
                    || snapshot.semantic() == IndicatorSnapshotPacket.Semantic.MOVEMENT) continue;
            ClientIndicatorGeometry.Mesh mesh = geometry(snapshot,config.maxSegmentsPerShape(),promisedConsort);
                int alpha = alpha(
                    visibility(snapshot, gameTick),
                    config.opacity() * (dangerous(snapshot) ? FILL_OPACITY_MULTIPLIER : 0.21)
                );
            int rgb = snapshot.styleRole().rgb();
            for (ClientIndicatorGeometry.Quad quad : mesh.fills()) {
                fillVertex(consumer, pose, quad.first(), rgb, alpha, config.surfaceOffset());
                fillVertex(consumer, pose, quad.second(), rgb, alpha, config.surfaceOffset());
                fillVertex(consumer, pose, quad.third(), rgb, alpha, config.surfaceOffset());
                fillVertex(consumer, pose, quad.fourth(), rgb, alpha, config.surfaceOffset());
            }
        }
    }

    private static void drawBorders(
            PoseStack.Pose pose,
            MultiBufferSource.BufferSource buffers,
            List<IndicatorSnapshotPacket> snapshots,
            RenderType renderType,
            boolean occluded,
            long gameTick,
            ElderBossesCommonConfig.IndicatorValues config
    ) {
        VertexConsumer consumer = buffers.getBuffer(renderType);
        for (IndicatorSnapshotPacket snapshot : snapshots) {
            float visibility = visibility(snapshot, gameTick);
                double layerMultiplier = occluded
                    ? config.occludedOutlineOpacityMultiplier()
                    : 1.4;
                int alpha = alpha(visibility, config.opacity() * layerMultiplier);
            int rgb = renderType == MALENIA_BACKDROP ? 0x120B19 : highlighted(snapshot.styleRole().rgb());
            if (config.rangeEnabled(false)) {
                ClientIndicatorGeometry.Mesh mesh = geometry(snapshot, config.maxSegmentsPerShape(),false);
                drawLines(consumer, pose, mesh.borders(), rgb, alpha, dashed(snapshot, gameTick), config.surfaceOffset());
                drawLines(consumer, pose, mesh.accents(), rgb, alpha, true, config.surfaceOffset());
                drawApproachMarks(consumer, pose, snapshot, gameTick, rgb, alpha, config.surfaceOffset());
            }
            // Malenia parry cues are rendered by the independent red/white shader pass.
        }
    }

    private static void drawLines(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            List<ClientIndicatorGeometry.Line> lines,
            int rgb,
            int alpha,
                boolean dashed,
                double surfaceOffset
    ) {
        for (int index = 0; index < lines.size(); index++) {
            var line = lines.get(index);
            var a = line.from();
            var b = line.to();
            if (!dashed) {
                drawLine(consumer, pose, a, b, rgb, alpha, surfaceOffset);
                continue;
            }
            double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
            double lengthSq = dx * dx + dy * dy + dz * dz;
            // Skipping every other edge used to erase both long sides of a rush.
            if (lengthSq < 0.64 && lines.size() > 8) {
                if ((index & 1) == 0) drawLine(consumer, pose, a, b, rgb, alpha, surfaceOffset);
                continue;
            }
            if (lengthSq < 1.0E-10) continue;
            double length = Math.sqrt(lengthSq), invLength = 1 / length;
            int count = Math.min(24, Math.max(1, (int) Math.ceil(length / 0.95)));
            for (int part = 0; part < count; part++) {
                double start = (part + 0.15) / count, end = (part + 0.85) / count;
                dashVertex(consumer, pose, a, dx, dy, dz, start, invLength, rgb, alpha, surfaceOffset);
                dashVertex(consumer, pose, a, dx, dy, dz, end, invLength, rgb, alpha, surfaceOffset);
            }
        }
    }

    private static void dashVertex(VertexConsumer consumer, PoseStack.Pose pose, ClientIndicatorGeometry.Vertex a,
            double dx, double dy, double dz, double t, double invLength, int rgb, int alpha, double offset) {
        PlatformVertexConsumer.addPositionColorNormal(consumer, pose, (float)(a.x()+dx*t), (float)(a.y()+dy*t+offset),
                (float)(a.z()+dz*t), rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha,
                (float)(dx*invLength), (float)(dy*invLength), (float)(dz*invLength));
    }

    private static void drawApproachMarks(VertexConsumer consumer, PoseStack.Pose pose, IndicatorSnapshotPacket s,
            long tick, int color, int alpha, double offset) {
        if (expired(s, tick)) return;
        boolean grab = s.indicatorId().endsWith(":3020:19") || s.indicatorId().endsWith(":grab_impale:grab");
        boolean clone = s.styleRole() == IndicatorSnapshotPacket.StyleRole.CLONE_GOLD;
        if (!grab && !clone && s.shapeType() != IndicatorSnapshotPacket.ShapeType.RECTANGLE
                && s.shapeType() != IndicatorSnapshotPacket.ShapeType.CAPSULE) return;
        if (s.shapeType() == IndicatorSnapshotPacket.ShapeType.PATH) return;
        double length = s.ranges().get(0);
        double width = switch (s.shapeType()) {
            case RECTANGLE, CAPSULE -> s.ranges().get(1) * 0.5;
            case SECTOR -> length * Math.sin(Math.toRadians(s.ranges().get(1) * 0.5));
            default -> length;
        };
        double approach = Math.max(0, Math.min(1, (s.activeTick() - tick) / 4.0));
        for (int sign = -1; sign <= 1; sign += 2) {
            double gap = Math.min(0.68, width * 0.5) * (grab ? 0.18 + approach : 0.58 + 0.42 * approach);
            for (int i = 0; i < (clone ? 2 : 1); i++) {
                double front = length - 0.08 - i * 0.26;
                var a = ClientIndicatorGeometry.localPoint(s, sign * gap, front);
                var b = ClientIndicatorGeometry.localPoint(s, sign * (gap + Math.min(width * 0.25, 0.28)), front - 0.34);
                drawLine(consumer, pose, a, b, color, alpha, offset);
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

    private static boolean dashed(IndicatorSnapshotPacket snapshot, long tick) {
        return expired(snapshot, tick) || !dangerous(snapshot)
                || snapshot.semantic() == IndicatorSnapshotPacket.Semantic.MOVEMENT;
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

        private static RenderType createVisibleLines() {
            return createLines("elder_bosses_indicator_visible_lines", LEQUAL_DEPTH_TEST, new LineStateShard(OptionalDouble.of(3.5)));
        }

        private static RenderType createOccludedLines() {
            return createLines("elder_bosses_indicator_occluded_lines", GREATER_DEPTH_TEST, new LineStateShard(OptionalDouble.of(3.5)));
        }

        private static RenderType createConsortLines(String layer, double width) {
            return createLines("elder_bosses_consort_indicator_" + layer, NO_DEPTH_TEST,
                    new LineStateShard(OptionalDouble.of(width)));
        }

        private static RenderType createLines(String name, DepthTestStateShard depthTestState) {
            return createLines(name, depthTestState, DEFAULT_LINE);
        }

        private static RenderType createLines(String name, DepthTestStateShard depthTestState, LineStateShard lineState) {
            return RenderType.create(
                    name,
                    DefaultVertexFormat.POSITION_COLOR_NORMAL,
                    VertexFormat.Mode.LINES,
                    256,
                    false,
                    false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_LINES_SHADER)
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(depthTestState)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setLineState(lineState)
                            .createCompositeState(false)
            );
        }
    }
}
