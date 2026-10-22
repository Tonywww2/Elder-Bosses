package com.tonywww.elder_bosses.boss.malenia.source;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Local collision surfaces, never the heightmap's cavern roof or a flying target's altitude. */
public final class MaleniaGrounding {
    private MaleniaGrounding() {}

    public static Optional<Vec3> surface(LivingEntity boss, Vec3 point, double referenceY) {
        return surface(boss, point, Mth.floor(referenceY)-24, Mth.floor(referenceY+boss.maxUpStep()+1));
    }

    /** Dive locks look below the target's feet, including an airborne target. */
    public static Optional<Vec3> surfaceBelow(LivingEntity boss, Vec3 point) {
        return surface(boss,point,boss.level().getMinBuildHeight(),Mth.floor(point.y));
    }

    public static double landingFloor(double takeoff, double landing, long time, long start, long end) {
        double progress=Mth.clamp((time-start)/(double)Math.max(1,end-start),0,1);
        progress=progress*progress*(3-2*progress);
        return takeoff+(landing-takeoff)*progress;
    }

    public static Optional<Vec3> surface(LivingEntity boss, Vec3 point, int bottom, int top) {
        var level=boss.level();
        var pos=new BlockPos.MutableBlockPos();
        top=Math.min(top,level.getMaxBuildHeight()-1);bottom=Math.max(bottom,level.getMinBuildHeight());
        for(int y=top;y>=bottom;y--) {
            pos.set(Mth.floor(point.x),y,Mth.floor(point.z));
            if(!level.hasChunkAt(pos)) return Optional.empty();
            var shape=level.getBlockState(pos).getCollisionShape(level,pos);
            if(shape.isEmpty())continue;
            double height=y+shape.max(Direction.Axis.Y);
            var standing=boss.getBoundingBox().move(point.x-boss.getX(),height-boss.getY()+.001,point.z-boss.getZ());
            if(!level.getBlockCollisions(boss,standing).iterator().hasNext())
                return Optional.of(new Vec3(point.x,height,point.z));
        }
        return Optional.empty();
    }

    public static double followFloor(double current, double target, boolean airborne) {
        double step=airborne?.75*MaleniaSpatial.SCALE:2.0;
        return current+Mth.clamp(target-current,-step,step);
    }
}
