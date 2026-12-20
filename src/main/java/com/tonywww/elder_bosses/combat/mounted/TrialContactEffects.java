package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.network.PutrescenceEffectPacket;
import com.tonywww.elder_bosses.network.PutrescenceEffectPacket.Kind;
import com.tonywww.elder_bosses.platforms.network.PlatformNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A real impact is independent of the attack's ground cue. Bound crowds before broadcasting to observers. */
final class TrialContactEffects {
    private static final int MAX_BROADCASTS = 8;
    private long tick = Long.MIN_VALUE;
    private int sent;

    void contact(MountedTrialEntity rider, LivingEntity target, MountedDamage attack, int segment,
                 DamageSource source, boolean blocked) {
        if (!(rider.level() instanceof ServerLevel level) || target.level() != level) return;
        if (tick != level.getGameTime()) {
            tick = level.getGameTime();
            sent = 0;
        }
        boolean broadcast = sent < MAX_BROADCASTS;
        if (!broadcast && !(target instanceof ServerPlayer)) return;
        Kind kind = blocked ? Kind.SHIELD_HIT : switch (attack) {
            case PULSE, UNDERTOW, FAN -> Kind.FROST_HIT;
            case SPIT, CHARGE, ROLL, STOMP -> Kind.MUD_HIT;
            case CRUSH -> segment == 0 ? Kind.BLADE_HIT : Kind.HEAVY_HIT;
            case SLAM, PUNISH, SPLIT_IMPACT, WHIRL_FINISH, FINISH -> Kind.HEAVY_HIT;
            default -> Kind.BLADE_HIT;
        };
        // A returning wheel and the detached horse have source positions distinct from the rider.
        Vec3 at = source.getSourcePosition();
        Vec3 near = (at == null ? rider.position() : at).subtract(target.position()).multiply(1, 0, 1);
        if (near.lengthSqr() < 1.0e-6) near = rider.forward().scale(-1);
        else near = near.normalize();
        double height = switch (kind) {
            case FROST_HIT, MUD_HIT -> .21;
            case SHIELD_HIT -> .62;
            default -> .5;
        };
        Vec3 point = target.position().add(near.scale(target.getBbWidth() * .5 + .04))
                .add(0, Math.min(1.6, target.getBbHeight() * height), 0);
        float yaw = (float) Math.toDegrees(Math.atan2(-near.x, near.z));
        float radius = kind == Kind.HEAVY_HIT ? .64F : .42F;
        var packet = new PutrescenceEffectPacket(kind, rider.getId(), point, yaw, radius);
        if (!broadcast) {
            PlatformNetwork.sendTo((ServerPlayer) target, packet);
            return;
        }
        sent++;
        for (var viewer : level.players()) {
            if (viewer.position().distanceToSqr(point) <= 32 * 32) PlatformNetwork.sendTo(viewer, packet);
        }
    }
}
