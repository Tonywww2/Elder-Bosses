package com.tonywww.elder_bosses.region.guard;

import com.tonywww.elder_bosses.boss.malenia.config.MaleniaConfigProvider;
import com.tonywww.elder_bosses.platforms.registry.ModBlocks;
import com.tonywww.elder_bosses.player.PlayerRotService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Collision and damage live exclusively on the server, including the straight, finite flight of each bolt. */
final class GuardStrikes {
    private final RegionGuardEntity guard;
    private Vec3 bolt, direction, mud;
    private double remaining;
    private long mudExpires;

    GuardStrikes(RegionGuardEntity guard) { this.guard = guard; }

    boolean inFlight() { return bolt != null; }
    void cancelShot() { bolt = null; }
    void reset() { bolt = mud = null; }

    private HitResult clip(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guard));
    }

    Vec3 floor(ServerLevel level, Vec3 feet) {
        HitResult hit = clip(level, feet.add(0, .4, 0), feet.add(0, -2, 0));
        return hit.getType() != HitResult.Type.MISS && guard.inside(level, hit.getLocation()) ? hit.getLocation() : null;
    }

    boolean wideLanding(ServerLevel level, Vec3 feet) {
        return RegionGuardEntity.supported(level, feet.add(.8, 0, 0))
                && RegionGuardEntity.supported(level, feet.add(-.8, 0, 0))
                && RegionGuardEntity.supported(level, feet.add(0, 0, .8))
                && RegionGuardEntity.supported(level, feet.add(0, 0, -.8));
    }

    private Vec3 muzzle() { return guard.position().add(0, guard.getBbHeight() * .68, 0); }

    private boolean validPath(ServerLevel level, Vec3 from, Vec3 to) {
        int steps = (int) Math.ceil(from.distanceTo(to) * 2);
        for (int i = 1; i <= steps; i++) {
            if (!guard.inside(level, from.lerp(to, (double) i / steps))) return false;
        }
        return clip(level, from, to).getType() == HitResult.Type.MISS;
    }

    boolean clearAim(ServerLevel level, GuardMove move, Vec3 aim) {
        return validPath(level, muzzle(), move.form == GuardMove.Form.STORM ? aim.add(0, .6, 0) : aim);
    }

    int release(ServerLevel level, GuardMove move) {
        guard.playSound(switch (move) {
            case SHUTTLE, SEED -> SoundEvents.SNOWBALL_THROW;
            case BOLT, BALLISTA -> SoundEvents.CROSSBOW_SHOOT;
            case LIGHTNING, STORM -> SoundEvents.LIGHTNING_BOLT_IMPACT;
            case CHAIN, SALUTE -> SoundEvents.ANVIL_LAND;
            case ALARM -> SoundEvents.BELL_BLOCK;
            case RIME -> SoundEvents.SNOW_BREAK;
            default -> SoundEvents.PLAYER_ATTACK_SWEEP;
        }, .85F, guard.kind().elite() ? .77F : 1.1F);
        switch (move.form) {
            case SHOT -> {
                bolt = muzzle();
                direction = guard.aimPoint().subtract(bolt).normalize();
                remaining = move.reach;
            }
            case CALL -> {
                if (move == GuardMove.ALARM) {
                    for (var ally : level.getEntitiesOfClass(RegionGuardEntity.class, guard.bounds())) {
                        if (ally != guard && ally.encounterId().equals(guard.encounterId())) ally.recall();
                    }
                }
            }
            case STORM -> storm(level, move);
            case DASH -> { return dash(level, move); }
            case SWEEP, LINE -> { return swing(level, move); }
        }
        return 0;
    }

    private void storm(ServerLevel level, GuardMove move) {
        Vec3 point = guard.aimPoint();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y + .2, point.z, 32, .83, .12, .83, .2);
        for (var player : level.players()) {
            Vec3 d = player.position().subtract(point);
            if (guard.eligible(level, player) && Math.abs(d.x) <= 1.5 && Math.abs(d.z) <= 1.5 && Math.abs(d.y) < 1.8
                    && validPath(level, point.add(0, .5, 0), player.getBoundingBox().getCenter())) {
                damage(level, move, player);
            }
        }
    }

    private int swing(ServerLevel level, GuardMove move) {
        Vec3 front = GuardCombat.horizontal(guard.aimPoint().subtract(guard.position()));
        Vec3 start = muzzle();
        Vec3 end = start.add(front.scale(move.reach));
        double reach = move.reach;
        if (move.form == GuardMove.Form.LINE) {
            reach = clip(level, start, end).getLocation().distanceTo(start);
            for (double i = .25; i <= reach; i += .25) {
                Vec3 step = guard.position().add(front.scale(i));
                if (!guard.inside(level, step) || move == GuardMove.RIME && !RegionGuardEntity.supported(level, step)) {
                    reach = i - .25;
                    break;
                }
            }
        }
        for (var player : level.players()) {
            if (!guard.eligible(level, player)) continue;
            Vec3 delta = player.position().subtract(guard.position());
            double along = delta.dot(front);
            if (Math.abs(delta.y) > 1.75 || along < 0 || along > reach) continue;
            if (move.form == GuardMove.Form.LINE) {
                double radius = move == GuardMove.RIME || move == GuardMove.CHAIN ? 1 : .62;
                if (Math.abs(delta.x * front.z - delta.z * front.x) > radius) continue;
            } else if (delta.horizontalDistanceSqr() > reach * reach) continue;
            if (validPath(level, start, player.getBoundingBox().getCenter())) damage(level, move, player);
        }
        if (reach < move.reach - .01) {
            return move == GuardMove.CHAIN ? 16 : move == GuardMove.THRUST ? 10 : 0;
        }
        return 0;
    }

    private int dash(ServerLevel level, GuardMove move) {
        Vec3 origin = guard.position();
        Vec3 delta = guard.aimPoint().subtract(origin);
        Vec3 front = GuardCombat.horizontal(delta);
        double distance = move == GuardMove.DIVE ? Math.min(move.reach, delta.horizontalDistance()) : move.reach;
        boolean wet = false, blocked = false;
        Vec3 end = origin;
        int steps = (int) Math.ceil(distance * 5);
        for (int i = 1; i <= steps; i++) {
            Vec3 point = origin.add(front.scale(distance * i / steps));
            if (!guard.inside(level, point) || !RegionGuardEntity.supported(level, point)) break;
            AABB body = guard.getBoundingBox().move(point.subtract(origin));
            if (!level.noCollision(guard, body)) {
                blocked = true;
                break;
            }
            if (move == GuardMove.SKIM) {
                var pos = BlockPos.containing(point);
                wet |= level.getFluidState(pos).is(FluidTags.WATER)
                        || level.getBlockState(pos.below()).is(ModBlocks.HALIGTREE_SHALLOW_WATER.get());
            }
            end = point;
        }
        if (move == GuardMove.DIVE && end.distanceToSqr(guard.aimPoint()) > 1.5) return 0;
        guard.setPos(end);
        guard.aimAt(end);
        if (wet) {
            mud = end;
            mudExpires = level.getGameTime() + 40;
        }
        Vec3 center = origin.add(0, guard.getBbHeight() * .5, 0);
        Vec3 arrival = end.add(0, guard.getBbHeight() * .5, 0);
        for (var player : level.players()) {
            if (!guard.eligible(level, player)) continue;
            var box = player.getBoundingBox().inflate(.35, .15, .35);
            boolean hit = move == GuardMove.DIVE ? player.position().distanceToSqr(end) <= 1.35
                    : box.contains(center) || box.clip(center, arrival).isPresent();
            if (hit && validPath(level, arrival, player.getBoundingBox().getCenter())) damage(level, move, player);
        }
        return !blocked ? 0 : move == GuardMove.WEDGE ? 12 : move == GuardMove.SCISSORS ? 10 : 0;
    }

    void tick(ServerLevel level) {
        if (bolt != null) fly(level, guard.moveInProgress());
        if (mud == null) return;
        if (level.getGameTime() >= mudExpires) {
            mud = null;
            return;
        }
        if (level.getGameTime() % 4 != 0) return;
        level.sendParticles(ParticleTypes.SPLASH, mud.x, mud.y + .06, mud.z, 6, .58, .01, .58, .03);
        for (var player : level.players()) {
            Vec3 offset = player.position().subtract(mud);
            if (guard.eligible(level, player) && Math.abs(offset.x) <= 1 && Math.abs(offset.z) <= 1
                    && Math.abs(offset.y) < .5) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 0, true, false));
            }
        }
    }

    private void fly(ServerLevel level, GuardMove move) {
        double step = Math.min(remaining, move.velocity());
        Vec3 wanted = bolt.add(direction.scale(step));
        Vec3 end = clip(level, bolt, wanted).getLocation();
        boolean stop = end.distanceToSqr(wanted) > .0001;
        int samples = (int) Math.ceil(step * 4);
        for (int i = 1; i <= samples; i++) {
            if (!guard.inside(level, bolt.lerp(end, (double) i / samples))) {
                end = bolt.lerp(end, (double) (i - 1) / samples);
                stop = true;
                break;
            }
        }
        ServerPlayer hit = null;
        for (var player : level.players()) {
            if (!guard.eligible(level, player)) continue;
            AABB box = player.getBoundingBox().inflate(.08);
            Vec3 entry = box.contains(bolt) ? bolt : box.clip(bolt, end).orElse(null);
            if (entry != null && validPath(level, bolt, entry)) {
                hit = player;
                end = entry;
            }
        }
        if (hit != null) damage(level, move, hit);
        remaining -= step;
        if (stop || hit != null || remaining <= 0) {
            level.sendParticles(move == GuardMove.SEED ? ParticleTypes.SPORE_BLOSSOM_AIR : ParticleTypes.CRIT,
                    end.x, end.y, end.z, 6, .12, .12, .12, .06);
            guard.aimAt(guard.position());
            bolt = null;
        } else bolt = end;
    }

    private void damage(ServerLevel level, GuardMove move, ServerPlayer player) {
        Vec3 momentum = player.getDeltaMovement();
        float health = player.getHealth();
        double base = guard.getAttributeValue(Attributes.ATTACK_DAMAGE);
        boolean damaged = player.hurt(guard.damageSources().mobAttack(guard), (float) (base * move.multiplier));
        // Vanilla damage adds its own impulse. Keep narrow ledges safe, including a completely shielded hit.
        player.setDeltaMovement(momentum);
        if (!damaged || !player.isAlive() || player.getHealth() >= health) return;
        if (move == GuardMove.STITCH || move == GuardMove.ROOTS) {
            PlayerRotService.addBuildup(player, move == GuardMove.STITCH ? 6 : 10, base,
                    MaleniaConfigProvider.snapshot().scarletRot());
        } else if (move == GuardMove.GALE && player.onGround()) {
            Vec3 away = GuardCombat.horizontal(player.position().subtract(guard.position()));
            Vec3 destination = player.position().add(away);
            if (guard.inside(level, destination) && RegionGuardEntity.supported(level, destination)
                    && level.noCollision(player, player.getBoundingBox().expandTowards(away))) {
                player.setDeltaMovement(momentum.add(away.scale(.18)));
                player.hurtMarked = true;
            }
        }
    }
}
