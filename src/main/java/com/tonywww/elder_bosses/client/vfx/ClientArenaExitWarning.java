package com.tonywww.elder_bosses.client.vfx;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tonywww.elder_bosses.combat.targeting.EncounterBoundary;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Private server warnings remain visible even when the boss leaves entity tracking range. */
public final class ClientArenaExitWarning {
    /** Without an arena a boss can carry its range along, so the rim slides over from where it was last drawn. */
    private record Warning(Vec3 from, Vec3 center, double radius, double minY, double maxY,
                           long shown, long deadline, long expires) {
        Vec3 centerAt(double now) { return from.lerp(center, Mth.clamp((now - shown) / 10, 0, 1)); }
    }
    private static final Map<UUID, Warning> WARNINGS = new HashMap<>();
    // Refreshes arrive at most ten ticks apart. Don't leave a wall behind if its source unloads.
    private static final int STALE_TICKS = 15;
    private static final double FULL_STRENGTH_DISTANCE = 6;

    private ClientArenaExitWarning() {}

    public static void show(UUID boss, Vec3 center, double radius, double minY, double maxY, int remainingTicks) {
        var level = Minecraft.getInstance().level;
        if (level == null || remainingTicks <= 0 || !(radius > 0) || !Double.isFinite(radius)
                || !Double.isFinite(center.x) || !Double.isFinite(center.y) || !Double.isFinite(center.z)
                || !Double.isFinite(minY) || !Double.isFinite(maxY) || minY >= maxY) {
            hide(boss);
            return;
        }
        long now = level.getGameTime();
        Warning previous = WARNINGS.get(boss);
        WARNINGS.put(boss, new Warning(previous == null ? center : previous.centerAt(now), center, radius, minY, maxY,
                now, now + remainingTicks, now + Math.min(STALE_TICKS, remainingTicks)));
    }

    public static void hide(UUID boss) { WARNINGS.remove(boss); }
    public static void clear() { WARNINGS.clear(); }
    public static boolean hasEffects() { return !WARNINGS.isEmpty(); }
    static boolean active(UUID boss) { return WARNINGS.containsKey(boss); }

    public static void tick() {
        if (WARNINGS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) {
            clear();
            return;
        }
        long now = mc.level.getGameTime();
        WARNINGS.values().removeIf(warning -> now >= warning.expires);
    }

    public static void render(PoseStack poses, Camera camera, float partialTick) {
        if (WARNINGS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Vec3 view = camera.getPosition();
        Vec3 player = mc.player.getPosition(partialTick);
        double playerY = player.y;
        double now = mc.level.getGameTime() + (double) partialTick;
        var buffers = mc.renderBuffers().bufferSource();
        var consumer = buffers.getBuffer(Ring.TYPE);
        for (Warning warning : WARNINGS.values()) {
            Vec3 center = warning.centerAt(now);
            boolean verticalExit = playerY < warning.minY || playerY > warning.maxY;
            // Full strength outside. From the inside it fades in while the player approaches the rim.
            double inset = verticalExit ? 0 : warning.radius - player.subtract(center).horizontalDistance();
            float strength = (float) Mth.clamp((EncounterBoundary.PREVIEW_DISTANCE - inset)
                    / (EncounterBoundary.PREVIEW_DISTANCE - FULL_STRENGTH_DISTANCE), 0, 1);
            if (strength <= 0) continue;
            // Anchor the luminous seam to the floor. On hills raise/lower it only when necessary.
            double y = Mth.clamp(center.y, playerY - 1.5, playerY + .75) + .07;
            if (playerY > warning.maxY) y = warning.maxY;
            if (playerY < warning.minY) y = warning.minY;
            y = Mth.clamp(y, warning.minY, warning.maxY);
            poses.pushPose();
            try {
                poses.translate(center.x - view.x, y - view.y, center.z - view.z);
                draw(consumer, poses.last(), warning, now, y, verticalExit, strength);
            } finally {
                poses.popPose();
            }
        }
        buffers.endBatch(Ring.TYPE);
    }

    private static void draw(VertexConsumer out, PoseStack.Pose pose, Warning warning,
                             double now, double y, boolean verticalExit, float strength) {
        float radius = (float) warning.radius;
        // Turn the gradient down from the ceiling if the player flew out through the top.
        boolean invert = warning.maxY - y < 2.5 && y - warning.minY > warning.maxY - y;
        float height = (float) Math.min(4.5, invert ? y - warning.minY : warning.maxY - y) * (invert ? -1 : 1);
        float skirt = (float) Math.min(2, invert ? warning.maxY - y : y - warning.minY) * (invert ? 1 : -1);
        float pulse = (float) (.5 + .5 * Math.cos(now * Math.PI / 10));
        float urgency = (float) Mth.clamp(1 - (warning.deadline - now) / 24, 0, 1);
        int intensity = Math.round(72 + 23 * pulse + 28 * urgency);
        float dash = height * (.58f + .04f * pulse);
        int stride = radius < 48 ? 4 : radius < 256 ? 2 : 1;
        for (int i = 0; i < Ring.SIDES; i += stride) {
            int end = i + stride;
            // Fade inwards along the horizontal rim, and cover the cap gently on a vertical exit.
            band(out, pose, strength, i, end, radius, 0, 168, verticalExit ? 0 : Math.max(0, radius - .8f),
                    0, verticalExit ? 15 : 0, 0xff2720);
            if (skirt != 0) band(out, pose, strength, i, end, radius, skirt, 0, radius, 0, intensity, 0xd41022);
            band(out, pose, strength, i, end, radius, 0, intensity, radius, height, 0, 0xff1023);
            band(out, pose, strength, i, end, radius, 0, 210, radius, height * .032f, 160, 0xff4831);
            if ((i / stride & 1) == 0) {
                band(out, pose, strength, i, end, radius, dash, intensity + 36,
                        radius, dash + height * .026f, intensity, 0xff4432);
            }
        }
    }

    private static void band(VertexConsumer out, PoseStack.Pose pose, float strength, int a, int b, float r0, float y0,
                             int alpha0, float r1, float y1, int alpha1, int color) {
        alpha0 = Math.round(alpha0 * strength);
        alpha1 = Math.round(alpha1 * strength);
        vertex(out, pose, a, r0, y0, color, alpha0);
        vertex(out, pose, b, r0, y0, color, alpha0);
        vertex(out, pose, b, r1, y1, color, alpha1);
        vertex(out, pose, a, r1, y1, color, alpha1);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, int i, float radius, float y, int color, int alpha) {
        PlatformVertexConsumer.addPositionColor(out, pose, Ring.X[i] * radius, y, Ring.Z[i] * radius,
                color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
    }

    private static final class Ring extends RenderType {
        static final int SIDES = 512;
        static final float[] X = new float[SIDES + 1], Z = new float[SIDES + 1];
        static {
            for (int i = 0; i < SIDES; i++) {
                double angle = 2 * Math.PI * i / SIDES;
                X[i] = (float) Math.cos(angle);
                Z[i] = (float) Math.sin(angle);
            }
            X[SIDES] = X[0];
            Z[SIDES] = Z[0];
        }
        static final RenderType TYPE = create("elder_bosses_arena_exit", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 81920, false, false, CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
        private Ring() { super("unused", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                81920, false, false, () -> {}, () -> {}); }
    }
}
