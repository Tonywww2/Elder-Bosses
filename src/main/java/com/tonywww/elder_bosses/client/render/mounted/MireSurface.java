package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Opaque mud hides the glass light wells. Fading banks and ripples only write colour. */
final class MireSurface {
    static final int POOL = 128;
    private static final int COURT = 0, SKIRT = 255;
    static final float HIP_RADIUS = 1.75F * SCALE, STEP_RADIUS = 1.25F, WAKE_RADIUS = 2 * SCALE;
    private static final int SIDES = 24, BANK_SIDES = 96;
    private static final float[] X = new float[BANK_SIDES + 1], Z = new float[BANK_SIDES + 1];
    static {
        for (int i = 0; i <= BANK_SIDES; i++) {
            float a = (i % BANK_SIDES) * Mth.TWO_PI / BANK_SIDES;
            X[i] = Mth.sin(a);
            Z[i] = Mth.cos(a);
        }
    }
    private final boolean procedural;
    private final MultiBufferSource buffers;
    private VertexConsumer out;
    private final PoseStack.Pose pose;
    private final Vec3 origin;
    private final float light, rise;
    private float cx, cy, cz, radius, opacity;
    private int mode;

    MireSurface(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 origin, int packed, float rise) {
        this.pose = pose;
        this.origin = origin;
        this.rise = rise;
        procedural = MireShader.loaded() && !ClientShaderWorldPass.shaderPackActive();
        this.buffers = buffers;
        light = .52F + .48F * Math.max((packed >> 4) & 15, (packed >> 20) & 15) / 15;
    }

    // A level centre with a sloping bank on the last block. Both shader paths
    // share this mesh. No second transparent sheet or per-block floor sampling.
    void court(Vec3 arena, float radius, float fade) {
        if (fade < .01F) return;
        cx = (float) (arena.x - origin.x);
        cy = (float) (arena.y - origin.y) + .005F + rise;
        cz = (float) (arena.z - origin.z);
        this.radius = radius;
        mode = COURT;
        opacity = fade;
        float inner = radius - 1;
        // Only a fully submerged floor should occlude subsequent translucent terrain.
        out = buffers.getBuffer(MireShader.layer(procedural, Math.round(fade * 255) == 255));
        for (int i = 0; i < BANK_SIDES; i += 2) {
            point(0, 0);
            point(inner * X[i], inner * Z[i]);
            point(inner * X[i + 1], inner * Z[i + 1]);
            point(inner * X[i + 2], inner * Z[i + 2]);
        }
        out = buffers.getBuffer(MireShader.layer(procedural, false));
        for (int i = 0; i < BANK_SIDES; i++) {
            bank(X[i], Z[i], X[i + 1], Z[i + 1], inner);
        }
    }

    private void bank(float ax, float az, float bx, float bz, float inner) {
        point(inner * ax, inner * az);
        point(radius * ax, radius * az, cy - rise, 0);
        point(radius * bx, radius * bz, cy - rise, 0);
        point(inner * bx, inner * bz);
    }

    void patch(double x, double y, double z, float radius, int mode, float strength, MireFootprint clip) {
        if (strength < .01F) return;
        if (out == null) out = buffers.getBuffer(MireShader.layer(procedural, false));
        this.cx = (float) (x - origin.x);
        this.cy = (float) (y - origin.y) + rise + (mode == POOL ? .007F : .009F);
        this.cz = (float) (z - origin.z);
        this.radius = radius;
        this.mode = mode;
        this.opacity = strength;
        if (clip != null && !clip.solid()) clip.draw(this, x, z, radius);
        else rect(-radius, -radius, radius, radius);
    }

    void rect(float x0, float z0, float x1, float z1) {
        if (x1 <= x0 || z1 <= z0) return;
        if (procedural) {
            quad(x0, z0, x1, z1);
            return;
        }
        // Under Iris/Oculus evaluate the ring profile at the vertices.
        float step = .25F;
        for (float x = x0; x < x1; x += step) {
            for (float z = z0; z < z1; z += step) {
                quad(x, z, Math.min(x1, x + step), Math.min(z1, z + step));
            }
        }
    }

    private void quad(float left, float near, float right, float far) {
        point(left, near);
        point(left, far);
        point(right, far);
        point(right, near);
    }

    private void point(float x, float z) {
        point(x, z, cy, opacity);
    }

    private void point(float x, float z, float y, float a) {
        if (mode == COURT) {
            // Light sampled at the rider should not thin out the entire cave's mud.
            int tint = procedural ? COURT : 144;
            vertex(cx + x, y, cz + z, tint, tint, tint, a, 0);
            return;
        }
        float s = x / radius, t = z / radius;
        int red, green, blue;
        if (procedural) {
            red = Math.round((s + 1) * 127.5F);
            green = Math.round((t + 1) * 127.5F);
            blue = mode;
            a *= light;
        } else {
            float d = Mth.sqrt(s*s + t*t);
            float tint = light;
            if (mode == POOL) {
                a *= Mth.clamp((1 - d) * 2.2F, 0, 1);
                tint *= .67F;
            } else {
                float age = (mode >= 140 ? mode - 140 : mode - 1) * .01F;
                float delta = d - (.15F + .78F * age * (1.65F - .65F * age));
                float rim = Mth.clamp(1 - Math.abs(delta) * 6, 0, 1);
                a *= (1 - age*age) * Math.max(rim, delta < 0 ? .48F * (1 - age) : 0);
                tint *= .39F + .61F * rim;
            }
            red = green = blue = Math.round(255 * tint);
        }
        vertex(cx + x, y, cz + z, red, green, blue, a, 0);
    }

    // The first ring sits inside the animated rump. The middle hangs under gravity,
    // then the last three bands spread along the waterline and fade into the pool.
    private static final float[] HEIGHT = {1, .80F, .56F, .34F, .15F, .056F, .014F, 0};
    private static final float[] WIDTH = {.22F, .33F, .40F, .49F, .64F, .88F, 1.14F, 1.36F};
    private static final float[] BEND = {1, .64F, .28F, .08F, 0, 0, 0, 0};
    private static final float[] ALPHA = {1, 1, 1, 1, 1, .91F, .56F, 0};
    private static final int LIP = 4;

    void skirt(double x, double y, double z, float height, Quaternionf hip,
               float sinYaw, float cosYaw, float run, float time) {
        height -= rise;
        if (height < .02F) return;
        cx = (float) (x - origin.x);
        cy = (float) (y - origin.y) + rise;
        cz = (float) (z - origin.z);
        float flow = time * (Mth.TWO_PI / 75);
        int tint = Math.round(255 * light);
        Vector3f last = new Vector3f(), bend = new Vector3f();
        // Finish the soft edge in the ripple batch. The solid core then occludes its back faces.
        for (int pass = 0; pass < 2; pass++) {
            boolean solid = pass == 1;
            out = buffers.getBuffer(MireShader.layer(procedural, solid));
            int first = solid ? 0 : LIP, end = solid ? LIP : HEIGHT.length - 1;
            float lastX = 0, lastZ = 0;
            for (int i = 0; i <= SIDES; i++) {
                int idx = i * BANK_SIDES / SIDES;
                float a = (i % SIDES) * Mth.TWO_PI / SIDES;
                float r = 1 + .095F * Mth.sin(3 * a + flow) + .06F * Mth.sin(7 * a - .75F * flow);
                float dx = X[idx] * r, dz = Z[idx] * r;
                float u = dx * WIDTH[0], v = dz * (WIDTH[0] + .06F);
                bend.set(u, 0, v).rotate(hip).sub(u, 0, v).mul(SCALE * Math.min(1, height / 1.45F));
                if (i > 0) {
                    for (int j = first; j < end; j++) {
                        skirtPoint(i - 1, lastX, lastZ, last, j, height, sinYaw, cosYaw, run, tint);
                        skirtPoint(i, dx, dz, bend, j, height, sinYaw, cosYaw, run, tint);
                        skirtPoint(i, dx, dz, bend, j + 1, height, sinYaw, cosYaw, run, tint);
                        skirtPoint(i - 1, lastX, lastZ, last, j + 1, height, sinYaw, cosYaw, run, tint);
                    }
                }
                lastX = dx;
                lastZ = dz;
                last.set(bend);
            }
        }
    }

    private void skirtPoint(int side, float x, float z, Vector3f bend, int j, float height,
                            float sin, float cos, float run, int tint) {
        float drop = 1 - HEIGHT[j];
        float across = x * WIDTH[j] * SCALE + bend.x * BEND[j];
        float along = SCALE * (z * (WIDTH[j] + .06F * HEIGHT[j]) - run * .46F * drop) + bend.z * BEND[j];
        float y = height * HEIGHT[j] * (1 + .12F * drop * Mth.sin(5 * x - 4 * z)) + bend.y * BEND[j];
        vertex(cx + across*cos - along*sin, cy + .008F + y, cz + across*sin + along*cos,
                procedural ? Math.round(255F * side / SIDES) : tint,
                procedural ? Math.round(255F * Mth.clamp(y / 8, 0, 1)) : tint,
                procedural ? SKIRT : tint, ALPHA[j], procedural ? 0 : y);
    }

    private void vertex(float x, float y, float z, int r, int g, int b, float alpha, float fold) {
        // Four world blocks per tile. Reduce the origin before converting to float,
        // preserving the 1/16 grid even far from spawn. Only the vertical fold adds rise.
        float u = ((float) (origin.x % 16) + x + fold * .65F) * .25F;
        float v = ((float) (origin.z % 16) + z + fold) * .25F;
        PlatformVertexConsumer.addPositionColorUv(out, pose, x, y, z, r, g, b, Math.round(alpha * 255), u, v);
    }
}
