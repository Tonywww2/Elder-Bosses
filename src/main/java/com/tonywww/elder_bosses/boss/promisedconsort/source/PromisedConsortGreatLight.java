package com.tonywww.elder_bosses.boss.promisedconsort.source;

import com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One source clock for the expanding warning, damaging column and subsequent small columns. */
public final class PromisedConsortGreatLight {
    public static final int TAE=3026,CARRIER=205220310,MAIN_ATTACK=5220310,SMALL_ATTACK=5220910;
    private static final double RAIN_TRACKING_BLOCKS_PER_SECOND=1.0;
    public enum Stage { RISE, GROW, FULL, SMALL, FINISHED }
    public record Phase(Stage stage,double radius,double warningRadius,double height,double alpha,int attack) {
        public boolean damaging() {return attack>=0 && radius>0 && alpha>0;}
        public boolean visible() {return stage!=Stage.FINISHED;}
        public AABB bounds(Vec3 floor) {
            return new AABB(floor.x-radius,floor.y-1,floor.z-radius,floor.x+radius,floor.y+height,floor.z+radius);
        }
        /** Both collision modes use the same cylindrical footprint shown by this skill. */
        public boolean contains(Vec3 floor,Vec3 feet) {
            return damaging() && feet.y>=floor.y-1 && feet.y<=floor.y+height
                    && feet.subtract(floor).horizontalDistanceSqr()<=radius*radius;
        }
    }
    public record Timing(long rise,long grow,long full,long smallHold,long smallFade) {
        public long mainEnd() {return rise+grow+full;}
        public long end() {return mainEnd()+smallHold+smallFade;}
    }
    private PromisedConsortGreatLight() {}
    private static long duration(PromisedConsortSourceConfigSnapshot config,int id) {
        return Math.round(Math.max(0,config.number("projectiles.a"+id+".life"))*1_000_000);
    }
    public static Timing timing(PromisedConsortSourceConfigSnapshot config) {
        return new Timing(duration(config,205220310),duration(config,205220311),duration(config,205220312),
                duration(config,205220316),duration(config,205220317));
    }
    public static double maximumRadius(PromisedConsortSourceConfigSnapshot config) {
        return config.number("projectiles.a205220312.simple_radius")*config.range(TAE);
    }
    public static Phase sample(PromisedConsortSourceConfigSnapshot config,long elapsed) {
        Timing t=timing(config);double maximum=maximumRadius(config),thin=maximum*3/190;
        double height=PromisedConsortHolyColumns.settings(config,"great_light").height();
        if(elapsed<0 || elapsed>=t.end()) return new Phase(Stage.FINISHED,0,0,0,0,-1);
        if(elapsed<t.rise()) return new Phase(Stage.RISE,0,lerp(thin,maximum*.15,progress(elapsed,t.rise())),height,0,-1);
        if(elapsed<t.rise()+t.grow()) {
            double progress=progress(elapsed-t.rise(),t.grow());
            return new Phase(Stage.GROW,lerp(thin,maximum,progress),lerp(maximum*.15,maximum,progress),height,.5,MAIN_ATTACK);
        }
        if(elapsed<t.mainEnd()) return new Phase(Stage.FULL,maximum,maximum,height,.5,MAIN_ATTACK);
        // The remaining time belongs to the independently falling small columns.
        return new Phase(Stage.SMALL,0,0,height,0,-1);
    }
    private static double progress(long elapsed,long duration) {
        double t=duration<=0?1:Math.max(0,Math.min(1,elapsed/(double)duration));return t*t*(3-2*t);
    }
    private static double lerp(double from,double to,double progress) {return from+(to-from)*progress;}
    public static double smallRadius(PromisedConsortSourceConfigSnapshot config) {
        return Math.min(maximumRadius(config),config.number("projectiles.a205220317.simple_radius")*config.range(TAE));
    }
    public static long rainWarning(PromisedConsortSourceConfigSnapshot config) {
        return duration(config,205220314);
    }
    public static long rainDuration(PromisedConsortSourceConfigSnapshot config) {
        Timing timing=timing(config);return rainWarning(config)+timing.smallHold()+timing.smallFade();
    }
    public static Phase rainSample(PromisedConsortSourceConfigSnapshot config,long elapsed) {
        Timing timing=timing(config);long warning=rainWarning(config);
        double radius=smallRadius(config),height=PromisedConsortHolyColumns.settings(config,"impact").height();
        if(elapsed<0 || elapsed>=rainDuration(config)) return new Phase(Stage.FINISHED,0,0,height,0,-1);
        if(elapsed<warning) return new Phase(Stage.RISE,radius,radius,height,.35,-1);
        double alpha=elapsed<warning+timing.smallHold()?.5:.5*(1-progress(elapsed-warning-timing.smallHold(),timing.smallFade()));
        return new Phase(Stage.SMALL,radius,radius,height,alpha,SMALL_ATTACK);
    }
    public static double rainAltitude(PromisedConsortSourceConfigSnapshot config,long elapsed) {
        return PromisedConsortHolyColumns.settings(config,"impact").height()*(1-progress(elapsed,rainWarning(config)));
    }
    public static boolean withinMaximum(PromisedConsortSourceConfigSnapshot config,Vec3 floor,Vec3 target) {
        double radius=maximumRadius(config);return target.subtract(floor).horizontalDistanceSqr()<=radius*radius;
    }
    public static Vec3 rainLanding(Vec3 floor,Vec3 candidate,double maximum,double smallRadius) {
        return PromisedConsortSourceLanding.boundedPosition(candidate,floor,Math.max(0,maximum-smallRadius));
    }
    /** Sample around the player once, leaving a gap outside the column's damage radius. */
    public static Vec3 nearbyRainLanding(Vec3 floor,Vec3 player,double maximum,double smallRadius,double angleRoll,double radiusRoll) {
        double minimum=smallRadius+.75,outer=minimum*2;
        double radius=Math.sqrt(minimum*minimum+radiusRoll*(outer*outer-minimum*minimum));
        double available=Math.max(0,maximum-smallRadius);
        for(int attempt=0;attempt<16;attempt++) {
            double angle=(angleRoll+attempt/16.0)*Math.PI*2;
            Vec3 candidate=new Vec3(player.x+Math.cos(angle)*radius,floor.y,player.z+Math.sin(angle)*radius);
            if(candidate.subtract(floor).horizontalDistanceSqr()<=available*available) return candidate;
        }
        // Very small custom footprints may have no room for the complete annulus.
        Vec3 inward=floor.subtract(player).multiply(1,0,1).normalize();
        return rainLanding(floor,player.add(inward.scale(radius)),maximum,smallRadius);
    }
    /** Slow horizontal correction on the source clock; impact and later ticks cannot keep chasing. */
    public static Vec3 trackRain(PromisedConsortSourceConfigSnapshot config,Vec3 floor,Vec3 current,Vec3 target,
                                long previousElapsed,long elapsed) {
        long warning=rainWarning(config);
        long from=Math.max(0,Math.min(warning,previousElapsed)),to=Math.max(0,Math.min(warning,elapsed));
        if(to<=from) return current;
        Vec3 desired=rainLanding(floor,target,maximumRadius(config),smallRadius(config));
        Vec3 delta=desired.subtract(current).multiply(1,0,1);
        double distance=delta.length();
        if(distance<1e-8) return current;
        double step=RAIN_TRACKING_BLOCKS_PER_SECOND*(to-from)/1_000_000.0;
        return current.add(delta.scale(Math.min(1,step/distance)));
    }
    /** Uniform area sampling avoids concentrating random columns at the center. */
    public static Vec3 randomLanding(Vec3 floor,double maximum,double smallRadius,double angleRoll,double radiusRoll) {
        double angle=angleRoll*Math.PI*2,radius=Math.sqrt(radiusRoll)*Math.max(0,maximum-smallRadius);
        return floor.add(Math.cos(angle)*radius,0,Math.sin(angle)*radius);
    }
}
