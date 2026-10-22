package com.tonywww.elder_bosses.boss.malenia.server;

import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaCombatState;
import com.tonywww.elder_bosses.combat.damage.ModDamageTypeTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** User-requested defense between skills. The reaction has no attack intents. */
public final class MaleniaPassiveDefense {
    public static final int REACTION_CLIP=3024;
    public static final double REACTION_SPEED=2;
    private MaleniaPassiveDefense() {}

    public static boolean eligible(MaleniaCombatState state, boolean hasSkill) {
        return !hasSkill && (state==MaleniaCombatState.PHASE_1 || state==MaleniaCombatState.PHASE_2);
    }

    public static boolean ranged(boolean projectile, boolean excluded, double ownerDistanceSquared, double deflectDistance) {
        return !excluded && (projectile || ownerDistanceSquared>=deflectDistance*deflectDistance);
    }

    public static double distanceSquared(AABB body, Vec3 point) {
        double x=Math.max(body.minX-point.x,Math.max(0,point.x-body.maxX));
        double y=Math.max(body.minY-point.y,Math.max(0,point.y-body.maxY));
        double z=Math.max(body.minZ-point.z,Math.max(0,point.z-body.maxZ));
        return x*x+y*y+z*z;
    }

    public static boolean ranged(LivingEntity boss, DamageSource source, double deflectDistance) {
        boolean excluded=source.is(ModDamageTypeTags.BYPASSES_BOSS_SCALING)
                || source.is(ModDamageTypeTags.FORCED_DEATH) || source.is(ModDamageTypeTags.NON_RANGED)
                || source.is(ModDamageTypeTags.POISON) || source.is(ModDamageTypeTags.WITHER)
                || source.is(ModDamageTypeTags.BLEED_TRIGGER) || source.is(ModDamageTypeTags.FROST_TRIGGER);
        var owner=source.getEntity();
        if(owner==null && source.getDirectEntity() instanceof Projectile projectile)owner=projectile.getOwner();
        if(owner==boss)return false;
        double distance=owner instanceof LivingEntity ? distanceSquared(boss.getBoundingBox(),owner.position()) : -1;
        return ranged(source.getDirectEntity() instanceof Projectile || source.is(DamageTypeTags.IS_PROJECTILE),
                excluded,distance,deflectDistance);
    }
}
