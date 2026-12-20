package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.combat.mounted.MountedRanges.Key.*;
import static com.tonywww.elder_bosses.combat.mounted.MountedDamage.*;
import com.tonywww.elder_bosses.combat.hit.ShieldBlockProbe;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.geometry.Capsule;
import com.tonywww.elder_bosses.combat.geometry.Circle;
import com.tonywww.elder_bosses.combat.geometry.HorizontalShape;
import com.tonywww.elder_bosses.combat.geometry.Sector;
import com.tonywww.elder_bosses.combat.hit.HitId;
import com.tonywww.elder_bosses.combat.hit.HitRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class TrialHits {
    private final MountedTrialEntity rider;
    private final TrialContactEffects effects = new TrialContactEffects();
    private final HitRegistry hits = new HitRegistry();
    private final Map<UUID, Long> lastContact = new HashMap<>();
    private record Sample(long time, Vec3 point) {}
    private final Map<UUID, Sample> lastFeet = new HashMap<>();
    private long action;

    TrialHits(MountedTrialEntity rider) {
        this.rider = rider;
    }

    void reset() {
        action++;
        hits.clear();
        lastContact.clear();
        lastFeet.clear();
    }

    void technique(int tick, Vec3 previous) {
        Move move = rider.moveKind();
        MountedTechnique.Strike strike = rider.hitboxes().strike(move, tick);
        if (strike == null || tick < strike.start()) return;
        Vec3 facing = rider.forward(), at = rider.position();
        HorizontalShape shape;
        if (strike.hoof()) {
            Vec3 hoof = MountedTechnique.hoofCenter(at, facing);
            shape = new Circle(hoof.x, hoof.z, strike.radius());
        } else if (strike.sector()) {
            // The hook has completed its step by the time the first active tick is evaluated.
            shape = new Sector(at.x, at.z, facing.x, facing.z, strike.radius(), strike.halfAngle());
        } else if (strike.line()) {
            Vec3 from = MountedTechnique.lineStart(move, rider.center(), facing);
            Vec3 to = MountedTechnique.lineEnd(move, rider.center(), facing, rider, strike);
            if (from.distanceToSqr(to) < 1.0e-8) return;
            shape = new Capsule(from.x, from.z, to.x, to.z, strike.radius());
        } else {
            if (move == Move.RUSH_THROW) {
                previous = MountedTechnique.cuttingEdge(move, rider.center(), rider.aim(), tick - 1);
                at = MountedTechnique.cuttingEdge(move, rider.center(), rider.aim(), tick);
            }
            shape = new Capsule(previous.x, previous.z, at.x, at.z, strike.radius());
        }
        physical(strike.segment(), shape, strike.damage());
    }

    void split(TrialFrame frame, int phase, Vec3 previous, TrialMountEntity mount) {
        Vec3 at = rider.position();
        MountedRanges ranges = rider.hitboxes();
        if (phase >= 28 && phase < 32) {
            physical(0, new Circle(at.x, at.z, ranges.get(SPLIT_IMPACT_RADIUS)), SPLIT_IMPACT);
        } else if (phase >= 40 && phase < 44 || phase >= 68 && phase < 72) {
            physical(phase < 64 ? 1 : 3,
                    new Capsule(previous.x, previous.z, at.x, at.z, ranges.get(ROLL_RADIUS)), ROLL);
        } else if (mount != null && MountedPattern.charging(phase)) {
            Vec3 start = frame.mount(phase - 1), end = mount.position();
            // By the end of a step the steed can be behind a player facing the charge.
            DamageSource charge = new DamageSource(rider.damageSources().mobAttack(rider).typeHolder(),
                    mount, rider, start);
            physical(phase < 64 ? 2 : 4, new Capsule(start.x, start.z, end.x, end.z, ranges.get(CHARGE_RADIUS)),
                    CHARGE, mount, charge);
        } else if (phase >= 101 && phase < 106) {
            Vec3 facing = rider.forward();
            physical(5, new Sector(at.x, at.z, facing.x, facing.z,
                    ranges.get(FINISH_RADIUS), ranges.angle(FINISH_HALF_ANGLE)), FINISH);
        }
    }

    private void physical(int segment, HorizontalShape shape, MountedDamage damage) {
        physical(segment, shape, damage, rider, rider.damageSources().mobAttack(rider));
    }

    private void physical(int segment, HorizontalShape shape, MountedDamage damage, Entity actor, DamageSource source) {
        long sequence = action;
        double height = rider.hitboxes().get(damage == SPIT ? SPIT_HEIGHT : PHYSICAL_HEIGHT);
        for (LivingEntity target : rider.participants()) {
            if (!target.isAlive() || !shape.contains(target.getX(), target.getZ())) continue;
            double ground = groundAt(target);
            // A physical swing still crosses a gap at the attacker's height.
            if (!Double.isFinite(ground)) ground = actor.getY();
            if (target.getY() > ground + height || target.getBoundingBox().maxY < ground) continue;
            if (rider.moveKind() == Move.SPIT) {
                if (!MountedTechnique.sprayReaches(rider, rider.center(), target)) continue;
            } else if (Math.abs(ground - actor.getY()) > TrialSurface.DROP
                    && !MountedTechnique.visibleAcrossSlope(actor, target)) continue;
            strike(target, segment, damage, source);
            if (sequence != action || !rider.canContinueAttack()) return;
        }
    }

    private double groundAt(LivingEntity target) {
        return TrialSurface.support(rider.level(), target.getX(), target.getZ(),
                rider.arena().y, target.getBbWidth(), rider.center().y);
    }

    void relay(int tick, Vec3 from, Vec3 to) {
        if (tick < RelayPath.LAUNCH || tick > RelayPath.CATCH) return;
        boolean returning = tick > RelayPath.RETURN;
        for (LivingEntity target : rider.participants()) {
            if (!target.isAlive()) continue;
            Vec3 feet = target.position();
            Vec3 previous = previousPosition(target, feet);
            if (!RelayPath.active(tick) || !RelayPath.hits(from, to, previous, feet,
                    target.getBbWidth(), target.getBbHeight(), rider.hitboxes().relayRadius(returning))) continue;
            // Shield direction follows the wheel on its return; ownership stays with the caster.
            DamageSource source = new DamageSource(rider.damageSources().mobAttack(rider).typeHolder(),
                    rider, rider, from);
            strike(target, returning ? 1 : 0, returning ? RETURNING : OUTBOUND, source);
            if (!rider.canContinueAttack()) return;
        }
    }

    private Vec3 previousPosition(LivingEntity target, Vec3 point) {
        long now = rider.level().getGameTime();
        Sample previous = lastFeet.put(target.getUUID(), new Sample(now, point));
        return previous == null || previous.time() != now - 1 || previous.point().distanceToSqr(point) > 16
                ? point : previous.point();
    }

    void wave(int tick) {
        Move move = rider.moveKind();
        boolean pulse = move == Move.PULSE;
        int start = pulse ? MountedPattern.waveStart(0) : FrostWave.launch(move);
        if (tick < start - 1 || !pulse && tick > FrostWave.finish(move)) return;
        MountedDamage damage = pulse ? PULSE : move == Move.UNDERTOW ? UNDERTOW : FAN;
        for (LivingEntity target : rider.participants()) {
            if (!target.isAlive()) continue;
            // Keep the engagement margin free of invisible wave damage outside the rendered disk.
            if (target.position().subtract(rider.arena()).horizontalDistanceSqr()
                    > MountedTrialEntity.ARENA_RADIUS * MountedTrialEntity.ARENA_RADIUS) {
                lastFeet.remove(target.getUUID());
                continue;
            }
            double ground = groundAt(target);
            if (!Double.isFinite(ground) || target.getBoundingBox().maxY < ground) {
                lastFeet.remove(target.getUUID());
                continue;
            }
            // Interpolate clearance above each local tread, not altitude above the emitter.
            Vec3 feet = target.position().add(0, rider.center().y - ground, 0);
            Vec3 previous = previousPosition(target, feet);
            double width = target.getBbWidth() * 0.5;
            for (int index = 0; index < (pulse ? 3 : 1); index++) {
                boolean contact = pulse
                        ? MountedPattern.waveHits(index, tick, rider.center(), previous, feet, width, rider.hitboxes())
                        : FrostWave.hits(move, tick, rider.center(), rider.forward(), previous, feet, width, rider.hitboxes());
                if (!contact) continue;
                long sequence = action;
                boolean landed = strike(target, index, damage, rider.damageSources().indirectMagic(rider, rider));
                if (sequence != action || !rider.canContinueAttack()) return;
                if (landed && target.isAlive() && target.level() == rider.level()) {
                    rider.applyFrost(target);
                    if (!rider.canContinueAttack()) return;
                }
            }
        }
    }

    private boolean strike(LivingEntity target, int segment, MountedDamage damage, DamageSource source) {
        UUID targetId = target.getUUID();
        long now = rider.level().getGameTime();
        // A segment brushing the player during protection can still connect later in its active window.
        if (now - lastContact.getOrDefault(targetId, now - 10) < 10) return false;
        if (source.getDirectEntity() instanceof TrialMountEntity horse) {
            if (horse.level().clip(new ClipContext(horse.getEyePosition(), target.getEyePosition(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, horse)).getType() != HitResult.Type.MISS) {
                return false;
            }
        } else if (!rider.hasLineOfSight(target)) return false;
        if (!hits.claim(new HitId(action, segment), targetId)) return false;
        double amount = rider.attackDamage(damage) * damage.segmentShare(segment);
        if (amount <= 0) return false;
        lastContact.put(targetId, now);
        float before = target.getHealth();
        boolean landed;
        boolean blocked;
        try (var probe = ShieldBlockProbe.begin(target, source)) {
            landed = target.hurt(source, (float) amount) && target.getHealth() < before;
            blocked = probe.actualBlockedDamage() > 0;
        }
        if (landed || blocked) effects.contact(rider, target, damage, segment, source, blocked);
        return landed;
    }
}
