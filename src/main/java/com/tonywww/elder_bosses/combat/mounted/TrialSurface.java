package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.arena.MountedScale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Local collision surfaces, bounded by the fight volume and never by the world heightmap. */
public final class TrialSurface {
    static final double STEP = 1.0;
    static final double DROP = 1.25;
    private static final double EPSILON = 0.001;
    private static final double RELIEF = MountedScale.ARENA_HEIGHT;

    private TrialSurface() {}

    public static double height(Level level, double x, double z, double arenaY) {
        return height(level, x, z, arenaY, arenaY, 2.0);
    }

    /** Search from the local feet. In air, look down; inside a rise, follow only contiguous treads up. */
    public static double height(Level level, double x, double z, double arenaY, double referenceY) {
        return height(level, x, z, arenaY, referenceY, RELIEF);
    }

    private static double height(Level level, double x, double z, double arenaY, double referenceY, double relief) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        int low = Math.max(level.getMinBuildHeight(), Mth.floor(arenaY - relief) - 1);
        int high = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(arenaY + relief));
        if (high < low) return Double.NaN;
        int start = Mth.clamp(Mth.floor(referenceY + EPSILON), low, high);
        var pos = new BlockPos.MutableBlockPos(bx, start, bz);
        if (!level.hasChunkAt(pos)) return Double.NaN;
        double y = tread(level, pos, x - bx, z - bz);
        if (Double.isFinite(y)) {
            while (pos.getY() < high && y >= pos.getY() + 1 - EPSILON) {
                pos.setY(pos.getY() + 1);
                double next = tread(level, pos, x - bx, z - bz);
                if (!Double.isFinite(next)) break;
                y = Math.max(y, next);
            }
        } else {
            for (int i = start - 1; i >= low; i--) {
                pos.setY(i);
                y = tread(level, pos, x - bx, z - bz);
                if (Double.isFinite(y)) break;
            }
        }
        return Math.abs(y - arenaY) <= relief + EPSILON ? y : Double.NaN;
    }

    private static double tread(Level level, BlockPos pos, double x, double z) {
        var state = level.getBlockState(pos);
        if (state.isAir()) return Double.NaN;
        var shape = state.getCollisionShape(level, pos);
        // AxisCycle for Y takes (Z, X), including partial stair treads.
        return shape.isEmpty() ? Double.NaN : pos.getY() + shape.max(Direction.Axis.Y, z, x);
    }

    /** Follow the previous support plane across the whole footprint. A narrow rut can pass between hooves. */
    static double step(Level level, double x, double z, double arenaY, double width, double previousY) {
        return footprint(level, x, z, arenaY, width, previousY - DROP, previousY + STEP);
    }

    private static double footprint(Level level, double x, double z, double arenaY,
                                    double width, double minY, double maxY) {
        double half = Math.max(EPSILON, width * 0.5 - EPSILON);
        double bottom = Math.max(minY, arenaY - RELIEF) - EPSILON;
        double top = Math.min(maxY, arenaY + RELIEF) + EPSILON;
        if (top <= bottom) return Double.NaN;
        AABB feet = new AABB(x - half, bottom, z - half, x + half, top, z + half);
        if (!level.hasChunksAt(BlockPos.containing(feet.minX, feet.minY, feet.minZ),
                BlockPos.containing(feet.maxX, feet.maxY, feet.maxZ))) return Double.NaN;
        return supportTop(feet, level.getBlockCollisions(null, feet));
    }

    static double supportTop(AABB feet, Iterable<VoxelShape> obstacles) {
        double highest = Double.NEGATIVE_INFINITY;
        for (VoxelShape obstacle : obstacles) {
            if (obstacle.max(Direction.Axis.Y) <= highest) continue;
            for (AABB part : obstacle.toAabbs()) {
                if (part.maxY <= highest || part.maxY > feet.maxY || !feet.intersects(part)) continue;
                highest = part.maxY;
            }
        }
        return Double.isFinite(highest) ? highest : Double.NaN;
    }

    /** Resolve an independent landing, a target's feet, or the first position after loading. */
    public static double support(Level level, double x, double z, double arenaY, double width, double referenceY) {
        double base = height(level, x, z, arenaY, referenceY);
        if (!Double.isFinite(base) || base < referenceY - DROP && width > 1) {
            double nearby = step(level, x, z, arenaY, width, referenceY);
            if (Double.isFinite(nearby) || !Double.isFinite(base)) return nearby;
        }
        // A broad body may already overlap another tread a block or two ahead of its centre.
        double reach = width > 1 ? Math.ceil(width * .5) : .625;
        return footprint(level, x, z, arenaY, width, base, base + reach);
    }

    static Vec3 visualStand(Level level, Vec3 at, double arenaY, double width, double feetY) {
        double y = step(level, at.x, at.z, arenaY, width, feetY);
        if (!Double.isFinite(y)) return stand(level, at, arenaY, width);
        return new Vec3(at.x, y, at.z);
    }

    static Vec3 stand(Level level, Vec3 point, double arenaY, double width) {
        double y = support(level, point.x, point.z, arenaY, width, point.y);
        return Double.isFinite(y) ? new Vec3(point.x, y, point.z) : null;
    }
}
