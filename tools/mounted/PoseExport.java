package com.tonywww.elder_bosses.client.render.mounted;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tonywww.elder_bosses.arena.MountedScale;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/** Offline recording of the renderer, in model pixels. No world, assets from other games or GL context. */
public final class PoseExport {
    private static final Vec3 FORWARD = new Vec3(0, 0, 1);

    private static Map<String, float[]> sample(Move move, int t, boolean hurt) {
        Map<String, float[]> frame = new LinkedHashMap<>();
        TrialMesh.Sink record = (part, index, tone, stack) -> {
            float[] matrix = new float[17];
            matrix[0] = tone.ordinal();
            System.arraycopy(stack.last().pose().get(new float[16]), 0, matrix, 1, 16);
            for (int j = 13; j <= 15; j++) matrix[j] *= 16;
            String key = part.name() + (index < 0 ? "" : index);
            if (frame.put(key, matrix) != null) throw new IllegalStateException("Duplicate " + key);
        };
        Vec3 goal = switch (move) {
            case RELAY -> new Vec3(0, 0, 24);
            case RUSH_THROW -> new Vec3(0, 0, 24 - 1.5);
            case STOMP -> new Vec3(0, 0, 6 - 1.5);
            case REVERSE_SWEEP -> new Vec3(0, 0, 7 - 3.8);
            case CLOSE_GLIDE -> new Vec3(0, 0, 4 + 3.25);
            case ORBIT -> new Vec3(-4, 0, 1);
            case RETREAT -> new Vec3(0, 0, -4);
            case HOOK -> new Vec3(0, 0, 3);
            default -> new Vec3(0, 0, 9);
        };
        // Sample world paths at encounter scale. Keep the editable rig in its native model pixels.
        goal = goal.scale(MountedScale.SCALE);
        float phase = MountedPattern.phase(move, t);
        boolean split = MountedPattern.split(move);
        Vec3 initial = move == Move.WHEEL ? FORWARD.yRot(3.10F) : new Vec3(1, 0, 0);
        Vec3 at = split ? MountedPattern.rider(new Vec3(0, 0, MountedScale.distance(-10)), Vec3.ZERO, FORWARD, move, phase)
                : MountedTechnique.position(move, Vec3.ZERO, goal, t);
        if (move == Move.WHEEL) at = MountedTechnique.wheelPosition(Vec3.ZERO, initial, FORWARD, t);
        // The live gallop steers on the server. Show one uninterrupted straight lane offline.
        if (move == Move.GALLOP) at = goal.scale((double) t / MountedPattern.duration(move));
        boolean charged = switch (move) {
            case WHIRL, PULSE, GLIDE, RELAY, RUSH_THROW, FAN, UNDERTOW, CRUSH, SPLIT, DEFEATED -> true;
            default -> false;
        };
        boolean running = move == Move.APPROACH || move == Move.GALLOP || move == Move.WHEEL;
        TrialPoseInput input = new TrialPoseInput(move, Vec3.ZERO, goal, FORWARD, initial,
                charged, 50, .5F, move == Move.LANDING, hurt ? Math.max(0, 10 - t) : 0, running ? 1 : 0);
        PoseStack poses = new PoseStack();
        poses.pushPose();
        translate(poses, at);
        if (move == Move.TURN) {
            poses.mulPose(Axis.YP.rotationDegrees(90 * (1 - TrialConstructModel.ease(t, 0, MountedPattern.duration(move)))));
        } else if (move == Move.WHEEL) {
            Vec3 direction = MountedTechnique.wheelFacing(initial, FORWARD, t);
            poses.mulPose(Axis.YP.rotation((float) Math.atan2(direction.x, direction.z)));
        }
        new TrialConstructModel(poses, record).drawRider(input, t, t,
                move == Move.STAGGER || move == Move.LANDING || hurt, null);
        poses.popPose();
        if (split && MountedPattern.horseVisible(phase)) {
            Vec3 horse = MountedPattern.horse(Vec3.ZERO, FORWARD, phase);
            int lane = phase < 64 ? 0 : 1;
            Vec3 direction = phase >= 111 ? FORWARD : phase >= 95 ? horse.scale(-1)
                    : MountedPattern.laneEnd(Vec3.ZERO, FORWARD, lane)
                    .subtract(MountedPattern.laneStart(Vec3.ZERO, FORWARD, lane));
            poses.pushPose();
            translate(poses, horse);
            poses.mulPose(Axis.YP.rotation((float) Math.atan2(direction.x, direction.z)));
            new TrialConstructModel(poses, record).drawMount(phase);
            poses.popPose();
        }
        if (move == Move.RELAY && t >= RelayPath.LAUNCH && t <= RelayPath.CATCH) {
            Vec3 wheel = RelayPath.position(Vec3.ZERO, goal, t);
            poses.pushPose();
            translate(poses, wheel);
            ThrownCleaver.draw(poses, record, FORWARD, t);
            poses.popPose();
        }
        if (!poses.clear()) throw new IllegalStateException("Unbalanced transforms " + move + " " + t);
        return frame;
    }

    private static void translate(PoseStack poses, Vec3 offset) {
        poses.translate(offset.x / MountedScale.SCALE, offset.y / MountedScale.SCALE, offset.z / MountedScale.SCALE);
    }

    public static void main(String[] args) throws IOException {
        MountedAnimation.load(Path.of("src/main/resources/assets/elder_bosses/boss/mounted_trial/motion.bin"));
        try (var reader = Files.newBufferedReader(Path.of("src/main/resources/assets/elder_bosses/boss/mounted_trial/parts.json"))) {
            TrialMesh.read(reader);
        }
        Map<String, List<Map<String, float[]>>> animation = new LinkedHashMap<>();
        for (Move move : Move.values()) {
            int length = switch (move) {
                case IDLE, DORMANT -> 67;
                case APPROACH -> 27;
                case LEASH -> 24;
                case STAGGER -> 50;
                default -> MountedPattern.duration(move);
            };
            var frames = new ArrayList<Map<String, float[]>>();
            for (int tick = 0; tick <= length; tick++) frames.add(sample(move, tick, false));
            animation.put(move.name(), frames);
        }
        var hurt = new ArrayList<Map<String, float[]>>();
        for (int tick = 0; tick <= 10; tick++) hurt.add(sample(Move.IDLE, tick, true));
        animation.put("HURT", hurt);
        Path out = Path.of("build/putrescent-review/knight-poses.json");
        Files.createDirectories(out.getParent());
        try (var writer = Files.newBufferedWriter(out)) {
            new Gson().toJson(animation, writer);
        }
        System.out.printf("%d clips, %d frames%n", animation.size(), animation.values().stream().mapToInt(List::size).sum());
    }
}
