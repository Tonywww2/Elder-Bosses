package com.tonywww.elder_bosses.arena;

import static com.tonywww.elder_bosses.arena.MountedScale.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The origin is the center of the walkable surface, not the lowest corner or the spawn. */
public record MountedArenaSite(BlockPos origin, Rotation rotation, boolean fissure) {
    public static final int RADIUS = MountedScale.FLOOR_RADIUS;
    public static final int CLEAR_RADIUS = blocks(31);
    public static final int FISSURE_CLEAR_HEIGHT = blocks(20);
    public static final int COURT_CLEAR_HEIGHT = blocks(8);
    public static final int EXTENT = blocks(42);
    static final int COURT_TOP = blocks(20);
    static final int FISSURE_END = blocks(62);
    static final BlockPos SHRINE = new BlockPos(0, 12, 38);
    public static final BlockPos ALTAR = scaled(SHRINE);
    public static final BlockPos ENTRANCE = new BlockPos(0, blocks(40), blocks(58));
    private static final BlockPos SPAWN = new BlockPos(blocks(-6), 0, blocks(-23));
    private static final BlockPos ENTRY = new BlockPos(0, 0, blocks(26));

    static BlockPos scaled(BlockPos design) {
        return new BlockPos(blocks(design.getX()), blocks(design.getY()), blocks(design.getZ()));
    }

    public MountedArenaSite(BlockPos origin, Rotation rotation) {
        this(origin, rotation, false);
    }

    public MountedArenaSite {
        origin = origin.immutable();
    }

    public BoundingBox bounds() {
        if (fissure) {
            return BoundingBox.fromCorners(world(new BlockPos(-EXTENT, FissureVolume.BOTTOM, -EXTENT)),
                    world(new BlockPos(EXTENT, FissureVolume.TOP, FISSURE_END)));
        }
        return BoundingBox.fromCorners(origin.offset(-EXTENT, blocks(-4), -EXTENT), origin.offset(EXTENT, COURT_TOP, EXTENT));
    }

    public AABB volume() {
        var b = bounds();
        return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
    }

    public BlockPos world(BlockPos local) {
        return origin.offset(local.rotate(rotation));
    }

    public BlockPos spawn() { return world(SPAWN); }
    public BlockPos entry() { return world(ENTRY); }
    public BlockPos entrance() { return fissure ? world(ENTRANCE) : entry(); }
    public BlockPos altar() { return world(ALTAR); }
    public Vec3 center() { return Vec3.atBottomCenterOf(origin); }
    public Vec3 home() { return Vec3.atBottomCenterOf(spawn()); }

    public Vec3 facing() {
        return Vec3.atBottomCenterOf(entry()).subtract(home()).normalize();
    }
}
