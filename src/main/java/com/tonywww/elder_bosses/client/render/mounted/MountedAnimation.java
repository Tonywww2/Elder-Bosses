package com.tonywww.elder_bosses.client.render.mounted;

import com.mojang.logging.LogUtils;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The renderer and the offline editor export sample the same model-space transforms. */
final class MountedAnimation {
    // PKA1 binary order. Positions and auxiliary values are in 1/128 pixel units.
    enum Joint {
        WAIST, BODY, SPINE, NAPE, HEAD,
        SHOULDER_L, ELBOW_L, HAND_L, SHOULDER_R, ELBOW_R, HAND_R,
        CLEAVER, FRAME, NECK, HOOF_L, HOOF_R
    }

    private static final int WORDS = 8;
    private static final int STRIDE = Joint.values().length * WORDS;
    private static final int MAX_FRAMES = 65536; // Bound the entire decoded resource to 16 MiB.
    private static volatile Map<String, Clip> clips;

    private MountedAnimation() {}

    static synchronized void clear() {
        clips = null;
    }

    /** An explicit empty bank lets command-line tools run without initializing the client. */
    static synchronized void load(Path bank) throws IOException {
        clips = Map.of();
        if (Files.exists(bank)) clips = read(Files.newInputStream(bank));
    }

    private static synchronized Map<String, Clip> fromResources() {
        if (clips == null) {
            var id = PlatformResourceLocation.id("boss/mounted_trial/motion.bin");
            try {
                var resource = Minecraft.getInstance().getResourceManager().getResource(id);
                clips = resource.isPresent() ? read(resource.get().open()) : Map.of();
            } catch (IOException | RuntimeException error) {
                clips = Map.of();
                LogUtils.getLogger().warn("Cannot read {}. Using procedural poses until resource reload.", id, error);
            }
        }
        return clips;
    }

    private static Map<String, Clip> read(InputStream stream) throws IOException {
        try (var input = new DataInputStream(new BufferedInputStream(stream))) {
            if (input.readInt() != 0x504B4131) throw new IOException("Expected PKA1 animation data");
            int count = input.readUnsignedShort();
            if (count == 0 || count > 128) throw new IOException("Invalid clip count " + count);
            Map<String, Clip> result = new HashMap<>();
            int remaining = MAX_FRAMES;
            for (int i = 0; i < count; i++) {
                byte[] key = new byte[input.readUnsignedByte()];
                input.readFully(key);
                String name = new String(key, StandardCharsets.US_ASCII);
                int frames = input.readUnsignedShort(), rate = input.readUnsignedByte();
                if (!name.matches("[A-Z][A-Z0-9_]*") || result.containsKey(name)
                        || frames == 0 || frames > remaining || rate == 0) {
                    throw new IOException("Invalid animation header for clip " + i + " (" + name + ")");
                }
                remaining -= frames;
                short[] data = new short[frames * STRIDE];
                for (int p = 0; p < data.length; p += WORDS) {
                    for (int c = 0; c < WORDS; c++) data[p + c] = input.readShort();
                    // A zero rotation would generate NaNs when normalized, even on a single key.
                    double lengthSq = 0;
                    for (int c = 3; c < 7; c++) {
                        double v = data[p + c] / 32767.0;
                        lengthSq += v * v;
                    }
                    if (Math.abs(lengthSq - 1) > .01) {
                        throw new IOException("Invalid rotation in " + name + " at frame " + p / STRIDE);
                    }
                }
                result.put(name, new Clip(data, frames, rate));
            }
            if (input.read() != -1) throw new IOException("Trailing animation data");
            return Map.copyOf(result);
        }
    }

    private record Clip(short[] data, int frames, int rate) {}

    /** Keep the outgoing clip running through a cancel. No world, actor or clip data is retained. */
    static final class Transition {
        private static final int FADE = 4;
        private Move last, outgoing;
        private double lastTime;
        private float lastTick, lastYaw, outgoingTick, outgoingYaw, handoffTick, weight;

        float advance(Move move, float tick, float yaw, double now) {
            double dt = now - lastTime;
            if (last == null || dt < 0 || dt > 2 || tick >= FADE || (tick < lastTick && move == last)) {
                outgoing = null;
            } else if (last != move) {
                // A stagger, death, reset or late tracking update must use its own pose immediately.
                boolean cancellable = MountedTechnique.handles(last) || last == Move.GALLOP
                        || last == Move.WHEEL || last == Move.RELAY || last == Move.FAN;
                outgoing = cancellable && lastTick >= FADE && MountedPattern.duration(move) > 0
                        && move != Move.LANDING && move != Move.DEFEATED && move != Move.INTRO ? last : null;
                outgoingTick = lastTick;
                handoffTick = lastTick + (float) dt - tick;
                outgoingYaw = lastYaw;
            }
            last = move;
            lastTime = now;
            lastTick = tick;
            lastYaw = yaw;
            if (outgoing == null) return yaw;
            outgoingTick += (float) dt;
            weight = TrialConstructModel.ease(tick, 0, FADE);
            // Steering and authored world-space paths already provide continuous headings.
            if (move == Move.WHEEL || move == Move.GALLOP || move == Move.RELAY) return yaw;
            return Mth.rotLerp(weight, outgoingYaw, yaw);
        }
    }

    static Pose sample(String clip, float tick) {
        return sample(clip, tick, null);
    }

    private record Fade(Pose previous, Pose start, Pose end, float weight, boolean overhead) {}

    static Pose sample(String clip, float tick, Transition transition) {
        Map<String, Clip> bank = clips;
        if (bank == null) bank = fromResources();
        Clip track = bank.get(clip);
        if (track == null || !Float.isFinite(tick)) return null;
        float frame = Math.max(0, Math.min(track.frames - 1, tick * track.rate));
        Fade fade = null;
        if (transition != null && transition.outgoing != null) {
            String outgoing = transition.outgoing.name();
            Pose previous = sample(outgoing, transition.outgoingTick);
            if (previous != null) {
                fade = new Fade(previous, sample(outgoing, transition.handoffTick),
                        sample(clip, Transition.FADE), transition.weight,
                        transition.outgoing == Move.SWEEP && transition.last == Move.BACKSWING);
            }
        }
        return new Pose(track.data, frame, fade);
    }

    /** A view into two frames. Only requested joints are unpacked, never the whole sequence. */
    static final class Pose {
        private final short[] data;
        private final int first, second;
        private final float fraction;
        private final Fade fade;

        private Pose(short[] data, float frame, Fade fade) {
            this.data = data;
            this.fade = fade;
            first = (int) frame * STRIDE;
            fraction = frame - (int) frame;
            second = fraction == 0 ? first : first + STRIDE;
        }

        private float linear(int channel) {
            int a = data[first + channel];
            float value = (a + fraction * (data[second + channel] - a)) / 128F;
            return fade == null ? value : Mth.lerp(fade.weight, fade.previous.linear(channel), value);
        }

        Vector3f pos(Joint joint) {
            int p = joint.ordinal() * WORDS;
            Vector3f position = new Vector3f(linear(p), linear(p + 1), linear(p + 2));
            if (fade != null && fade.overhead) {
                // The sweep ends behind the rider. Bring the return cut over the
                // shoulder instead of through the ribs, keeping both elbows bent.
                float lift = 4 * fade.weight * (1 - fade.weight);
                switch (joint) {
                    case CLEAVER -> position.add(-12 * lift, 16 * lift, 0);
                    case ELBOW_R -> position.add(-6 * lift, -2 * lift, -lift);
                    case ELBOW_L -> position.add(-6 * lift, -4 * lift, 3 * lift);
                }
            }
            return position;
        }

        private Quaternionf rotation(int p) {
            // Normalizing cancels the common fixed-point scale.
            return new Quaternionf(data[p], data[p + 1], data[p + 2], data[p + 3]).normalize();
        }

        Quaternionf rot(Joint joint) {
            int p = joint.ordinal() * WORDS + 3;
            Quaternionf a = rotation(first + p);
            if (first != second) a.slerp(rotation(second + p), fraction).normalize();
            if (fade == null) return a;
            // Two moving tracks can cross 180 degrees mid-fade. Pick the arc between
            // fixed endpoints once, then fade each clip's motion relative to its endpoint.
            Quaternionf start = fade.start.rot(joint);
            Quaternionf end = fade.end.rot(joint);
            Quaternionf arc = start.slerp(end, fade.weight, new Quaternionf());
            Quaternionf from = fade.previous.rot(joint).slerp(start, fade.weight).div(start);
            Quaternionf to = end.difference(a.slerp(end, 1 - fade.weight));
            return from.mul(arc).mul(to).normalize();
        }

        float value(Joint joint) {
            float value = linear(joint.ordinal() * WORDS + 7);
            if (fade == null || (joint != Joint.HAND_L && joint != Joint.HAND_R)) return value;
            // Only the first four ticks of a cancel blend. Keep one grip closed
            // throughout the hand-off without affecting the later throw/release.
            Joint other = joint == Joint.HAND_L ? Joint.HAND_R : Joint.HAND_L;
            float strongest = Math.max(value, linear(other.ordinal() * WORDS + 7));
            return strongest > 0 ? value / strongest : value;
        }
    }
}
