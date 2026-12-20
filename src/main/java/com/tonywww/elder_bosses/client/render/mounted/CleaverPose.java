package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.client.render.mounted.TrialConstructModel.ease;
import static com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Part.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Tone;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A single crescent with sockets 36 pixels apart. Solve both elbows after placing the blade. */
final class CleaverPose {
    record Arm(int side, float spread, float pitch, float length, int lamp) {
        Quaternionf direction() {
            return new Quaternionf().rotationZ(side * spread * Mth.DEG_TO_RAD).rotateX(-pitch * Mth.DEG_TO_RAD);
        }

        Vector3f shoulder(float guard) {
            return new Vector3f(11 * side, 16, 0).lerp(side < 0
                    ? new Vector3f(-5, 23, 17) : new Vector3f(22, 10, 10), guard);
        }
    }

    private CleaverPose() {}

    static void render(PoseStack stack, TrialMesh.Sink sink, Arm[] arms, Move move, float tick, float guard,
                       boolean dark, boolean charged, float twist, float lean, float relayLead, float relayHeight) {
        int lead = switch (move) {
            case BACKSWING, WIDE_COUNTER, REVERSE_SWEEP, GLIDE, CLOSE_GLIDE, BREAKOUT -> 1;
            case RELAY -> tick < RelayPath.RETURN ? 1 : 0;
            default -> 0;
        };
        Arm active = arms[lead];
        Tone tone = dark ? Tone.OFF : Tone.ICE;
        Quaternionf facing = active.direction();
        float reach = active.length + 6.5F;
        float contact = Mth.clamp((reach - 28) / 21, 0, 1);
        // Turn the edge out before release, including the short grip used while charging.
        var strike = MountedTechnique.strike(move, 0);
        float brace = move == Move.CHASE ? 1 : 0;
        if (strike != null) {
            if (move == Move.CRUSH) {
                var slam = MountedTechnique.strike(move, strike.end());
                brace = ease(tick, strike.end(), slam.start() - 8);
                contact = Math.max(contact, brace - ease(tick, slam.end() + 5, slam.end() + 15));
            } else if (move == Move.SLAM || move == Move.PUNISH) {
                contact = Math.max(contact, ease(tick, 2, strike.start() - 10)
                        - ease(tick, strike.end() + 5, strike.end() + 15));
            } else if (strike.path()) {
                contact = Math.max(contact, ease(tick, strike.start() - 8, strike.start())
                        - ease(tick, strike.end() - 1, strike.end() + 6));
            }
        }
        // The outside of the crescent is 25px from its centre. At full reach the
        // cutting edge, not the wrist, follows the attack sector or impact line.
        Quaternionf blade = new Quaternionf(facing).rotateY(lead == 0 ? 0 : Mth.PI)
                .rotateZ(Mth.lerp(contact, -.21F, Mth.HALF_PI));
        Vector3f hub = new Vector3f(0, -Math.max(9, reach - 25), 0).rotate(facing)
                .add(active.side * 11, 4, 0);
        hub.x += active.side * 8 * (1 - contact);
        hub.y += 11 * (1 - contact);
        float support = brace * contact;
        hub.x *= 1 - support;
        if (MountedPattern.split(move)) {
            float phase = MountedPattern.phase(move, tick);
            // Carry the blade over the crest, plant it on tick 28 and tuck it only for the roll.
            float overhead = ease(phase, 8, 18) - ease(phase, 36, 38);
            float fall = ease(phase, 21, 28);
            float tuck = ease(phase, 30, 36) - ease(phase, 94, 101);
            float angle = Mth.lerp(fall, 150, 85) * Mth.DEG_TO_RAD;
            hub.lerp(new Vector3f(-4, 4 - 17 * Mth.cos(angle), 17 * Mth.sin(angle)), overhead);
            blade.slerp(new Quaternionf().rotationX(-angle).rotateZ(Mth.HALF_PI), overhead);
            support = overhead * (1 - tuck);
            hub.lerp(new Vector3f(-10, 0, 0), tuck);
            // Lift the low horn clear of the mud as the blade turns edge-on for the first roll.
            hub.y += 12 * (ease(phase, 30, 33) - ease(phase, 33, 36));
            hub.y += 9 * (ease(phase, 94, 98) - ease(phase, 98, 101));
            blade.slerp(new Quaternionf().rotationX(Mth.HALF_PI), tuck);
        }
        // Two fixed sockets carry the asymmetrical guard through locomotion.
        blade.slerp(new Quaternionf().rotationY(150 * Mth.DEG_TO_RAD).rotateX(-34 * Mth.DEG_TO_RAD), guard);
        hub.lerp(new Vector3f(13, 13, 26), guard);
        boolean flight = false;
        float size = 1;
        if (move == Move.RELAY) {
            flight = tick >= RelayPath.LAUNCH && tick <= RelayPath.CATCH;
            // Match the world-space instance before switching ownership at the two endpoints.
            float pass = ease(tick, 13, RelayPath.LAUNCH) - ease(tick, RelayPath.CATCH, 83);
            Quaternionf inverse = new Quaternionf().rotationX(-lean * Mth.DEG_TO_RAD).rotateY(-twist * Mth.DEG_TO_RAD);
            Vector3f center = new Vector3f(0, relayHeight - 36, relayLead).rotate(inverse);
            Quaternionf aim = inverse.mul(ThrownCleaver.rotation(tick < RelayPath.RETURN ? RelayPath.LAUNCH : RelayPath.CATCH));
            size = Mth.lerp(pass, 1, ThrownCleaver.SIZE);
            hub.lerp(center.add(new Vector3f(12 * size, 0, 0).rotate(aim)), pass);
            blade.slerp(aim, pass);
        }
        if (!flight) {
            stack.pushPose();
            translate(stack, hub);
            stack.mulPose(blade);
            stack.scale(size, size, size);
            sink.emit(CLEAVER, -1, tone, stack);
            stack.popPose();
        }
        for (int i = 0; i < 2; i++) {
            Arm arm = arms[i];
            Vector3f root = arm.shoulder(guard);
            float grip = i == lead ? 1 : Math.max(guard, support);
            if (flight) {
                grip *= 1 - ease(tick, RelayPath.LAUNCH, RelayPath.LAUNCH + 6)
                        + ease(tick, RelayPath.CATCH - 6, RelayPath.CATCH);
            }
            Vector3f socket = new Vector3f(0, i == 0 ? 18 * size : -18 * size, 0).rotate(blade).add(hub);
            Vector3f wrist = new Vector3f(0, -arm.length, 0).rotate(arm.direction()).add(root).lerp(socket, grip);
            Vector3f clavicle = new Vector3f(4 * arm.side, 16, 0)
                    .lerp(i == 0 ? new Vector3f(8, 21, 12) : new Vector3f(17, 18, 12), guard);
            link(stack, sink, i, clavicle, root, CLAVICLE, tone);
            limb(stack, sink, i, root, wrist, arm, charged, tone);
        }
    }

    private static void translate(PoseStack stack, Vector3f point) {
        stack.translate(point.x / 16, point.y / 16, point.z / 16);
    }

    private static void limb(PoseStack stack, TrialMesh.Sink sink, int i, Vector3f root, Vector3f wrist,
                             Arm arm, boolean charged, Tone tone) {
        Vector3f axis = new Vector3f(wrist).sub(root);
        float span = Math.max(.01F, axis.length());
        axis.div(span);
        // Upper arm and forearm measure about 13.3 and 17.1 pixels in the reference guard.
        float ratio = Mth.clamp(.5F - 58 / (span * span), .24F, .5F);
        float lift = Mth.sqrt(Math.max(0, 13.3F * 13.3F - span * span * ratio * ratio));
        Vector3f pole = new Vector3f(arm.side, i == 0 ? .65F : -.6F, i == 0 ? .25F : -1);
        pole.fma(-pole.dot(axis), axis);
        if (pole.lengthSquared() > .0001F) pole.normalize(lift);
        Vector3f elbow = new Vector3f(root).fma(span * ratio, axis).add(pole);
        stack.pushPose();
        translate(stack, root);
        sink.emit(JOINT, i, tone, stack);
        if (charged) sink.emit(CONTACTS, i, tone, stack);
        stack.popPose();
        link(stack, sink, i, root, elbow, ARM, tone);
        link(stack, sink, i, elbow, wrist, FOREARM, tone);
        if (charged && arm.length > 14) {
            stack.pushPose();
            Vector3f wisp = arm.lamp == 1 ? new Vector3f(root).lerp(elbow, .5F)
                    : arm.lamp == 2 ? elbow : new Vector3f(elbow).lerp(wrist, .5F);
            translate(stack, wisp);
            sink.emit(WISP, i, tone, stack);
            stack.popPose();
        }
        stack.pushPose();
        translate(stack, wrist);
        stack.mulPose(arm.direction());
        sink.emit(CUFF, i, tone, stack);
        sink.emit(FIST, i, tone, stack);
        if (charged) sink.emit(CONTACT, i, tone, stack);
        stack.popPose();
    }

    static void link(PoseStack stack, TrialMesh.Sink sink, int i, Vector3f a, Vector3f b,
                             TrialMesh.Part part, Tone tone) {
        Vector3f d = new Vector3f(b).sub(a);
        float length = d.length();
        if (length < .01F) return;
        stack.pushPose();
        translate(stack, a);
        stack.mulPose(new Quaternionf().rotationTo(0, -1, 0, d.x, d.y, d.z));
        stack.scale(1, length / 16, 1);
        sink.emit(part, i, tone, stack);
        stack.popPose();
    }
}
