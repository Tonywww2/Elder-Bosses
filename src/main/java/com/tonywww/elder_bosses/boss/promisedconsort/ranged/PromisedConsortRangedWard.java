package com.tonywww.elder_bosses.boss.promisedconsort.ranged;

import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** The source AI's ranged mode, independent of removed legacy defense actions. */
public final class PromisedConsortRangedWard {
    private final PromisedConsortEntity boss;
    private boolean retaliating;
    public PromisedConsortRangedWard(PromisedConsortEntity boss) {this.boss=boss;}
    public void tick() {
        if(!boss.rangedDefending()) return;
        var box=boss.getBoundingBox().inflate(2);
        for(var projectile:boss.level().getEntitiesOfClass(Projectile.class,box,
                p->!p.isRemoved() && p.getOwner()!=boss && incoming(p.position(),p.getDeltaMovement(),boss.getBoundingBox().getCenter()))) reflect(projectile);
    }
    public static boolean incoming(Vec3 position,Vec3 velocity,Vec3 center) {
        return velocity.lengthSqr()>1e-8 && center.subtract(position).dot(velocity)>0;
    }
    public boolean reflect(Projectile projectile) {
        if(!boss.rangedDefending() || projectile.isRemoved() || projectile.getOwner()==boss
                || boss.blocksProjectile(projectile)) return false;
        var shooter=projectile.getOwner();
        Vec3 velocity=projectile.getDeltaMovement();
        Vec3 aim=shooter!=null && shooter.isAlive()?shooter.getBoundingBox().getCenter().subtract(projectile.position()):velocity.scale(-1);
        if(aim.lengthSqr()<1e-8) aim=boss.getLookAngle();
        Vec3 direction=aim.normalize();double speed=Math.max(.5,velocity.length());
        projectile.setOwner(boss);
        projectile.shoot(direction.x,direction.y,direction.z,(float)speed,0);
        // Fireballs in 1.20 keep a separate acceleration vector; reverse it too.
        //? if forge {
        if(projectile instanceof AbstractHurtingProjectile fireball) {
            double power=Math.sqrt(fireball.xPower*fireball.xPower+fireball.yPower*fireball.yPower+fireball.zPower*fireball.zPower);
            fireball.xPower=direction.x*power;fireball.yPower=direction.y*power;fireball.zPower=direction.z*power;
        }
        //?}
        var box=boss.getBoundingBox().inflate(projectile.getBbWidth()+.1);
        if(box.contains(projectile.position())) {
            Vec3 center=box.getCenter();
            double exit=Double.POSITIVE_INFINITY;
            if(Math.abs(direction.x)>1e-8) exit=Math.min(exit,(box.maxX-box.minX)/2/Math.abs(direction.x));
            if(Math.abs(direction.y)>1e-8) exit=Math.min(exit,(box.maxY-box.minY)/2/Math.abs(direction.y));
            if(Math.abs(direction.z)>1e-8) exit=Math.min(exit,(box.maxZ-box.minZ)/2/Math.abs(direction.z));
            Vec3 point=center.add(direction.scale(exit+.1));projectile.setPos(point.x,point.y,point.z);
        }
        projectile.hurtMarked=true;
        if(shooter instanceof LivingEntity attacker) retaliate(attacker);
        return true;
    }
    public void retaliate(LivingEntity attacker) {
        if(retaliating || attacker==boss || !attacker.isAlive() || attacker.level()!=boss.level() || boss.isAttackImmune(attacker)) return;
        double amount=boss.sourceRangedConfig().retaliationDamage(boss.getAttributeValue(Attributes.ATTACK_DAMAGE));
        if(amount<=0) return;
        retaliating=true;
        try {attacker.hurt(boss.damageSources().mobAttack(boss),(float)Math.min(Float.MAX_VALUE,amount));}
        finally {retaliating=false;}
    }
}
