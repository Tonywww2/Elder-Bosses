package com.tonywww.elder_bosses.arena;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** The recessed garden beyond the north seal. Its open aisle is five blocks wide. */
final class FissureGarden {
    private static final Block ROOT = Blocks.MUDDY_MANGROVE_ROOTS;
    private static final Block VEIN = Blocks.MANGROVE_ROOTS;
    private final Map<BlockPos, BlockState> blocks;

    private FissureGarden(Map<BlockPos, BlockState> blocks) {
        this.blocks = blocks;
    }

    static void build(Map<BlockPos, BlockState> blocks, BlockState bloom) {
        var garden = new FissureGarden(blocks);
        garden.beds();
        garden.relic(-10, -39, 11, 1);
        garden.relic(11, -38, 8, -1);
        garden.canopy();
        garden.corolla(bloom);
        garden.bud(-12, -36, 5, bloom);
        garden.bud(-6, -36, 2, bloom);
        garden.bud(7, -37, 3, bloom);
        garden.bud(12, -35, 4, bloom);
        garden.flowers();
    }

    private void put(int x, int y, int z, Block block) {
        blocks.put(new BlockPos(x, y, z), block.defaultBlockState());
    }

    private static int bank(int x, int z) {
        double bend = 1.55 * Math.sin(.76 * z + .25 * x) + .85 * Math.cos(.6 * x);
        return Math.max(-1, Math.min(2, (int) Math.floor((Math.abs(x) - 6 + bend) / 3)));
    }

    private void beds() {
        for (int z = -41; z <= -35; z++) {
            for (int x = -13; x <= 13; x++) {
                int d = Math.abs(x);
                if (d <= 2) {
                    // A broken calcite vein draws the eye to the foot of the suspended flower.
                    int vein = (int) Math.round(Math.sin((z + 35) * 1.3));
                    Block path = x == vein ? Blocks.CALCITE : d < 2 ? Blocks.POLISHED_ANDESITE :
                            (x + z) % 3 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.TUFF;
                    put(x, -1, z, path);
                    continue;
                }
                int top = bank(x, z);
                for (int y = -1; y < top; y++) put(x, y, z, y == top - 1 ? ROOT : Blocks.TUFF);
                put(x, top, z, Blocks.MOSS_BLOCK);
            }
        }
    }

    /** Split stone lids held upright in the roots, with light recessed behind the break. */
    private void relic(int x, int z, int height, int lean) {
        for (int y = 0; y <= height; y++) {
            int center = x + lean * (y / 5);
            for (int i = -2; i <= 2; i++) {
                int bx = center + i * lean;
                int top = height - (i < 0 ? -i : 2 * i);
                if (y > top) continue;
                put(bx, y, z - 1, Blocks.TUFF);
                boolean rib = y == height - 4 || Math.abs(i) == 2;
                Block stone = y == top ? Blocks.MOSS_BLOCK : rib ? Blocks.CALCITE :
                        y == top - 1 ? Blocks.ANDESITE : Blocks.POLISHED_BASALT;
                put(bx, y, z, stone);
                if (i == 0 && y == height - 5) {
                    put(bx, y, z, Blocks.PEARLESCENT_FROGLIGHT);
                    put(bx, y, z + 1, Blocks.PURPLE_STAINED_GLASS);
                } else if (rib && y < top) {
                    put(bx, y, z + 1, y % 4 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.POLISHED_ANDESITE);
                }
            }
        }
    }

    private void canopy() {
        // Two climbing roots join above the bell. Continue each bend back into the cliff.
        for (int side : new int[]{-1, 1}) {
            for (int y = 0; y <= 16; y++) {
                int x = side * (7 - Math.max(0, y - 4) / 2) + (side > 0 ? 1 : 0);
                put(x, y, -41, ROOT);
                put(x - side, y, -41, ROOT);
                put(x, y, -40, y % 4 == 1 ? ROOT : VEIN);
                if (y < 5) put(x + side, y, -40, ROOT);
                if (y > 11) put(x - side, y, -40, VEIN);
            }
        }
        for (int y = 12; y <= 16; y++) {
            int x = (y - 12) / 2;
            put(x, y, -40, ROOT);
            put(x - 1, y, -40, ROOT);
            put(x, y, -39, VEIN);
        }
    }

    private void corolla(BlockState bloom) {
        // The rear petals flare out to the stones. The nearer pair curls towards the threshold.
        // Each row gives the signed centre, front Z and half width, starting at the calyx.
        lobe(12, new int[][]{
                {-1,-40,1}, {-3,-40,1}, {-4,-40,2}, {-6,-40,2}, {-7,-40,1},
                {-7,-39,1}, {-8,-39,1}, {-8,-38,0}});
        lobe(12, new int[][]{
                {1,-40,1}, {3,-40,1}, {5,-40,2}, {6,-40,2}, {7,-40,2},
                {8,-40,1}, {8,-39,0}});
        lobe(11, new int[][]{
                {-1,-39,1}, {-2,-38,1}, {-3,-38,2}, {-4,-37,1}, {-4,-37,1},
                {-4,-37,1}, {-4,-37,0}, {-4,-36,1}, {-3,-36,0}});
        lobe(11, new int[][]{
                {1,-39,1}, {2,-39,1}, {3,-38,2}, {4,-38,1}, {5,-38,1},
                {5,-37,1}, {4,-37,1}, {4,-36,0}});
        lobe(12, new int[][]{
                {0,-39,0}, {0,-38,1}, {0,-37,1}, {0,-37,2}, {0,-36,1}, {0,-36,0}});
        // Hanging stamens are visible through the open arch at player eye height.
        for (int x : new int[]{-2, 0, 2}) {
            int y = x < 0 ? 4 : x == 0 ? 5 : 6;
            for (int h = y + 1; h <= 10; h++) {
                put(x, h, -39, h > 7 ? Blocks.PURPLE_TERRACOTTA : Blocks.AMETHYST_BLOCK);
                put(x, h, -38, h > 7 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PINK_STAINED_GLASS);
            }
            put(x, y, -39, x == 0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.AMETHYST_BLOCK);
            blocks.put(new BlockPos(x, y, -38), bloom);
        }
    }

    private void lobe(int top, int[][] sections) {
        int previous = sections[0][1];
        for (int row = 0; row < sections.length; row++) {
            int[] section = sections[row];
            int x = section[0], y = top - row, z = section[1], width = section[2];
            for (int i = -width; i <= width; i++) {
                boolean rim = Math.abs(i) == width;
                put(x + i, y, previous, Blocks.PURPLE_TERRACOTTA);
                put(x + i, y, z, rim ? Blocks.PURPLE_CONCRETE : Blocks.MAGENTA_TERRACOTTA);
            }
            if (row == sections.length - 1 || width == 2) put(x, y, z, Blocks.AMETHYST_BLOCK);
            put(x, y, z + 1, row < 2 ? Blocks.PURPLE_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS);
            previous = z;
        }
    }

    private void bud(int x, int z, int y, BlockState bloom) {
        for (int h = bank(x, z) + 1; h < y; h++) put(x, h, z, h == y - 1 ? VEIN : ROOT);
        blocks.put(new BlockPos(x, y, z), bloom);
        put(x, y + 1, z, Blocks.PINK_STAINED_GLASS);
        put(x - 1, y, z, Blocks.PURPLE_STAINED_GLASS);
        put(x + 1, y, z, Blocks.MAGENTA_STAINED_GLASS);
    }

    private void flowers() {
        // Plant only after the stonework and roots have replaced their share of the moss.
        for (int x = -13; x <= 13; x++) {
            if (Math.abs(x) < 3) continue;
            for (int z = -41; z <= -35; z++) {
                var soil = new BlockPos(x, bank(x, z), z);
                if (!blocks.get(soil).is(Blocks.MOSS_BLOCK) || blocks.containsKey(soil.above())) continue;
                int mix = Math.floorMod(17*x + 7*z + 3*x*z, 13);
                if (mix < 4) blocks.put(soil.above(), Blocks.ALLIUM.defaultBlockState());
                else if (mix < 9) blocks.put(soil.above(), Blocks.PINK_PETALS.defaultBlockState()
                        .setValue(BlockStateProperties.FLOWER_AMOUNT, Math.min(4, mix - 3)));
                else if (mix == 9) blocks.put(soil.above(), Blocks.PURPLE_CARPET.defaultBlockState());
            }
        }
    }
}
