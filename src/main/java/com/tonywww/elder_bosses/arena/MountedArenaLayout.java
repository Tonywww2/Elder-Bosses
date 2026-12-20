package com.tonywww.elder_bosses.arena;

import static com.tonywww.elder_bosses.arena.MountedScale.blocks;

import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** The Sunken Foundry. Local +Z is the gate, Y=0 is the trial's standing plane. */
public final class MountedArenaLayout {
    private static final Block COPPER = Blocks.WAXED_CUT_COPPER;
    private static final Block BRONZE = Blocks.WAXED_EXPOSED_CUT_COPPER;
    private static final Block PATINA = Blocks.WAXED_WEATHERED_CUT_COPPER;
    private static final Block VERDIGRIS = Blocks.WAXED_OXIDIZED_CUT_COPPER;
    private static final Block IRON = Blocks.POLISHED_BLACKSTONE_BRICKS;
    private static final Block FLUTED = Blocks.POLISHED_BASALT;
    private static final Block SEAL = Blocks.CHISELED_POLISHED_BLACKSTONE;
    private static final Block LIGHT = Blocks.OCHRE_FROGLIGHT;
    static final Comparator<BlockPos> BOTTOM_UP = Comparator.<BlockPos>comparingInt(BlockPos::getY)
            .thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX);
    private final Map<BlockPos, BlockState> blocks = new TreeMap<>(BOTTOM_UP);

    private MountedArenaLayout() {}

    /** Later details replace the substrate in memory. Placement sees each cell once, bottom first. */
    public static Map<BlockPos, BlockState> build() {
        var court = new MountedArenaLayout();
        court.drum();
        court.arcades();
        court.gate();
        court.sunWheel();
        court.garden();
        var result = new TreeMap<BlockPos, BlockState>(BOTTOM_UP);
        Cells target = (x, y, z, state) -> result.put(new BlockPos(x,y,z), state);
        court.blocks.forEach((pos, state) -> expand(pos, state, MountedArenaSite.COURT_TOP, target));
        return Collections.unmodifiableMap(result);
    }

    @FunctionalInterface
    interface Cells {
        void set(int x, int y, int z, BlockState state);
    }

    // Scale the outer edge of each cell away from the centre line. Mirroring preserves the
    // centre block and keeps the last dry row exactly on the clearance radius.
    static int first(int coordinate) {
        return coordinate > 0 ? blocks(coordinate - 1) + 1 : blocks(coordinate);
    }

    static void expand(BlockPos cell, BlockState state, int ceiling, Cells target) {
        int u = cell.getX(), v = cell.getY(), w = cell.getZ();
        int x0 = first(u), x1 = -first(-u), z0 = first(w), z1 = -first(-w);
        int bottom = blocks(v), top = Math.min(ceiling, blocks(v + 1) - 1);
        if (state.getBlock() instanceof SlabBlock || state.is(Blocks.ALLIUM)
                || state.is(Blocks.PINK_PETALS) || state.is(Blocks.PURPLE_CARPET)) top = bottom;
        for (int z = z0; z <= z1; z++) {
            // Rebuild the signed 1:1 slope in world blocks. Stretching a stair as a solid
            // voxel would produce double rises that a player cannot walk up.
            if (state.is(Blocks.DEEPSLATE_BRICK_STAIRS)) {
                boolean south = state.getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.SOUTH;
                int tread = south ? z - first(w-v) : first(w+v+1) - 1 - z;
                for (int y = bottom; y <= tread; y++) {
                    BlockState material = y == tread ? state : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                    for (int x = x0; x <= x1; x++) target.set(x, y, z, material);
                }
                continue;
            }
            for (int y = bottom; y <= top; y++) {
                for (int x = x0; x <= x1; x++) target.set(x, y, z, state);
            }
        }
    }

    private void put(int x, int y, int z, Block block) {
        blocks.put(new BlockPos(x, y, z), block.defaultBlockState());
    }

    private void post(int x, int z, int bottom, int top, Block block) {
        for (int y = bottom; y <= top; y++) put(x, y, z, block);
    }

    private static int grain(int x, int z) {
        int h = x * 0x45d9f3b ^ z * 0x119de1f3;
        h = (h ^ (h >>> 16)) * 0x45d9f3b;
        return (h ^ (h >>> 16)) & 31;
    }

    private void drum() {
        for (int z = -42; z <= 42; z++) {
            for (int x = -42; x <= 42; x++) {
                double r = Math.hypot(x, z);
                if (r > 42.5) continue;
                double angle = Math.atan2(x, z);
                double sector = angle * 8 / Math.PI;
                double rib = r * Math.abs(Math.sin((sector - Math.rint(sector)) * Math.PI / 8));
                int fleck = grain(x, z);
                put(x, -1, z, paving(x, z, r, angle, rib, fleck));

                // Recessed coffers, radial ribs and a stepped central bearing on the underside.
                if (r < 7 || rib < 0.95 || Math.abs(r - 14) < 0.9 || Math.abs(r - 25) < 0.9
                        || r > 34.5 && r < 41.8) {
                    put(x, -2, z, rib < 0.95 ? FLUTED : Blocks.DEEPSLATE_BRICKS);
                }
                if (r < 5 || Math.abs(r - 36) < 0.85 || r < 36 && rib < 0.65 && Math.round(sector) % 2 == 0) {
                    put(x, -3, z, r < 3 || rib < 0.65 ? IRON : BRONZE);
                }
                if (r < 2.5 || Math.abs(r - 36) < 0.85 && rib < 1.6) {
                    put(x, -4, z, r < 1 || rib < 0.45 ? LIGHT : VERDIGRIS);
                }

                // Full-height continuous parapet, including behind the southern gate.
                if (r >= 40.5) {
                    post(x, z, 0, 4, fleck < 6 ? Blocks.CRACKED_DEEPSLATE_BRICKS : IRON);
                    put(x, 3, z, rib < 1.6 ? BRONZE : fleck < 7 ? PATINA : VERDIGRIS);
                    if (rib < 1.6) put(x, 5, z, Blocks.DEEPSLATE_BRICK_SLAB);
                } else if (r >= 36 && Math.abs(x) > 11 && rib > 1.1) {
                    int top = r >= 38.2 ? 1 : 0;
                    post(x, z, 0, top, Blocks.DEEPSLATE_BRICKS);
                    put(x, top, z, r - 2.2 * top < 36.85 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
                }
            }
        }
    }

    private static Block paving(int x, int z, double r, double angle, double rib, int fleck) {
        // Separate bronze teeth mark the combat boundary.
        if (r >= 30) {
            if (rib < 0.6 && Math.abs(r - 33) < 0.55) return LIGHT;
            if (rib < 1.6 && Math.abs(r - 32) + rib * 0.65 < 2.1) return rib < 0.6 ? BRONZE : SEAL;
            if (Math.abs(x) <= 4 && z > 0) return Math.abs(x) == 4 ? PATINA : IRON;
            if (z < 0 && r >= 34 && Math.abs(x) < 13) return fleck < 8 ? Blocks.TUFF : Blocks.MOSS_BLOCK;
            return r < 31 || r >= 34 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE;
        }
        if (r < 2) return r == 0 ? SEAL : Blocks.DEEPSLATE_TILES;
        // Broken spiral grooves sit over broad patches of damp slate.
        double vein = 0.64 * r + 5 * angle + 0.32 * Math.sin(z * 0.4);
        if (r > 4 && Math.cos(vein) > 0.92 && Math.sin(r * 1.1 + 3 * angle) > -0.35) {
            return fleck < 7 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES;
        }
        double wash = Math.sin(x * 0.29 + 0.7 * Math.sin(z * 0.4)) + Math.cos(z * 0.37 - x * 0.12);
        if (wash + fleck * 0.013 > 0.9) return fleck < 6 ? Blocks.GRAY_CONCRETE : Blocks.CYAN_TERRACOTTA;
        if (wash < -0.7) return fleck < 5 ? Blocks.DEEPSLATE : Blocks.SMOOTH_BASALT;
        return fleck < 4 ? Blocks.SMOOTH_BASALT : Blocks.POLISHED_DEEPSLATE;
    }

    private void arcades() {
        // Six spans per side. Build in polar space so even the diagonal arches have depth.
        for (int side : new int[]{-1, 1}) {
            for (int x = 12; x <= 40; x++) {
                for (int z = -36; z <= 36; z++) {
                    double r = Math.hypot(x, z);
                    if (r < 37.1 || r > 39.6) continue;
                    double sector = Math.atan2(x, z) * 8 / Math.PI;
                    int bay = (int) sector;
                    if (bay < 1 || bay > 6) continue;
                    double span = Math.abs(sector - Math.rint(sector)) * 15;
                    boolean broken = (bay + side) % 3 == 0;
                    if (broken && span > (sector - bay < 0.5 ? 4.6 : 2.8)) continue;
                    int y = 7 + Math.min(4, (int) (span * 0.69));
                    put(side * x, y, z, span > 6.5 ? BRONZE : IRON);
                    put(side * x, y + 1, z, r < 38.3 ? PATINA : Blocks.DEEPSLATE_BRICKS);
                    if (span > 6.5) put(side * x, y + 2, z, SEAL);
                }
            }
            for (int i = 1; i <= 7; i++) {
                double a = i * Math.PI / 8;
                int x = side * (int) Math.round(38 * Math.sin(a));
                int z = (int) Math.round(38 * Math.cos(a));
                pier(x, z, i % 2 == 0);
                if (i == 7 || (i + side) % 3 == 0) continue;
                double mid = a + Math.PI / 16;
                pendant(side * (int) Math.round(38 * Math.sin(mid)), 11, (int) Math.round(38 * Math.cos(mid)));
            }
        }
    }

    private void pier(int x, int z, boolean tall) {
        for (int u = -2; u <= 2; u++) {
            for (int v = -2; v <= 2; v++) {
                int d = u * u + v * v;
                if (d > 5) continue;
                post(x + u, z + v, 0, 2, d > 2 ? IRON : Blocks.DEEPSLATE_BRICKS);
                if (d < 3) {
                    post(x + u, z + v, 3, 7, d == 2 ? FLUTED : SEAL);
                    put(x + u, 4, z + v, d == 1 ? BRONZE : PATINA);
                    if (tall) post(x + u, z + v, 9, 12, d == 2 ? IRON : VERDIGRIS);
                }
                put(x + u, 8, z + v, d > 2 ? BRONZE : IRON);
            }
        }
        if (tall) {
            put(x, 13, z, COPPER);
            put(x, 14, z, LIGHT);
            put(x, 15, z, Blocks.WAXED_CUT_COPPER_SLAB);
        }
    }

    private void pendant(int x, int beam, int z) {
        post(x, z, beam - 2, beam - 1, Blocks.CHAIN);
        put(x, beam - 3, z, BRONZE);
        put(x, beam - 4, z, LIGHT);
        put(x, beam - 5, z, VERDIGRIS);
    }

    private void gate() {
        // Nested stepped vaults lead to a sealed, copper-bound pair of doors.
        for (int z = 35; z <= 40; z++) {
            int shoulder = z <= 37 ? 7 : 6;
            boolean face = z == 35 || z == 38;
            for (int x = -shoulder - 1; x <= shoulder + 1; x++) {
                int u = Math.abs(x);
                int y = shoulder + Math.min(5, Math.max(0, shoulder - u));
                if (u >= shoulder - 1) {
                    post(x, z, 0, y, u == shoulder ? FLUTED : IRON);
                    put(x, 2, z, PATINA);
                    put(x, 6, z, u == shoulder ? LIGHT : BRONZE);
                }
                put(x, y, z, face ? BRONZE : IRON);
                put(x, y + 1, z, face ? COPPER : Blocks.DEEPSLATE_BRICKS);
                put(x, y + 2, z, u == 0 ? SEAL : VERDIGRIS);
            }
        }
        for (int x = -5; x <= 5; x++) {
            int top = 9 - Math.abs(x) / 2;
            for (int y = 0; y <= top; y++) {
                Block door = x == 0 || y == 1 || y == 5 || y == top ? BRONZE : Blocks.MANGROVE_PLANKS;
                put(x, y, 41, Math.abs(x) == 1 && y == 3 ? SEAL : door);
            }
        }
        for (int side : new int[]{-1, 1}) {
            post(side * 7, 36, 10, 13, PATINA);
            put(side * 7, 14, 36, LIGHT);
            put(side * 7, 15, 36, COPPER);
            post(side * 10, 36, 0, 4, FLUTED);
            put(side * 10, 5, 36, BRONZE);
            put(side * 10, 6, 36, Blocks.SHROOMLIGHT);
        }
        pendant(0, 12, 36);
    }

    private void sunWheel() {
        // The wheel's axle faces the gate. Patinated outer race, recessed spokes, hot centre.
        for (int x = -10; x <= 10; x++) {
            for (int y = 2; y <= 20; y++) {
                int v = y - 11;
                double r = Math.hypot(x, v);
                boolean spoke = x == 0 || v == 0 || Math.abs(x) == Math.abs(v);
                if (r >= 6.7 && r <= 9.2) {
                    put(x, y, -39, IRON);
                    put(x, y, -38, r > 8.25 ? VERDIGRIS : PATINA);
                    if (spoke) put(x, y, -37, BRONZE);
                }
                if ((spoke || Math.abs(x) == Math.abs(v) + 1) && r <= 7.5) put(x, y, -39, BRONZE);
                if (r >= 4.2 && r <= 5.6) put(x, y, -38, spoke ? LIGHT : COPPER);
                if (r <= 3) {
                    put(x, y, -38, SEAL);
                    put(x, y, -37, Math.abs(x) + Math.abs(v) <= 2 ? LIGHT : BRONZE);
                }
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int x = 8; x <= 10; x++) {
                post(side * x, -40, 0, 12, FLUTED);
                post(side * x, -39, 0, 7, IRON);
                put(side * x, 13, -40, PATINA);
            }
        }
        for (int z = -39; z <= -35; z++) {
            int top = Math.min(2, -35 - z);
            for (int x = -6; x <= 6; x++) {
                post(x, z, 0, top, IRON);
                put(x, top, z, Math.abs(x) == 5 ? BRONZE : Blocks.POLISHED_DEEPSLATE);
            }
        }
    }

    private void garden() {
        // Inert stained-glass flowers and root bundles need no growth or support updates.
        for (int side : new int[]{-1, 1}) {
            for (int i = 0; i < 3; i++) {
                int x = side * (4 + 4 * i), z = i == 0 ? -36 : -37;
                int y = i == 0 ? 4 : i == 1 ? 6 : 3;
                post(x, z, i == 0 ? 2 : 0, y - 1, Blocks.MOSS_BLOCK);
                put(x, y, z, Blocks.PEARLESCENT_FROGLIGHT);
                put(x, y + 1, z, Blocks.PINK_STAINED_GLASS);
                for (int d : new int[]{-1, 1}) {
                    put(x + d, y, z, Blocks.MAGENTA_STAINED_GLASS);
                    put(x, y, z + d, Blocks.PURPLE_STAINED_GLASS);
                    post(x + d, z + 1, 0, 1 + grain(x + d, z) % 3, Blocks.AMETHYST_BLOCK);
                }
            }
            for (int x = 7; x <= 12; x++) {
                int top = 10 + grain(x, side) % 3;
                post(side * x, -39, 10, top, Blocks.WARPED_WART_BLOCK);
                put(side * x, 10, -38, Blocks.MOSS_BLOCK);
                post(side * x, -37, 8 - grain(side * x, top) % 3, 10, Blocks.MANGROVE_ROOTS);
            }
        }
    }
}
