package com.tonywww.elder_bosses.arena;

import static com.tonywww.elder_bosses.arena.MountedScale.blocks;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Indexed once for concurrent chunk generation. Null cells preserve the original terrain. */
public final class FissureVolume {
    public static final int EDGE = MountedArenaSite.EXTENT;
    public static final int END = blocks(66);
    public static final int BOTTOM = blocks(-5), TOP = blocks(48);
    private static final int HALL_END = blocks(31);
    private static final int STAIR_END = blocks(55);
    public static final int APPROACH_START = blocks(61) + 1;
    private static final int RIM = blocks(3);
    private static final int ENTRANCE_Y = MountedArenaSite.ENTRANCE.getY();
    private static final int WIDTH = EDGE * 2 + 1;
    private static final int HEIGHT = TOP - BOTTOM + 1;
    private final BlockState[][] columns = new BlockState[WIDTH * (END + EDGE + 1)][];

    public FissureVolume(BlockState altar, BlockState seal, BlockState bloom) {
        this(altar, seal, bloom, true);
    }

    public FissureVolume(BlockState altar, BlockState seal, BlockState bloom, boolean natural) {
        FissureArenaLayout.place(altar, seal, bloom, this::set);
        for (int z = -EDGE; z <= MountedArenaSite.FISSURE_END; z++) {
            for (int x = -EDGE; x <= EDGE; x++) {
                BlockState[] column = columns[index(x, z)];
                if (column == null) continue;
                int first = 0, last = HEIGHT - 1;
                while (column[first] == null) first++;
                while (column[last] == null) last--;
                // Hollow each authored column only between its floor and shell. The lower landing,
                // stair flights, shrine and cliff pool each have their own floor height.
                for (int i = first + 1; i < last; i++) {
                    if (column[i] == null) column[i] = Blocks.CAVE_AIR.defaultBlockState();
                }
                if (z <= HALL_END || Math.abs(x) > blocks(16)) {
                    // Back the glazed fissures with diffuse light in buried vaults.
                    if (natural && last + 1 < HEIGHT) column[last + 1] =
                            column[last].is(Blocks.LIGHT_GRAY_STAINED_GLASS) && Math.floorMod(x + 2*z, 5) == 0
                                    ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState();
                } else if (z > blocks(46)) {
                    // Clear the exposed stair slot and the two broken lids above ground.
                    int opening = z > blocks(47) && z <= STAIR_END && Math.abs(x) <= RIM
                            ? z - MountedArenaLayout.first(16) + 1 : ENTRANCE_Y;
                    for (int y = opening; y <= TOP; y++) {
                        if (column[y - BOTTOM] == null) column[y - BOTTOM] = Blocks.AIR.defaultBlockState();
                    }
                }
            }
        }
        if (natural) {
            approach();
            sealVoids();
        }
    }

    private void approach() {
        // The command-built court keeps a safety parapet instead of a terrain approach.
        for (int z = APPROACH_START; z <= END; z++) {
            for (int x = -RIM; x <= RIM; x++) {
                boolean rim = Math.abs(x) == RIM;
                for (int y = blocks(37); y < ENTRANCE_Y - 1; y++) set(x, y, z, Blocks.TUFF.defaultBlockState());
                set(x, ENTRANCE_Y - 1, z, (rim ? Blocks.CALCITE : z == APPROACH_START || z == END ?
                        Blocks.POLISHED_DIORITE : Blocks.CYAN_TERRACOTTA).defaultBlockState());
                for (int y = ENTRANCE_Y; y <= TOP; y++) {
                    BlockState block = Blocks.AIR.defaultBlockState();
                    if (rim && y <= ENTRANCE_Y + 1) block = (z == APPROACH_START && y == ENTRANCE_Y + 1 ?
                            Blocks.PEARLESCENT_FROGLIGHT : Blocks.BONE_BLOCK).defaultBlockState();
                    set(x, y, z, block);
                }
            }
        }
    }

    /** Close gaps between neighbouring shafts of different heights, including the chamber/stair seam. */
    private void sealVoids() {
        for (int z = -EDGE; z <= MountedArenaSite.FISSURE_END; z++) {
            for (int x = -EDGE; x <= EDGE; x++) {
                BlockState[] c = columns[index(x, z)];
                if (c == null) continue;
                for (int y = 0; y < ENTRANCE_Y; y++) {
                    if (c[y - BOTTOM] == null || !c[y - BOTTOM].isAir()) continue;
                    border(x - 1, y, z);
                    border(x + 1, y, z);
                    border(x, y, z - 1);
                    border(x, y, z + 1);
                }
            }
        }
    }

    private void border(int x, int y, int z) {
        if (Math.abs(x) > EDGE || z < -EDGE) return;
        if (get(x, y, z) == null) set(x, y, z, Blocks.SMOOTH_BASALT.defaultBlockState());
    }

    private static int index(int x, int z) {
        return (z + EDGE) * WIDTH + x + EDGE;
    }

    private void set(int x, int y, int z, BlockState state) {
        int index = index(x, z);
        if (columns[index] == null) columns[index] = new BlockState[HEIGHT];
        columns[index][y - BOTTOM] = state;
    }

    public BlockState get(int x, int y, int z) {
        BlockState[] column = columns[index(x, z)];
        return column == null ? null : column[y - BOTTOM];
    }
}
