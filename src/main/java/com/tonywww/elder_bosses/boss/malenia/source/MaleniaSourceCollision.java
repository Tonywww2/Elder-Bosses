package com.tonywww.elder_bosses.boss.malenia.source;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.tonywww.elder_bosses.combat.geometry.Capsule;

/** Gameplay height tolerance, applied equally to native capsules and area/throw volumes. */
public final class MaleniaSourceCollision {
    public static final double VERTICAL_PADDING=6.0;
    private MaleniaSourceCollision() {}
    public static AABB verticalBounds(AABB box) {return box.inflate(0,VERTICAL_PADDING,0);}

    /** Small circular body contact, scaled once by the same skill range as the blade. */
    public static double bodyRadius(double skillRange) {return .75*skillRange;}
    public static AABB bodyBounds(Vec3 from,Vec3 to,double height,double skillRange) {
        double radius=bodyRadius(skillRange);
        return verticalBounds(new AABB(from,to).inflate(radius,0,radius).expandTowards(0,height,0));
    }
    public static boolean bodyTouches(Vec3 from,Vec3 to,double height,double skillRange,AABB target) {
        if(!bodyBounds(from,to,height,skillRange).intersects(target))return false;
        double targetRadius=Math.max(target.getXsize(),target.getZsize())*.5;
        var center=target.getCenter();
        return new Capsule(from.x,from.z,to.x,to.z,bodyRadius(skillRange)+targetRadius).contains(center.x,center.z);
    }
}
