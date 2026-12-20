package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.client.render.mounted.TrialConstructModel.ease;
import static com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Part.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tonywww.elder_bosses.client.render.mounted.MountedAnimation.Joint;
import com.tonywww.elder_bosses.client.render.mounted.MountedAnimation.Pose;
import com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Tone;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Absolute rig-space transforms. Only secondary cloth, grip constraints and hit recoil are procedural. */
final class SourceRider {
    private final PoseStack stack;
    private final TrialMesh.Sink sink;
    private final Pose pose;
    private final Tone tone;
    private final boolean charged;

    SourceRider(PoseStack stack, TrialMesh.Sink sink, Pose pose, boolean dark, boolean charged) {
        this.stack = stack;
        this.sink = sink;
        this.pose = pose;
        this.tone = dark ? Tone.OFF : Tone.ICE;
        this.charged = charged;
    }

    private void push(Joint joint) {
        stack.pushPose();
        translate(pose.pos(joint));
        stack.mulPose(pose.rot(joint));
    }

    private void translate(Vector3f p) {
        stack.translate(p.x / 16, p.y / 16, p.z / 16);
    }

    private void draw(TrialMesh.Part part) {
        sink.emit(part, -1, tone, stack);
    }

    void draw(TrialPoseInput actor, float t, float clock, float recoil, boolean gauge) {
        Move move = actor.moveKind();
        stack.pushPose();
        if (recoil != 0) {
            Vector3f center = pose.pos(Joint.WAIST);
            translate(center);
            stack.mulPose(Axis.XP.rotationDegrees(-9 * recoil));
            translate(center.negate());
        }
        push(Joint.WAIST);
        draw(WAIST);
        for (int i = 0; i < 2; i++) {
            stack.pushPose();
            stack.translate((i == 0 ? -6 : 6) / 16F, -1/16F, -2/16F);
            stack.mulPose(Axis.XP.rotationDegrees(23 + 8*Mth.sin(clock*Mth.TWO_PI/60) + 24*actor.stride()));
            stack.mulPose(Axis.ZP.rotationDegrees(i == 0 ? -11 : 11));
            sink.emit(STREAMER, i, tone, stack);
            stack.popPose();
        }
        stack.popPose();
        push(Joint.BODY);
        draw(BODY);
        draw(COLLAR);
        if (charged) draw(CORE);
        if (gauge) {
            if (actor.staggerProtected()) draw(BREAKER);
            else for (int i = 0; i < TrialConstructModel.FUSES.length; i++) {
                sink.emit(TrialConstructModel.FUSES[i], -1,
                        i < actor.strain() * TrialConstructModel.FUSES.length ? Tone.AMBER : Tone.OFF, stack);
            }
        }
        stack.popPose();
        push(Joint.SPINE);
        draw(SPINE);
        stack.popPose();
        push(Joint.NAPE);
        draw(NAPE);
        stack.popPose();
        push(Joint.HEAD);
        draw(HEAD);
        sink.emit(VISOR, -1, tone == Tone.OFF ? tone : charged ? Tone.ICE : Tone.AMBER, stack);
        stack.popPose();

        Vector3f hub = pose.pos(Joint.CLEAVER);
        Quaternionf rotation = pose.rot(Joint.CLEAVER);
        float size = 1;
        boolean flying = false;
        if (move == Move.RELAY) {
            // Approach the exact socket of the authoritative flight curve from both sides.
            flying = t >= RelayPath.LAUNCH && t <= RelayPath.CATCH;
            float pass = ease(t, RelayPath.LAUNCH - 8, RelayPath.LAUNCH) - ease(t, RelayPath.CATCH, RelayPath.CATCH + 8);
            int endpoint = t < RelayPath.RETURN ? RelayPath.LAUNCH : RelayPath.CATCH;
            float lead = actor.relayLeadPixels();
            Quaternionf aim = ThrownCleaver.rotation(endpoint);
            size = Mth.lerp(pass, 1, ThrownCleaver.SIZE);
            hub.lerp(new Vector3f(12*size,0,0).rotate(aim).add(0,actor.relayHeightPixels(),lead), pass);
            rotation.slerp(aim, pass);
            if (t > RelayPath.CATCH && pass > 0) {
                // Sweep around the ribs before raising the blade overhead. At mid-sweep
                // the forward reach is independent of the throw distance. Both ends stay fixed.
                float arc = 4 * pass * (1 - pass);
                hub.add(24 * arc, 0, (36 - .5F * lead) * arc);
                // Continue the wheel's turn past the horse's muzzle, then settle into the carry.
                int caught = RelayPath.CATCH;
                float bank = ease(t, caught, caught + 2) - ease(t, caught + 2, caught + 5);
                rotation.rotateLocalZ(Mth.HALF_PI * bank);
            }
        }
        if (!flying) {
            stack.pushPose();
            translate(hub);
            stack.mulPose(rotation);
            stack.scale(size, size, size);
            draw(CLEAVER);
            stack.popPose();
        }
        arm(0, Joint.SHOULDER_L, Joint.ELBOW_L, Joint.HAND_L, hub, rotation, size, move, t);
        arm(1, Joint.SHOULDER_R, Joint.ELBOW_R, Joint.HAND_R, hub, rotation, size, move, t);
        stack.popPose();
    }

    private void arm(int i, Joint shoulder, Joint bend, Joint hand, Vector3f hub, Quaternionf blade,
                     float size, Move move, float t) {
        Vector3f root = pose.pos(shoulder);
        Vector3f wrist = pose.pos(hand);
        Vector3f elbow = pose.pos(bend);
        float weight = pose.value(hand);
        Vector3f socket = new Vector3f(0, (i == 0 ? 18 : -18) * size, 0).rotate(blade).add(hub);
        if (move == Move.RELAY) {
            int launch = RelayPath.LAUNCH;
            int caught = RelayPath.CATCH;
            int transfer = caught + 4;
            if (t < RelayPath.RETURN) {
                float release = ease(t, launch - 6, launch);
                weight *= 1 - release;
                if (i == 0) weight += release - ease(t, launch, launch + 5);
            } else if (i == 1) {
                // Catch with the right hand and hold until the left has closed on its grip.
                weight = Mth.lerp(ease(t, transfer, transfer + 3), ease(t, caught - 5, caught), weight);
            } else {
                float reach = ease(t, caught, transfer);
                weight *= reach;
                // Approach over the shoulder rather than folding through it.
                socket.add(24 * (1 - reach), 64 * (1 - reach), 0);
            }
        }
        // Move the elbow only as far as needed to keep the original pole and a connected hand.
        elbow.fma(.44F * weight, new Vector3f(socket).sub(wrist));
        wrist.lerp(socket, weight);
        Vector3f clavicle = new Vector3f(i == 0 ? -4 : 4, 8, 0).rotate(pose.rot(Joint.BODY)).add(pose.pos(Joint.BODY));
        CleaverPose.link(stack, sink, i, clavicle, root, CLAVICLE, tone);
        CleaverPose.link(stack, sink, i, root, elbow, ARM, tone);
        CleaverPose.link(stack, sink, i, elbow, wrist, FOREARM, tone);
        stack.pushPose();
        translate(root);
        sink.emit(JOINT, i, tone, stack);
        if (charged) sink.emit(CONTACTS, i, tone, stack);
        stack.popPose();
        if (charged && (move == Move.PULSE || move == Move.FAN || move == Move.UNDERTOW)) {
            stack.pushPose();
            translate(new Vector3f(elbow).lerp(wrist, .5F + .5F*Mth.sin(t*.35F)));
            sink.emit(WISP, i, tone, stack);
            stack.popPose();
        }
        stack.pushPose();
        translate(wrist);
        stack.mulPose(pose.rot(hand));
        sink.emit(CUFF, i, tone, stack);
        sink.emit(FIST, i, tone, stack);
        if (charged) sink.emit(CONTACT, i, tone, stack);
        stack.popPose();
    }
}
