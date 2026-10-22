package com.tonywww.elder_bosses.boss.promisedconsort.source;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Rigid player lift and a continuous front footprint, independent of skinning. */
public final class PromisedConsortSourceGrabMotion {
    public static final long PATH_BEGIN=833_333,PATH_END=2_400_000,RELEASE=9_666_667;
    public static final double LIFT_HEIGHT=2.1;
    private PromisedConsortSourceGrabMotion() {}

    public static Vec3 position(Vec3 capture,Vec3 floor,long sourceMicros) {
        double align=PromisedConsortSourceLanding.progress(sourceMicros,0,350_000);
        double lift=PromisedConsortSourceLanding.progress(sourceMicros,0,800_000);
        double lower=PromisedConsortSourceLanding.progress(sourceMicros,8_866_667,RELEASE);
        return capture.lerp(floor,align).add(0,LIFT_HEIGHT*lift*(1-lower),0);
    }
    public static Vec3 carriedPosition(Vec3 capture,Vec3 floor,long sourceMicros,Vec3 hostStart,Vec3 hostNow) {
        return position(capture,floor,sourceMicros).add(hostNow.subtract(hostStart));
    }

    public static AABB bounds(Vec3 from,Vec3 to,double length,double width,double below,double above) {
        double radius=length+width*.5;
        return new AABB(Math.min(from.x,to.x)-radius,Math.min(from.y,to.y)-below,Math.min(from.z,to.z)-radius,
                Math.max(from.x,to.x)+radius,Math.max(from.y,to.y)+above,Math.max(from.z,to.z)+radius);
    }

    /** SAT for an oriented front rectangle extruded along this movement segment. */
    public static boolean contacts(Vec3 from,Vec3 to,double yaw,double length,double width,double below,double above,AABB target) {
        if(target.maxY<Math.min(from.y,to.y)-below || target.minY>Math.max(from.y,to.y)+above) return false;
        double angle=Math.toRadians(yaw),fx=-Math.sin(angle),fz=Math.cos(angle),rx=fz,rz=-fx;
        double dx=to.x-from.x,dz=to.z-from.z;
        return overlaps(from,to,fx,fz,rx,rz,length,width,target,1,0)
                && overlaps(from,to,fx,fz,rx,rz,length,width,target,0,1)
                && overlaps(from,to,fx,fz,rx,rz,length,width,target,fx,fz)
                && overlaps(from,to,fx,fz,rx,rz,length,width,target,rx,rz)
                && (dx*dx+dz*dz<1e-12 || overlaps(from,to,fx,fz,rx,rz,length,width,target,-dz,dx));
    }

    private static boolean overlaps(Vec3 from,Vec3 to,double fx,double fz,double rx,double rz,
                                    double length,double width,AABB target,double ax,double az) {
        double centerA=(from.x+fx*length*.5)*ax+(from.z+fz*length*.5)*az;
        double centerB=(to.x+fx*length*.5)*ax+(to.z+fz*length*.5)*az;
        double extent=Math.abs(fx*ax+fz*az)*length*.5+Math.abs(rx*ax+rz*az)*width*.5;
        double targetCenter=(target.minX+target.maxX)*.5*ax+(target.minZ+target.maxZ)*.5*az;
        double targetExtent=(target.maxX-target.minX)*.5*Math.abs(ax)+(target.maxZ-target.minZ)*.5*Math.abs(az);
        return Math.min(centerA,centerB)-extent<=targetCenter+targetExtent
                && Math.max(centerA,centerB)+extent>=targetCenter-targetExtent;
    }
}
