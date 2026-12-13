package com.tonywww.elder_bosses.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.boss.malenia.MaleniaEntity;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** World anchored petals. The damage zone remains owned exclusively by the server. */
public final class ClientMaleniaAeonia {
    // Both 3019 and 20002 start FX 621291 at 3.5 source seconds, after dive contact.
    private static final double BUD_TICK = 3.5 * 20;
    private static final double BLOOM_TICK = 149.0 / 30 * 20; // Behavior 292
    private ClientMaleniaAeonia() {}

    public static boolean isDive(MaleniaEffectState.Segment segment) {
        if (segment.identity().action() != MaleniaActionId.SCARLET_AEONIA) return false;
        String id = segment.identity().segment();
        return id.equals("dive") || id.startsWith("source_3019_") || id.startsWith("source_20002_");
    }

    public static boolean isFlower(MaleniaEffectState.Segment segment) {
        return segment.persistent() && segment.identity().action() == MaleniaActionId.SCARLET_AEONIA;
    }

    public static void render(VertexConsumer out, PoseStack.Pose pose, MaleniaEffectState.Segment segment, double now) {
        var packet = segment.packet();
        boolean bud = segment.identity().action() == MaleniaActionId.SCARLET_AEONIA
                && segment.identity().segment().equals("explosion") && now < packet.activeTick();
        if ((!isFlower(segment) && !bud) || packet.ranges().isEmpty() || now < packet.startTick() || now >= packet.endTick()) return;
        Vec3 center = new Vec3(packet.anchor().x(), packet.anchor().y() + 0.04, packet.anchor().z());
        double radius = packet.ranges().get(0) * 1.32;
        double age = now - packet.activeTick();
        if (bud) {
            var level = Minecraft.getInstance().level;
            if (level == null || !(level.getEntity(packet.bossEntityId()) instanceof MaleniaEntity boss)) return;
            String clip = boss.animationClip();
            if (!clip.equals("source_0003019") && !clip.equals("source_0020002")) return;

            // Network position smoothing can leave the rendered actor airborne after the source clock lands.
            float partialTick = (float) (now - Math.floor(now));
            double poseTick = boss.animationTime(partialTick);
            double feetY = Mth.lerp(partialTick, boss.yo, boss.getY());
            if (poseTick < BUD_TICK || feetY > packet.anchor().y() + 1.0 / 16) return;
            double opening = MaleniaEffectTimeline.smooth((poseTick - BUD_TICK) / (BLOOM_TICK - BUD_TICK));
            MaleniaAeoniaModel.render(out, pose, center, radius * (0.48 + 0.52 * opening), 0, (float)(0.38 + 0.58 * opening));
            return;
        }
        if (age < 0) return;
        float fade = (float) Math.min(1, (packet.endTick() - now) / 16.0);
        MaleniaAeoniaModel.render(out, pose, center, radius, age, fade * 0.96F);
    }

    public static void ground(VertexConsumer out, PoseStack.Pose pose, MaleniaEffectState.Segment segment, double now) {
        var packet = segment.packet();
        if (segment.identity().action() != MaleniaActionId.SCARLET_AEONIA || packet.ranges().isEmpty()) return;
        boolean flower = isFlower(segment);
        if (!flower && !isDive(segment)) return;
        double age = now - packet.activeTick();
        if (age < 0 || now >= (flower ? packet.endTick() : packet.activeTick() + 6)) return;
        Vec3 center = new Vec3(packet.anchor().x(), packet.anchor().y() + 0.06, packet.anchor().z());
        double radius = packet.ranges().get(0);
        float fade = flower ? (float) Math.min(1, (packet.endTick() - now) / 12.0) : 1;
        if (!flower) {
            double open = MaleniaEffectTimeline.smooth(age / 3);
            for (int i = 0; i < 5; i++) {
                double angle = i * Math.PI * 0.4 + 0.31;
                Vec3 stem = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                Vec3 edge = stem.cross(new Vec3(0, 1, 0)).scale(radius * 0.052);
                Vec3 mid = center.add(stem.scale(radius * 0.18 * open)).add(0, 0.12, 0);
                Vec3 tip = center.add(stem.scale(radius * (0.26 + i % 2 * 0.07) * open)).add(0, 0.48 * open, 0);
                MaleniaEffectGeometry.quad(out, pose, center, mid.subtract(edge), tip, mid.add(edge),
                        i % 2 == 0 ? 0x702639 : 0xA53E37, (float) (0.85 * (1 - age / 6)));
            }
        }
        if (flower) for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4 + Math.sin(i * 3.1) * 0.12;
            double extent = radius * (0.45 + (i % 3) * 0.07) * MaleniaEffectTimeline.smooth(age / 8);
            Vec3 previous = center;
            for (int joint = 1; joint <= 3; joint++) {
                double bend = angle + Math.sin(i * 2.7 + joint * 1.9) * 0.18;
                Vec3 next = center.add(Math.cos(bend) * extent * joint / 3, 0, Math.sin(bend) * extent * joint / 3);
                root(out, pose, previous, next, (4 - joint) * 0.043, fade * 0.65F);
                if (joint == 2) {
                    double branch = bend + (i % 2 == 0 ? 0.55 : -0.55);
                    root(out, pose, next, next.add(Math.cos(branch) * extent * 0.2, 0, Math.sin(branch) * extent * 0.2), 0.02, fade * 0.3F);
                }
                previous = next;
            }
        }
        double core = flower ? radius * 0.11 : 0;
        double wave = radius * Math.min(1, age / 7.0) * (flower ? 1 : 0.55);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, b = (i + 1) * Math.PI / 12;
            Vec3 da = new Vec3(Math.cos(a), 0, Math.sin(a)), db = new Vec3(Math.cos(b), 0, Math.sin(b));
            if (flower) MaleniaEffectGeometry.quad(out, pose, center, center.add(da.scale(core)), center.add(db.scale(core)), center,
                    age < 5 ? 0xFFC385 : 0x893B33, fade * (age < 5 ? 0.7F : 0.45F));
            if (age < 7) MaleniaEffectGeometry.quad(out, pose, center.add(da.scale(wave * 0.94)), center.add(da.scale(wave)),
                    center.add(db.scale(wave)), center.add(db.scale(wave * 0.94)), flower ? 0xF3B277 : 0xD4C7AE, (float) (0.65 * (1 - age / 7)));
        }
    }

    private static void root(VertexConsumer out, PoseStack.Pose pose, Vec3 start, Vec3 end, double width, float alpha) {
        Vec3 side = end.subtract(start).cross(new Vec3(0, 1, 0)).normalize().scale(width);
        MaleniaEffectGeometry.quad(out, pose, start.subtract(side), start.add(side), end.add(side.scale(0.5)), end.subtract(side.scale(0.5)), 0x431E2B, alpha);
        if (width > 0.05) {
            Vec3 vein = side.scale(0.22);
            Vec3 a = start.add(0, 0.008, 0), b = end.add(0, 0.008, 0);
            MaleniaEffectGeometry.quad(out, pose, a, a.add(vein), b.add(vein), b, 0xE48C55, alpha * 0.65F);
        }
    }
}
