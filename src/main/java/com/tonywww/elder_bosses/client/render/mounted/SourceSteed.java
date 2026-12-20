package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Part.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tonywww.elder_bosses.client.render.mounted.MountedAnimation.Joint;
import com.tonywww.elder_bosses.client.render.mounted.MountedAnimation.Pose;
import com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Tone;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Mounted and independent horses share one set of source joints and the same two-link forelegs. */
final class SourceSteed {
    @FunctionalInterface
    interface Ground {
        float height(float x, float z);
    }

    private SourceSteed() {}

    static void draw(PoseStack stack, TrialMesh.Sink sink, Pose sample, MountedMire mire, MountedMotion motion,
                     float clock, float run, float dive, float lift, float vent, boolean dark, boolean charged,
                     Ground ground) {
        Tone tone = dark ? Tone.OFF : Tone.ICE;
        Vector3f frame = sample.pos(Joint.FRAME);
        Quaternionf body = sample.rot(Joint.FRAME);
        float offset = lift - 48 * dive;
        stack.pushPose();
        stack.translate(0, offset / 16, 0);

        if (mire == null || !mire.contact(frame, body, run, dive, lift)) {
            float rear = Math.max(1, frame.y + new Vector3f(0, 0, -11).rotate(body).y);
            stack.pushPose();
            stack.scale(1 + .06F * Mth.sin(clock * Mth.TWO_PI / 30), rear / 24, 1 + .24F * run);
            sink.emit(POOL, -1, tone, stack);
            stack.popPose();
        }

        stack.pushPose();
        translate(stack, frame);
        stack.mulPose(body);
        sink.emit(FRAME, -1, tone, stack);
        sink.emit(SHELL, -1, tone, stack);
        sink.emit(PLATES, -1, tone, stack);
        sink.emit(GAUGES, -1, tone, stack);
        float sway = Mth.sin(clock * Mth.TWO_PI / 30);
        float tip = Mth.sin((clock - 3) * Mth.TWO_PI / 30);
        float buckle = Mth.clamp((24 - frame.y) / 7, 0, 1);
        stack.translate(0, 5 / 16F, -17 / 16F);
        stack.mulPose(Axis.XP.rotationDegrees(23 + 32 * run + 20 * buckle + 5 * sway));
        stack.mulPose(Axis.ZP.rotationDegrees(9 * sway));
        sink.emit(TAIL, -1, tone, stack);
        stack.translate(0, -10 / 16F, 0);
        stack.mulPose(Axis.XP.rotationDegrees(-11 + 12 * run * Mth.sin(clock * Mth.TWO_PI / 10 - 1)));
        stack.mulPose(Axis.ZP.rotationDegrees(14 * tip));
        sink.emit(TAIL_TIP, -1, tone, stack);
        stack.popPose();

        stack.pushPose();
        translate(stack, sample.pos(Joint.NECK));
        stack.mulPose(sample.rot(Joint.NECK));
        stack.scale(1, 1, 1.48F);
        sink.emit(NECK, -1, tone, stack);
        sink.emit(BROW, -1, tone, stack);
        sink.emit(FACE, -1, tone, stack);
        sink.emit(EYES, -1, tone, stack);
        if (vent > 0) {
            stack.scale(1, 1, 1 + .035F * vent);
            sink.emit(NOZZLE, -1, dark ? Tone.OFF : charged ? Tone.ICE : Tone.AMBER, stack);
        }
        stack.popPose();

        for (int i = 0; i < 2; i++) {
            Joint joint = i == 0 ? Joint.HOOF_L : Joint.HOOF_R;
            Vector3f shoulder = new Vector3f(i == 0 ? -4.75F : 4.75F, 0, 11).rotate(body).add(frame);
            Vector3f foot = sample.pos(joint);
            Quaternionf rotation = sample.rot(joint);
            // Only footfalls near the ground conform to the tread. Preserve raised and diving poses.
            float weight = 1 - TrialConstructModel.ease(Math.abs(foot.y) + Math.abs(offset), 1, 10);
            float floor = weight > 0 ? ground.height(foot.x, foot.z) : 0;
            foot.y += weight * floor;
            Vector3f ankle = new Vector3f(0, 2, 0).rotate(rotation).add(foot);
            leg(stack, sink, i, tone, shoulder, ankle, body);
            stack.pushPose();
            translate(stack, foot);
            stack.mulPose(rotation);
            if (motion != null) motion.hoof(stack, i, Math.abs(foot.y + offset - floor) <= .5F, run);
            sink.emit(FOOT, i, tone, stack);
            sink.emit(TOE, i, tone, stack);
            stack.popPose();
        }
        stack.popPose();
    }

    // Solve in the shoulder frame. Its lateral axis crossed with the ankle vector points
    // along the knee bend, keeping the knee behind the leg as the body banks or turns.
    private static void leg(PoseStack stack, TrialMesh.Sink sink, int i, Tone tone,
                            Vector3f shoulder, Vector3f ankle, Quaternionf body) {
        Vector3f span = new Vector3f(ankle).sub(shoulder).rotate(new Quaternionf(body).conjugate());
        Vector3f knee = new Vector3f(0, -span.z, span.y);
        if (knee.lengthSquared() < 1e-6F) knee.set(0, 0, -1);
        float bend = Mth.sqrt(Math.max(0, 12 * 12 - .25F * span.lengthSquared()));
        knee.normalize(bend).fma(.5F, span);
        stack.pushPose();
        translate(stack, shoulder);
        stack.mulPose(body);
        link(stack, sink, i, tone, THIGH, knee);
        translate(stack, knee);
        link(stack, sink, i, tone, SHIN, span.sub(knee));
        stack.popPose();
    }

    private static void link(PoseStack stack, TrialMesh.Sink sink, int i, Tone tone,
                             TrialMesh.Part part, Vector3f direction) {
        stack.pushPose();
        stack.mulPose(new Quaternionf().rotationTo(0, -1, 0, direction.x, direction.y, direction.z));
        // Telescope only if the pose and the terrain together exceed the two twelve-pixel links.
        stack.scale(1, Math.max(1, direction.length() / 12), 1);
        sink.emit(part, i, tone, stack);
        stack.popPose();
    }

    private static void translate(PoseStack stack, Vector3f p) {
        stack.translate(p.x / 16, p.y / 16, p.z / 16);
    }
}
