package com.tonywww.elder_bosses.arena;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** South end of the fissure. The tilted sarcophagus is also the first flight of stairs. */
final class FissureEntry {
    private static final Block RIM = Blocks.CALCITE;
    private static final Block BONE = Blocks.BONE_BLOCK;
    private static final Block ASH = Blocks.POLISHED_DIORITE;
    private static final Block DARK = Blocks.POLISHED_BLACKSTONE_BRICKS;
    private static final Block KEY = Blocks.CHISELED_POLISHED_BLACKSTONE;
    private static final Block LAMP = Blocks.PEARLESCENT_FROGLIGHT;
    private static final Block PATH = Blocks.CYAN_TERRACOTTA;
    private static final Block SEAL = Blocks.AMETHYST_BLOCK;
    private static final Block VIOLET = Blocks.PURPLE_STAINED_GLASS;
    private static final Block LILAC = Blocks.MAGENTA_STAINED_GLASS;
    private final Map<BlockPos, BlockState> blocks;

    private FissureEntry(Map<BlockPos, BlockState> blocks) {
        this.blocks = blocks;
    }

    static void build(Map<BlockPos, BlockState> blocks) {
        var entry = new FissureEntry(blocks);
        entry.shell();
        entry.shore();
        entry.altar();
        entry.descent();
        entry.pendants();
        entry.lid();
    }

    private void put(int x, int y, int z, Block block) {
        blocks.put(new BlockPos(x, y, z), block.defaultBlockState());
    }

    private void row(int left, int right, int y, int z, Block block) {
        for (int x = left; x <= right; x++) put(x, y, z, block);
    }

    private void pier(int x, int z, int bottom, int top, Block block) {
        for (int y = bottom; y <= top; y++) put(x, y, z, block);
    }

    private static Block stone(int x, int y, int z) {
        int vein = Math.floorMod(4 * y + z + x + Math.floorDiv(z - x, 5), 29);
        if (vein < 3) return Blocks.TUFF;
        if (vein < 10) return Blocks.DEEPSLATE;
        return vein < 23 ? Blocks.SMOOTH_BASALT : Blocks.COBBLED_DEEPSLATE;
    }

    private void shell() {
        for (int z = 32; z <= 62; z++) {
            // Meet the hall vault at Y=24. Open the last part of the descent to the sky.
            int roof = Math.min(39, z - 8);
            for (int x = -16; x <= 16; x++) {
                int edge = Math.abs(x);
                if (edge == 16 || z == 62) {
                    for (int y = -1; y <= roof + 2; y++) put(x, y, z, stone(x, y, z));
                    continue;
                }
                if (edge < 4 && z >= 48 && z <= 55) continue;
                put(x, roof, z, stone(x, roof, z));
                // Overlap adjacent rises in the roof, with dark staggered rock folds on either side.
                if (z <= 47) put(x, roof - 1, z, stone(x, roof - 1, z));
                if (edge >= 14) {
                    int lip = (edge - 13) * 2 + Math.floorMod(z * 5 + x, 4);
                    pier(x, z, roof - lip, roof - 1, stone(x, roof, z));
                }
                if (z == 32) pier(x, z, roof + 1, roof + 2, Blocks.DEEPSLATE);
            }
        }

        // Half-buried coffers in the side walls. Light shines out from between their ribs.
        for (int side : new int[]{-1, 1}) {
            for (int z = 34; z < 62; z += 6) {
                int bottom = z < 41 ? 0 : 12;
                int top = Math.min(27, z - 14);
                int x = side * 15;
                pier(x, z, bottom, top, Blocks.POLISHED_BASALT);
                put(x, bottom + 1, z, ASH);
                put(x, top, z, RIM);
                put(side * 16, bottom + 3, z + 1, LAMP);
                put(side * 16, top - 1, z + 1, LAMP);
            }
        }
    }

    private void shore() {
        // Solid basin. The north edge meets the hall's closed shore at Z=31.
        // Only the pool uses real water. Its bed rises in three full steps towards the dry floor.
        for (int z = 32; z <= 41; z++) {
            for (int x = -15; x <= 15; x++) {
                int side = Math.abs(x);
                if (side <= 8 && z < 41) {
                    int depth = Math.min(z - 31, Math.min(4, 10 - side));
                    // Each white launch lip points at a matching pearl on the deep basin floor.
                    // The lozenges are flush in the stone. Leave all water columns at full depth.
                    int ring = Math.abs(side - 4) + Math.abs(z - 37);
                    Block bed = stone(x, -depth, z);
                    if (ring == 0 || (side == 4 && (z == 34 || z == 39)) || (side == 8 && z == 37)) bed = LAMP;
                    else if (ring == 1) bed = SEAL;
                    else if (ring == 2) bed = ASH;
                    pier(x, z, -5, -depth - 1, bed);
                    pier(x, z, -depth, -1, Blocks.WATER);
                } else {
                    pier(x, z, side <= 10 ? -5 : -1, -1, stone(x, -1, z));
                }
            }
        }
        // The dam carries the shrine. Its dry east flank is the walkable way back.
        for (int x = -15; x <= 9; x++) {
            pier(x, 41, 0, 10, stone(x, 0, 41));
            if (x % 4 == 0) pier(x, 41, 0, 10, Blocks.POLISHED_BASALT);
            if (Math.abs(x) == 4) put(x, 5, 41, LAMP);
        }
        // An upright stone coffin is visible when looking back from the water.
        for (int y = 1; y <= 9; y++) {
            int width = y == 1 || y == 9 ? 1 : y < 6 ? 2 : 3;
            row(-width, width, y, 41, y == 1 || y == 9 ? RIM : DARK);
            put(-width, y, 41, y == 6 ? BONE : ASH);
            put(width, y, 41, y == 6 ? BONE : ASH);
            if (y >= 3 && y <= 7) put(0, y, 41, y == 6 ? LAMP : SEAL);
        }
        row(10, 13, -1, 32, PATH);
        row(10, 13, -1, 33, PATH);
        for (int i = 0; i < 12; i++) {
            int z = 34 + i;
            flight(10, 13, i, z, Direction.SOUTH);
            for (int x : new int[]{9, 14}) {
                pier(x, z, x == 9 ? -5 : -1, i + 1, DARK);
                put(x, i + 1, z, i % 5 == 0 ? LAMP : ASH);
            }
        }
    }

    private void altar() {
        // A dry corridor beneath the hanging coffin links both stairways and the offering.
        for (int z = 41; z <= 61; z++) {
            for (int x = -15; x <= 15; x++) {
                if (z <= 45 && x >= 9) continue;
                int side = Math.abs(x);
                boolean lane = side <= 1 || x < 0 && z >= 53 && z <= 55 && x >= -12
                        || x > 0 && x <= 13 && z >= 46 && z <= 48;
                put(x, 11, z, lane ? PATH : stone(x, 11, z));
            }
        }
        // Retain the far side of the dry return stairs.
        for (int z = 41; z <= 45; z++) pier(15, z, 0, 13, Blocks.DEEPSLATE);
        for (int z = 37; z <= 40; z++) {
            row(-2, 2, 11, z, DARK);
            row(-1, 1, 11, z, z == 38 ? SEAL : ASH);
            row(-2, 2, 10, z, Blocks.POLISHED_BASALT);
            for (int x : new int[]{-2, 2}) {
                put(x, 12, z, z == 40 ? SEAL : BONE);
                put(x, 13, z, z == 40 ? LAMP : ASH);
            }
        }
        row(-1, 1, 12, 37, RIM);
        row(-1, 1, 13, 37, VIOLET);
        put(0, 12, 38, KEY); // Replaced with the registered altar at placement.
        // Leave two bright launch lips behind the shrine. Even a running jump starts nine
        // blocks short of the opposite bank. All other ledges have two-block balustrades.
        for (int x = -15; x <= 8; x++) {
            int side = Math.abs(x);
            if (side <= 2) continue;
            if (side <= 5) {
                put(x, 11, 41, RIM);
                put(x, 11, 42, side == 4 ? LAMP : ASH);
                if (side == 4) put(x, 11, 43, SEAL);
            } else {
                put(x, 12, 41, DARK);
                put(x, 13, 41, side == 6 ? LAMP : ASH);
            }
        }
        for (int z = 41; z <= 45; z++) pier(8, z, 11, 13, DARK);
        for (int x : new int[]{-5, 5}) {
            for (int z = 46; z <= 60; z += 6) {
                if (x > 0 && z == 46) continue;
                int top = Math.min(37, z - 12);
                pier(x, z, 12, top, Blocks.POLISHED_BASALT);
                put(x, 12, z, ASH);
                put(x, 15, z, LAMP);
                put(x, top, z, RIM);
            }
        }
        for (int x = -8; x <= 8; x += 4) put(x, 14, 61, LAMP);
        // A broken pale thread turns from the west stairs towards the altar. The dry return
        // to the east retains its cyan floor, with the same paired lights as the stair rails.
        for (int x = -9; x <= -2; x++) put(x, 11, 54, x == -8 || x == -3 ? LAMP : ASH);
        for (int z = 44; z <= 54; z++) {
            put(0, 11, z, z % 5 == 4 ? LAMP : ASH);
            if (z % 5 == 0) {
                put(-1, 11, z, RIM);
                put(1, 11, z, RIM);
            }
        }
        for (int z : new int[]{46, 48}) {
            put(6, 11, z, LAMP);
            put(11, 11, z, LAMP);
        }
    }

    private void flight(int left, int right, int y, int z, Direction facing) {
        var step = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        for (int x = left; x <= right; x++) {
            blocks.put(new BlockPos(x, y, z), step);
            put(x, y - 1, z, DARK);
        }
    }

    private void descent() {
        // Sixteen rises down the central coffin, a flat west turn, then twelve more to the lower hall.
        for (int z = 35; z <= 39; z++) {
            row(-13, 3, 23, z, PATH);
            row(-13, 3, 22, z, DARK);
            for (int x : new int[]{-13, 3}) pier(x, z, 24, 25, ASH);
        }
        for (int x = -13; x <= 3; x++) {
            pier(x, 35, 24, 25, DARK);
            if (x >= -8 && x <= -3) pier(x, 39, 24, 25, ASH);
            if (x % 5 == 0) put(x, 24, 35, LAMP);
        }
        for (int z = 40; z <= 55; z++) {
            int y = z - 16;
            flight(-2, 2, y, z, Direction.SOUTH);
            for (int x : new int[]{-3, 3}) {
                pier(x, z, y - 2, y + 1, z % 5 == 0 ? BONE : ASH);
                put(x, y + 2, z, z % 5 == 0 ? LAMP : RIM);
                put(x, y - 1, z, z % 5 == 0 ? KEY : DARK);
            }
            if (z > 51) continue;
            int back = 63 - z;
            flight(-12, -9, back, z, Direction.NORTH);
            for (int x : new int[]{-13, -8}) {
                pier(x, z, back - 1, back + 1, DARK);
                put(x, back + 2, z, z % 5 == 1 ? LAMP : ASH);
            }
        }
        for (int x = -12; x <= -9; x++) put(x, 11, 52, ASH);
    }

    private void pendants() {
        // A drooping bloom suspended from the underside of the west turn. Leave four
        // blocks of air above the altar and both launch lanes clear beside it.
        pier(0, 38, 20, 21, Blocks.MUDDY_MANGROVE_ROOTS);
        put(0, 19, 38, KEY);
        put(0, 18, 38, SEAL);
        put(0, 17, 38, LAMP);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int x = d.getStepX(), z = d.getStepZ();
            put(x, 19, 38 + z, Blocks.MANGROVE_ROOTS);
            put(x, 18, 38 + z, VIOLET);
            put(x, 17, 38 + z, LILAC);
            if (x != 0) {
                put(2 * x, 18, 38, SEAL);
                put(2 * x, 19, 38, VIOLET);
            }
        }
        // Calcified tendrils hang in the gaps between flights, outside the stair rails.
        for (int side : new int[]{-1, 1}) {
            for (int z = 41; z <= 53; z += 4) {
                int cap = z <= 47 ? z - 10 : 38;
                int low = cap - 3 - Math.floorMod(z + side, 5);
                int x = 5 * side;
                pier(x, z, low, cap, Blocks.MANGROVE_ROOTS);
                pier(x + side, z, cap - 2, cap, Blocks.MUDDY_MANGROVE_ROOTS);
                put(x, low, z, LAMP);
                put(x, low - 1, z, VIOLET);
            }
        }
    }

    private void lid() {
        // The top of the ridge is also the arrival platform. Frame the shaft on three sides.
        for (int z = 48; z <= 55; z++) {
            // Continue the two rows of pearl lights up the shaft to the visible entrance arch.
            for (int x : new int[]{-4, 4}) {
                pier(x, z, 40, 41, ASH);
                if ((z & 1) == 0) put(x, 41, z, LAMP);
            }
        }
        for (int x = -4; x <= 4; x++) pier(x, 47, 40, 41, RIM);
        for (int z = 56; z <= 61; z++) {
            row(-3, 3, 39, z, PATH);
            if (z == 56 || z == 61) row(-2, 2, 39, z, ASH);
        }
        for (int side : new int[]{-1, 1}) {
            int jamb = 3 * side;
            pier(jamb, 56, 40, 44, BONE);
            put(jamb, 41, 56, LAMP);
            pier(4 * side, 56, 40, 45, DARK);
            pier(jamb, 55, 42, 44, ASH);
            pier(2 * side, 56, 44, 45, RIM);
            // A long chipped lid stands on one edge of the fissure. Its inlaid center
            // drops away towards the opposite end and exposes the pale underlying ribs.
            for (int z = 48; z <= 60; z++) {
                int top = 41 + (side > 0 ? (z - 48) / 2 : (60 - z) / 4);
                int x = side * (side > 0 ? 8 : 10);
                for (int i = -2; i <= 2; i++) {
                    int px = x + i;
                    boolean rim = Math.abs(i) == 2 || z == 48 || z == 60;
                    boolean chip = (z == 52 || z == 53) && side * i == -2;
                    int y = top - (rim ? 0 : 1) - (chip ? 2 : 0);
                    pier(px, z, 40, y - 1, z % 4 == 0 ? BONE : Blocks.POLISHED_BASALT);
                    put(px, y, z, chip ? Blocks.MOSS_BLOCK : rim ? RIM : i == 0 ? KEY : ASH);
                    if (rim && !chip && i == -2 * side && z % 4 == 0) {
                        put(px, y - 1, z, LAMP);
                        put(px, y, z, BONE);
                    }
                }
            }
            // Ribs emerging through the lower end of each weathered lid. Stagger their
            // profiles so the entrance is recognizable even from along the coast.
            int x = side > 0 ? 11 : -13;
            for (int z = 49; z <= 59; z += 5) {
                int high = side > 0 ? 42 + (z - 49) / 3 : 41 + (59 - z) / 2;
                pier(x, z, 40, high - 1, Blocks.POLISHED_BASALT);
                put(x, high, z, BONE);
                put(x - side, high, z, RIM);
                put(x - side, high + 1, z, z == 54 ? SEAL : ASH);
            }
        }
        row(-3, 3, 46, 56, ASH);
        row(-2, 2, 47, 56, RIM);
        put(0, 46, 56, LAMP);
        put(0, 47, 56, SEAL);
        // A split crown in silhouette. Recess the glowing stone behind violet facets.
        for (int s : new int[]{-1, 1}) {
            put(s, 45, 56, ASH);
            put(s, 47, 56, BONE);
            put(2 * s, 48, 56, s > 0 ? RIM : BONE);
            put(3 * s, 45, 56, KEY);
            put(3 * s, 46, 57, RIM);
            put(2 * s, 46, 57, ASH);
            put(s, 47, 57, VIOLET);
        }
        put(0, 46, 57, LILAC);
        put(0, 45, 56, VIOLET);
    }
}
