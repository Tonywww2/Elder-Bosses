package com.tonywww.elder_bosses.client.vfx;

import com.tonywww.elder_bosses.client.render.MaleniaModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tonywww.elder_bosses.boss.malenia.MaleniaEntity;
import com.tonywww.elder_bosses.platforms.client.PlatformMaleniaPhantomRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import java.util.Comparator;
import java.util.List;

public final class ClientMaleniaPhantoms {
    private record Actor(int boss, long sequence, int index) {}
    private static PlatformMaleniaPhantomRenderer renderer;
    private ClientMaleniaPhantoms() {}

    public static void render(PoseStack poses, MultiBufferSource.BufferSource buffers, List<MaleniaEffectState.Segment> segments,
                              Vec3 view, double now, double distance) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        int detailedCount = 0;
        var seen = new java.util.HashSet<Actor>();
        for (var segment : segments.stream().filter(ClientMaleniaPhantoms::isPhantom)
                .sorted(Comparator.comparingDouble((MaleniaEffectState.Segment s) ->
                        now >= s.packet().activeTick() && now < s.packet().endTick() ? 0 : Math.abs(now - s.packet().activeTick()))
                        .thenComparingDouble(s -> point(s.packet().anchor()).distanceToSqr(view))).toList()) {
            var packet = segment.packet();
            if (packet.pathPoints().size() != 2 || now < packet.startTick() || now >= packet.endTick() + 6) continue;
            if (!(level.getEntity(packet.bossEntityId()) instanceof MaleniaEntity boss)) continue;
            Vec3 start = point(packet.pathPoints().get(0)), end = point(packet.pathPoints().get(1));
            boolean arrived = packet.startTick() < packet.lockTick() && segment.identity().segment().indexOf('_', 8) >= 0;
            if (!arrived && now < packet.lockTick()) continue;
            double progress = arrived ? 1 : Math.max(0, Math.min(1, (now - packet.lockTick()) / Math.max(1, packet.activeTick() - packet.lockTick())));
            Vec3 location = start.lerp(end, MaleniaEffectTimeline.smooth(progress));
            if (location.distanceToSqr(view) > distance * distance) continue;
            int index = segment.identity().phantomIndex();
            if (!seen.add(new Actor(boss.getId(), segment.identity().sequence(), index))) continue;
            double light = MaleniaEffectTimeline.smooth((now - packet.activeTick() + 4) / 4);
            double opacity = arrived ? 0.22 + 0.43 * light : (0.40 + 0.25 * light) * Math.min(1, (now - packet.lockTick()) / 1.5);
            float alpha = (float) (opacity * (1 - MaleniaEffectTimeline.smooth((now - packet.endTick()) / 6.0)));
            if (!arrived && now > packet.endTick() && segment.identity().segment().indexOf('_', 8) >= 0) {
                alpha = Math.max(0.22F, alpha);
            }
            if (renderer == null) renderer = new PlatformMaleniaPhantomRenderer();
            poses.pushPose();
            try {
                poses.translate(location.x, location.y, location.z);
                double yaw = Math.atan2(end.z - start.z, end.x - start.x) * 180 / Math.PI - 90;
                poses.mulPose(Axis.YP.rotationDegrees((float) (180 - yaw)));
                float scale = MaleniaModel.RENDER_SCALE;
                poses.scale(scale, scale, scale);
                double sourceTime=boss.animationTime((float)(now-Math.floor(now)))/20
                        -com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance().phantomSpawnSeconds(index);
                renderer.draw(poses, boss, buffers, Math.max(0,sourceTime), index, alpha, detailedCount++ < 2);
                if (MaleniaWingShader.ready() && alpha > 0.01F) {
                    buffers.endBatch();
                    var transform = new org.joml.Matrix4f(poses.last().pose()).mul(renderer.wingAnchor());
                    MaleniaWingShader.configure(transform, (float) (now / 20), 0.7F, 1);
                    // Projections keep the wing silhouette, with a lighter density than their owner.
                    MaleniaWingGeometry.emit(buffers.getBuffer(MaleniaWingShader.WINGS), alpha * 0.7F,
                            (index * 43 & 255) / 255F, false);
                    buffers.endBatch(MaleniaWingShader.WINGS);
                }
            } finally { poses.popPose(); }
        }
    }

    public static boolean isPhantom(MaleniaEffectState.Segment segment) {
        return segment.identity().phantomIndex() >= 0;
    }
    private static Vec3 point(com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.Point point) {
        return new Vec3(point.x(), point.y(), point.z());
    }
    public static void clear() { renderer = null; }
}
