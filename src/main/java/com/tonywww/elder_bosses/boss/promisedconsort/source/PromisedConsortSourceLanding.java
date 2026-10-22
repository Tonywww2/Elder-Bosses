package com.tonywww.elder_bosses.boss.promisedconsort.source;

import net.minecraft.world.phys.Vec3;

/** One correction curve for clone presentation, warning projection and authoritative contact. */
public final class PromisedConsortSourceLanding {
    public static final double GRAVITY_TRACKING_FRACTION=.6;
    public static final double STARFALL_TARGET_FRACTION=.75;
    /** 3015 advances monotonically along its flight route. Invert that same
     * distance curve, rather than locking at a percentage of elapsed time.
     * Uniform travel scaling and arena distance leave the fraction unchanged. */
    public static long gravityLockAt(PromisedConsortSourcePlayback playback,long begin,long contact) {
        Vec3 start=playback.displacement(begin,0),end=playback.displacement(contact,0);
        long low=begin,high=contact;
        while(high-low>1) {
            long middle=low+(high-low)/2;
            double elapsed=(double)(middle-begin)/Math.max(1,contact-begin);
            if(horizontalProgress(start,playback.displacement(middle,0),end,elapsed)>=GRAVITY_TRACKING_FRACTION) high=middle;
            else low=middle;
        }
        return high;
    }
    private static double horizontalProgress(Vec3 begin,Vec3 current,Vec3 contact,double fallback) {
        Vec3 route=contact.subtract(begin).multiply(1,0,1);
        return route.lengthSqr()<1e-9?fallback:Math.max(0,Math.min(1,current.subtract(begin).dot(route)/route.lengthSqr()));
    }
    public static final long STARFALL_ASCENT=2_333_333,STARFALL_WARNING_DELAY=750_000;
    public static long warningAt(PromisedConsortSourcePlayback playback) {
        return Math.addExact(playback.worldAtSource(STARFALL_ASCENT),STARFALL_WARNING_DELAY);
    }
    public static final long STARFALL_IMPACT=4_300_000,STARFALL_FOLLOW_DELAY=112_500;
    public static final long STARFALL_CONTACT=4_266_667,STARFALL_APPROACH=400_000;
    public static final double STARFALL_APPROACH_RADIUS=12;
    /** Keep every clone's summon/contact clock; accelerate the body after the final summon. */
    public static PromisedConsortSourceTimeWarp starfallClock(PromisedConsortSourceBank bank,
            PromisedConsortSourceTimeWarp body,double speed,long cloneWait) {
        long lastSummon=0;double lastContact=0;
        for(var chain:bank.cloneChains()) if(chain.parentTaeId()==3024) for(var cue:chain.actors()) {
            long contact=bank.requireClip(cue.taeId()).events().stream().filter(e->e.type()==1)
                    .mapToLong(PromisedConsortSourceTimeline.Event::startMicros).min().orElseThrow();
            var clone=bank.timeWarps().getOrDefault(cue.taeId(),PromisedConsortSourceTimeWarp.IDENTITY);
            lastSummon=Math.max(lastSummon,cue.spawnSourceMicros());
            lastContact=Math.max(lastContact,body.gameAt(cue.spawnSourceMicros())+clone.gameAt(contact)+cloneWait*speed);
        }
        if(lastSummon==0 || lastSummon>=STARFALL_IMPACT) throw new IllegalArgumentException("Missing starfall clone contacts");
        long landing=(long)Math.ceil(lastContact+STARFALL_FOLLOW_DELAY*speed);
        return body.withSpan(lastSummon,STARFALL_IMPACT,Math.max(1,landing-body.gameAt(lastSummon)));
    }
    public static final long GRAVITY_DESCENT_BEGIN=6_000_000,GRAVITY_DESCENT_END=7_500_000;
    /** The exported meteor recovery leaves the body Root aloft until W_Idle. */
    public static double gravityDescent(long sourceMicros) {
        return progress(sourceMicros,GRAVITY_DESCENT_BEGIN,GRAVITY_DESCENT_END);
    }
    public static double gravityDescentY(long sourceMicros,double authoredY,double beginY,double endY) {
        if(sourceMicros<GRAVITY_DESCENT_BEGIN) return authoredY;
        return beginY+(endY-beginY)*gravityDescent(sourceMicros);
    }
    public static double gravityBodyOffset(long sourceMicros,double beginSoleY,double currentSoleY) {
        if(sourceMicros<GRAVITY_DESCENT_BEGIN) return 0;
        return beginSoleY*(1-gravityDescent(sourceMicros))-currentSoleY;
    }
    public static double progress(long at,long begin,long end) {
        double t=Math.max(0,Math.min(1,(double)(at-begin)/Math.max(1,end-begin)));
        return t*t*(3-2*t);
    }
    public static Vec3 cloneCorrection(Vec3 origin,Vec3 authoredAtContact,Vec3 lockedContact) {
        return lockedContact.subtract(origin.add(authoredAtContact));
    }
    public static Vec3 anchoredPosition(Vec3 contact,Vec3 currentMotion,Vec3 contactMotion) {
        return contact.add(currentMotion.subtract(contactMotion));
    }
    /** The source Master includes an off-arena reset after contact, not recovery locomotion. */
    public static Vec3 starfallPosition(Vec3 contact,Vec3 currentMotion,Vec3 contactMotion,Vec3 approachMotion,double approachRadius,boolean landed) {
        if(landed) return contact;
        double distance=approachMotion.subtract(contactMotion).horizontalDistance();
        double scale=distance>approachRadius?Math.max(0,approachRadius)/distance:1;
        Vec3 offset=currentMotion.subtract(contactMotion);
        return contact.add(offset.x*scale,Math.max(0,offset.y),offset.z*scale);
    }
    /** Preserve the authored acceleration without the overshoot introduced by blending a large correction. */
    public static Vec3 dashPosition(Vec3 begin,Vec3 current,Vec3 authoredEnd,Vec3 correctedEnd) {
        Vec3 route=authoredEnd.subtract(begin).multiply(1,0,1);
        double progress=route.lengthSqr()<1e-9?1:Math.max(0,Math.min(1,current.subtract(begin).dot(route)/route.lengthSqr()));
        return begin.lerp(correctedEnd,progress);
    }
    /** Rebase from the actual actor position when aiming changes, then reach the
     * locked floor on the strike clock. Distance changes travel, never hit size. */
    public static Vec3 targetedPosition(Vec3 start,Vec3 landing,Vec3 beginMotion,Vec3 currentMotion,Vec3 contactMotion,
                                        double progress,boolean landed,boolean holdHorizontal) {
        if(landed) {
            Vec3 recovery=currentMotion.subtract(contactMotion);
            return landing.add(holdHorizontal?0:recovery.x,recovery.y,holdHorizontal?0:recovery.z);
        }
        double t=Math.max(0,Math.min(1,progress));
        double travel=horizontalProgress(beginMotion,currentMotion,contactMotion,t);
        Vec3 position=start.lerp(landing,travel);
        // A descending source path may cross the floor before its strike. Keep
        // its positive height above the start-to-contact baseline, and put the
        // remaining descent on that same clock instead of clipping it early.
        double authoredBaseline=beginMotion.y+(contactMotion.y-beginMotion.y)*t;
        double height=Math.max(.1*Math.sin(Math.PI*t),currentMotion.y-authoredBaseline);
        return new Vec3(position.x,start.y+(landing.y-start.y)*t+height,position.z);
    }
    /** The sideways counter strikes beside the actor, so align its attacking
     * hand with the lock point rather than placing the body on the player. */
    public static Vec3 contactOffset(PromisedConsortSourcePlayback playback,long contact) {
        if(playback.actor().taeId()!=3032) return Vec3.ZERO;
        var pose=PromisedConsortSourceAssets.pose(playback.poseId());long source=playback.poseMicros(contact);
        var master=pose.masterTranslationDelta(source);
        var origin=new PromisedConsortSourcePose.Point(-master.x(),-master.y(),master.z());
        var hand=PromisedConsortSourceAssets.attachments().worldPoints(310,pose.sample(source),origin,
                new PromisedConsortSourceMotion.Displacement(0,0,0),0).get(0);
        return new Vec3(hand.x(),0,hand.z());
    }
    public static Vec3 rotateContactOffset(Vec3 offset,double yawDegrees) {
        double yaw=Math.toRadians(yawDegrees),sin=Math.sin(yaw),cos=Math.cos(yaw);
        return new Vec3(offset.x*cos-offset.z*sin,0,offset.x*sin+offset.z*cos);
    }
    public static Vec3 boundedPosition(Vec3 point,Vec3 center,double radius) {
        Vec3 offset=point.subtract(center).multiply(1,0,1);
        if(offset.length()<=radius) return point;
        offset=offset.normalize().scale(Math.max(0,radius));
        return new Vec3(center.x+offset.x,point.y,center.z+offset.z);
    }
    public static Vec3 starfallCenter(Vec3 center,Vec3 target,double maximumOffset) {
        if(target==null) return center;
        Vec3 biased=center.add(target.subtract(center).multiply(STARFALL_TARGET_FRACTION,0,STARFALL_TARGET_FRACTION));
        return boundedPosition(biased,center,Math.max(0,maximumOffset));
    }
    public static double starfallOffsetLimit(double arenaRadius,double blastRadius,double bodyWidth) {
        return Math.min(arenaRadius*STARFALL_TARGET_FRACTION,Math.max(0,arenaRadius-blastRadius-bodyWidth*.5-1));
    }
    private PromisedConsortSourceLanding() {}
}
