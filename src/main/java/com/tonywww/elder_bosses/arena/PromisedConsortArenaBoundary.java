package com.tonywww.elder_bosses.arena;

import com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortCombatState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** Server-owned encounter edge and proximity rules for its client ground outline. */
public record PromisedConsortArenaBoundary(Vec3 center,double radius) {
    public static final double FADE_IN_TICKS=10,FADE_OUT_TICKS=12;
    public static final double REVEAL_DISTANCE=8,FULL_DISTANCE=2;
    public static final double ARC_FULL_DISTANCE=10,ARC_HIDE_DISTANCE=16;
    private static final double POINT_SPACING=.5;
    private static final int MIN_SEGMENTS=64,MAX_SEGMENTS=8192;
    public PromisedConsortArenaBoundary {
        if(center==null || !Double.isFinite(center.x) || !Double.isFinite(center.y) || !Double.isFinite(center.z)
                || !Double.isFinite(radius) || radius<1 || radius>2048)
            throw new IllegalArgumentException("Invalid arena boundary");
    }
    public CompoundTag save() {
        var tag=new CompoundTag();tag.putDouble("X",center.x);tag.putDouble("Y",center.y);tag.putDouble("Z",center.z);tag.putDouble("Radius",radius);
        return tag;
    }
    public static PromisedConsortArenaBoundary read(CompoundTag tag) {
        return tag.isEmpty()?null:new PromisedConsortArenaBoundary(
                new Vec3(tag.getDouble("X"),tag.getDouble("Y"),tag.getDouble("Z")),tag.getDouble("Radius"));
    }
    public static boolean active(PromisedConsortCombatState state) {return state!=PromisedConsortCombatState.DORMANT && state!=PromisedConsortCombatState.DEFEATED;}
    public static float opacity(float start,double elapsed,boolean active) {
        double t=smoothstep(0,active?FADE_IN_TICKS:FADE_OUT_TICKS,elapsed);
        return (float)(active?start+(1-start)*t:start*(1-t));
    }
    /** The player approaches the same logical edge from either side; camera mode has no effect. */
    public float proximityOpacity(Vec3 player) {
        double distance=Math.abs(player.subtract(center).horizontalDistance()-radius);
        return (float)(1-smoothstep(FULL_DISTANCE,REVEAL_DISTANCE,distance));
    }
    /** Fade the distant ends of the nearby arc, including surfaces far above/below the player. */
    public static float pointOpacity(Vec3 player,Vec3 point) {
        return (float)(1-smoothstep(ARC_FULL_DISTANCE,ARC_HIDE_DISTANCE,player.distanceTo(point)));
    }
    private static double smoothstep(double from,double to,double value) {
        double t=Math.max(0,Math.min(1,(value-from)/(to-from)));return t*t*(3-2*t);
    }
    /** Unprojected world points on the exact logical circle, with an identical closing endpoint. */
    public Vec3[] outline() {
        int segments=Math.max(MIN_SEGMENTS,Math.min(MAX_SEGMENTS,(int)Math.ceil(2*Math.PI*radius/POINT_SPACING)));
        Vec3[] points=new Vec3[segments+1];
        for(int i=0;i<segments;i++) {
            double angle=i*2*Math.PI/segments;
            points[i]=center.add(Math.cos(angle)*radius,0,Math.sin(angle)*radius);
        }
        points[segments]=points[0];return points;
    }
}
