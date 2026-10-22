package com.tonywww.elder_bosses.boss.malenia.source;

import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;

/** World scale for native actor paths, server attachments and attack volumes; client mesh scale is independent. */
public final class MaleniaSpatial {
    public static final float SCALE = 2.0F;
    public static final double PHASE_TWO_SLASH_RANGE = 1.25;
    public static final double SKILL_RANGE = 1.25;
    private MaleniaSpatial() {}

    public static double skillRangeMultiplier(boolean openingAeonia) {return openingAeonia?1:SKILL_RANGE;}

    public static double slashRangeMultiplier(
            com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId action,
            com.tonywww.elder_bosses.boss.malenia.domain.MaleniaPhase phase) {
        if(phase!=com.tonywww.elder_bosses.boss.malenia.domain.MaleniaPhase.PHASE_TWO)return 1;
        return switch(action) {
            case KICK, GRAB_IMPALE, SCARLET_AEONIA -> 1;
            default -> PHASE_TWO_SLASH_RANGE;
        };
    }

    public static double horizontalDistanceSquared(Vec3 first, Vec3 second) {
        double x = first.x - second.x, z = first.z - second.z;
        return x * x + z * z;
    }

    public static float trackingYaw(Vec3 actor, Vec3 target, float current, float maxTurn, double minimumDistance) {
        if(horizontalDistanceSquared(actor,target)<=minimumDistance*minimumDistance)return current;
        float desired=(float)Math.toDegrees(Math.atan2(actor.x-target.x,target.z-actor.z));
        return Mth.approachDegrees(current,desired,maxTurn);
    }

    /** Close distance between attacks, then circle instead of stopping or backing far away. */
    public static Vec3 cruiseDestination(Vec3 actor,Vec3 target,double nearRange,double minimumRange,boolean clockwise) {
        Vec3 outward=actor.subtract(target).multiply(1,0,1);
        double distance=outward.length();
        Vec3 radial=distance>1e-5?outward.scale(1/distance):new Vec3(0,0,1);
        if(distance>nearRange+1.5) return target.add(radial.scale(nearRange));
        double radius=Math.max(minimumRange,Math.min(nearRange,distance));
        double angle=(clockwise?1:-1)*Math.min(.6,2/Math.max(1,radius));
        double cos=Math.cos(angle),sin=Math.sin(angle);
        return target.add((radial.x*cos-radial.z*sin)*radius,0,(radial.x*sin+radial.z*cos)*radius);
    }

    public static MaleniaSourcePose.Point contactPoint(MaleniaSourcePose.Point point,
            MaleniaSourcePose.Point master, MaleniaSourcePose.Point rest, double range) {
        return new MaleniaSourcePose.Point((point.x()-master.x()+rest.x())*range,
                (point.y()-master.y()+rest.y())*SCALE,
                (point.z()-master.z()+rest.z())*range);
    }
}
