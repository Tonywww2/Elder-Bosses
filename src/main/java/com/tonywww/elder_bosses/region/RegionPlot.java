package com.tonywww.elder_bosses.region;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * A permanent horizontal plot per gateway. The origin is a chunk boundary, also at negative X/Z.
 * The square spiral keeps the earliest allocations nearest spawn for servers with small borders.
 * A plot number is never computed from a truncated position hash or recycled on portal removal.
 */
public record RegionPlot(int x, int z) {
    public static final int STRIDE = 8192;
    public static final int MAX_RING = 3661;
    public static final int CAPACITY = (2*MAX_RING+1)*(2*MAX_RING+1);

    public static RegionPlot at(int blockX, int blockZ) {
        return new RegionPlot(Math.floorDiv(blockX+STRIDE/2, STRIDE)*STRIDE,
                Math.floorDiv(blockZ+STRIDE/2, STRIDE)*STRIDE);
    }

    public static RegionPlot at(BlockPos pos) {
        return at(pos.getX(), pos.getZ());
    }

    public static RegionPlot numbered(int index) {
        if (index < 0 || index >= CAPACITY) throw new IllegalArgumentException("Invalid region plot " + index);
        if (index == 0) return new RegionPlot(0,0);
        int ring = ((int)Math.sqrt(index)+1)/2;
        int side = 2*ring;
        int i = index - (side-1)*(side-1);
        int offset = i % side;
        return switch (i / side) {
            case 0 -> new RegionPlot(ring * STRIDE, (offset-ring+1) * STRIDE);
            case 1 -> new RegionPlot((ring-offset-1) * STRIDE, ring * STRIDE);
            case 2 -> new RegionPlot(-ring * STRIDE, (ring-offset-1) * STRIDE);
            default -> new RegionPlot((offset-ring+1) * STRIDE, -ring * STRIDE);
        };
    }

    public BlockPos local(BlockPos world) { return world.offset(-x,0,-z); }
    public BlockPos world(BlockPos local) { return local.offset(x,0,z); }
    public AABB world(AABB local) { return local.move(x,0,z); }
}
