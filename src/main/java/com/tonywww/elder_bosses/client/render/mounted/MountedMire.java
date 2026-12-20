package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;
import static com.tonywww.elder_bosses.client.render.mounted.MireSurface.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.combat.mounted.TrialSurface;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A shallow facing-independent ground layer and the steed's moving contact with it. */
final class MountedMire {
    private static final float RADIUS = (float) MountedTrialEntity.ARENA_RADIUS;
    private static final float DEPTH = 3F / 16;
    // Render-thread only. Values contain numbers and cell masks, never a level or entity reference.
    private static final WeakHashMap<Entity, Trail> TRAILS = new WeakHashMap<>();

    private final Entity actor;
    private final Trail trail;
    private final Vec3 root, arena;
    private final float partial, fade, rise, sin, cos;
    private final double rangeSq;
    private double x, y, z;
    private float height, speed, wet;
    private Quaternionf hipRotation;

    private MountedMire(Entity actor, Vec3 root, float yaw, float partial, double range) {
        this.actor = actor;
        this.root = root;
        this.partial = partial;
        this.sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
        this.cos = Mth.cos(yaw * Mth.DEG_TO_RAD);
        this.rangeSq = range * range;
        this.trail = TRAILS.computeIfAbsent(actor, unused -> new Trail());
        if (actor instanceof MountedTrialEntity knight) {
            arena = knight.arena();
            // Only bound encounters raise a full disk at the arena's authored floor height.
            fade = knight.arenaVeil(partial);
            rise = DEPTH * fade;
        } else {
            arena = null;
            fade = 0;
            rise = detachedRise(actor, root, partial);
        }
    }

    /** Visual height only. Contact, terrain and low-wave collision always use the real floor. */
    static float surfaceRise(MountedTrialEntity knight, float partial) {
        var config = ElderBossesCommonConfig.VALUES.skillVfx();
        if (!config.enabled() || knight.isInvisible()) return 0;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return nearby(knight.arena(), eye.x, eye.y, eye.z, config.renderDistance())
                ? DEPTH * knight.arenaVeil(partial) : 0;
    }

    // A detached horse is rendered independently. Reuse the active rider's waterline
    // without issuing an entity search, keeping standalone trial tracks on the ground.
    static float detachedRise(Entity mount, Vec3 root, float partial) {
        for (Entity source : TRAILS.keySet()) {
            if (!(source instanceof MountedTrialEntity rider) || rider.isRemoved()
                    || rider.level() != mount.level() || !MountedPattern.split(rider.moveKind())) continue;
            Vec3 center = rider.arena();
            double dx = root.x - center.x, dz = root.z - center.z;
            if (dx*dx + dz*dz <= RADIUS*RADIUS && Math.abs(root.y - center.y) <= MountedTrialEntity.ARENA_HEIGHT) {
                return surfaceRise(rider, partial);
            }
        }
        return 0;
    }

    static boolean inView(MountedTrialEntity actor, Frustum camera, double x, double y, double z) {
        if (actor.isInvisible() || actor.moveKind() == Move.DORMANT || ClientShaderWorldPass.renderingShadow()) {
            return false;
        }
        var config = ElderBossesCommonConfig.VALUES.skillVfx();
        if (!config.enabled()) return false;
        Vec3 c = actor.arena();
        double r = RADIUS + WAKE_RADIUS;
        double h = MountedTrialEntity.ARENA_HEIGHT;
        return nearby(c, x, y, z, config.renderDistance())
                && camera.isVisible(new AABB(c.x - r, c.y - h, c.z - r, c.x + r, c.y + h + 3, c.z + r));
    }

    private static boolean nearby(Vec3 c, double x, double y, double z, double range) {
        double dx = x - c.x, dz = z - c.z;
        double reach = RADIUS + range;
        return Math.abs(y - c.y) < range + MountedTrialEntity.ARENA_HEIGHT + 3 && dx*dx + dz*dz < reach*reach;
    }

    static MountedMire prepare(Entity entity, Vec3 root, float yaw, float partial) {
        var config = ElderBossesCommonConfig.VALUES.skillVfx();
        if (!config.enabled() || ClientShaderWorldPass.renderingShadow()) return null;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double range = config.renderDistance();
        if (entity instanceof MountedTrialEntity knight) {
            if (!nearby(knight.arena(), eye.x, eye.y, eye.z, range)) return null;
        } else if (root.distanceToSqr(eye) > range * range) return null;
        return new MountedMire(entity, root, yaw, partial, range);
    }

    /** Called from the actual leg pose, including dives, emergence, buckling and the separate mount. */
    boolean contact(Vector3f frame, Quaternionf body, float run, float dive, float lift) {
        // Inside the 10 x 9 x 13 trailing fold of FRAME. Use the animated joint in all
        // three axes so the stream stays attached during turns, rears and dives.
        Vector3f hip = new Vector3f(-.75F, -7, -9.5F).rotate(body).add(frame);
        x = root.x + (hip.x * cos - hip.z * sin) * SCALE / 16;
        z = root.z + (hip.z * cos + hip.x * sin) * SCALE / 16;
        y = TrialSurface.height(actor.level(), x, z, arena == null ? root.y : arena.y, root.y);
        if (!Double.isFinite(y) || Math.abs(y - root.y) > 2) return false;
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x,y,z) > rangeSq) {
            return false;
        }
        hipRotation = body;
        height = Math.max(0, (float) (root.y - y) + (hip.y + lift - 48 * dive) * SCALE / 16);
        wet = 1 - TrialConstructModel.ease(dive * 100, 22, 90);
        speed = run;
        return true;
    }

    // Keep the cheap single quad on the authored waterline. A raised tread
    // needs a mask even when the encounter still has an arena-wide floor.
    private boolean onCourt(double ground) {
        return fade > 0 && Math.abs(ground - arena.y) < .002;
    }

    void render(PoseStack poses, MultiBufferSource buffers, int packed) {
        long now = actor.level().getGameTime();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (trail.tick != now) {
            if (now < trail.tick || now - trail.tick > 20) trail.reset();
            if (actor instanceof MountedTrialEntity knight && knight.isAlive()
                    && knight.moveKind() != Move.DORMANT && knight.moveKind() != Move.LEASH) {
                footsteps(eye, now);
            }
            if (wet > .2F && trail.touching && now - trail.tick <= 2) {
                double dx = x - trail.x, dz = z - trail.z;
                double distance = (dx*dx + dz*dz) / (SCALE * SCALE);
                if (distance > .0016 && distance < 16 && now - trail.lastWake >= (distance > .5 ? 1 : 3)) {
                    trail.add(actor, trail.x, trail.y, trail.z, now, true, onCourt(trail.y),
                            .63F + .34F * Math.min(1, (float) distance * 4));
                    trail.lastWake = now;
                }
            }
            trail.tick = now;
            trail.touching = wet > .2F;
            trail.x = x;
            trail.y = y;
            trail.z = z;
        }
        Vec3 origin = new Vec3(Mth.lerp(partial, actor.xOld, actor.getX()),
                Mth.lerp(partial, actor.yOld, actor.getY()), Mth.lerp(partial, actor.zOld, actor.getZ()));
        MireSurface surface = new MireSurface(poses.last(), buffers, origin, packed, rise);
        if (fade > 0) surface.court(arena, RADIUS, fade);
        if (wet > .01F) {
            boolean flat = onCourt(y);
            if (!flat && (trail.hip == null || !trail.hip.covers(x, y, z) || now - trail.refreshed > 5)) {
                trail.hip = new MireFootprint(actor.level(), x, y, z, HIP_RADIUS);
                trail.refreshed = now;
            }
            surface.patch(x, y, z, HIP_RADIUS, POOL, .98F * wet, flat ? null : trail.hip);
        }
        for (int i = 0; i < trail.ripples.length; i++) {
            Ripple ripple = trail.ripples[i];
            if (ripple == null) continue;
            float age = (now - ripple.start + partial) / (ripple.heavy ? 17 : 13);
            if (age >= 1 || age < 0) {
                trail.ripples[i] = null;
                continue;
            }
            if (eye.distanceToSqr(ripple.x, ripple.y, ripple.z) > rangeSq) continue;
            int mode = (ripple.heavy ? 140 : 1) + Math.round(100 * age);
            surface.patch(ripple.x, ripple.y, ripple.z, ripple.heavy ? WAKE_RADIUS : STEP_RADIUS,
                    mode, ripple.strength, ripple.clip);
        }
        if (wet > .01F) surface.skirt(x, y, z, height, hipRotation, sin, cos, speed, now % 300 + partial);
    }

    private void footsteps(Vec3 eye, long tick) {
        int remaining = 4;
        for (Player player : actor.level().players()) {
            if (!player.isAlive() || player.isSpectator() || player.isInvisible() || !player.onGround()
                    || player.isPassenger() || player.isInWater() || player.distanceToSqr(eye) > rangeSq) continue;
            double dx = player.getX() - player.xOld, dz = player.getZ() - player.zOld;
            double movement = Math.sqrt(dx*dx + dz*dz);
            if (movement < .025 || movement > 1.5) continue;
            int interval = movement > .245 ? 3 : movement > .125 ? 4 : 6;
            int step = player.tickCount + player.getId();
            if (step % interval != 0) continue;
            double side = (step / interval % 2 == 0 ? .13 : -.13) / movement;
            double px = player.getX() + dz * side, pz = player.getZ() - dx * side;
            if ((px - arena.x)*(px - arena.x) + (pz - arena.z)*(pz - arena.z) > RADIUS*RADIUS) continue;
            double ground = TrialSurface.height(actor.level(), px, pz, arena.y, player.getY());
            if (!Double.isFinite(ground) || Math.abs(ground - player.getY()) > .09) continue;
            trail.add(actor, px, ground, pz, tick, false, onCourt(ground), player.isSprinting() ? .98F : .82F);
            if (--remaining == 0) break;
        }
    }

    private record Ripple(double x, double y, double z, long start, boolean heavy,
                          float strength, MireFootprint clip) {}

    private static final class Trail {
        final Ripple[] ripples = new Ripple[32];
        MireFootprint hip;
        int next;
        long tick = -1, lastWake, refreshed;
        boolean touching;
        double x, y, z;

        void add(Entity actor, double x, double y, double z, long tick, boolean heavy, boolean flat, float strength) {
            MireFootprint clip = flat ? null : new MireFootprint(actor.level(), x, y, z,
                    heavy ? WAKE_RADIUS : STEP_RADIUS);
            ripples[next] = new Ripple(x, y, z, tick, heavy, strength, clip);
            next = (next + 1) % ripples.length;
        }

        void reset() {
            java.util.Arrays.fill(ripples, null);
            touching = false;
            hip = null;
            lastWake = 0;
        }
    }
}
