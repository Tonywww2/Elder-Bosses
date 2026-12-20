package com.tonywww.elder_bosses.arena;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Stone Coffin Fissure, authored in local coordinates. The southern stairwell owns its whole cutout. */
final class FissureHall {
    private static final int EDGE = 42;
    private static final Block GLOW = Blocks.PEARLESCENT_FROGLIGHT;
    private static final Block ASH = Blocks.SMOOTH_BASALT;
    private static final Block PALE = Blocks.CALCITE;
    private final Map<BlockPos, BlockState> blocks;
    // One empty cell around the height field makes an outside neighbour an unambiguous wall.
    private final int[][] roof = new int[2 * EDGE + 3][2 * EDGE + 3];

    private FissureHall(Map<BlockPos, BlockState> blocks) {
        this.blocks = blocks;
    }

    static void build(Map<BlockPos, BlockState> blocks) {
        var hall = new FissureHall(blocks);
        hall.vault();
        hall.shallows();
        hall.shipwrecks();
        hall.roots();
        hall.flowstone();
    }

    private static boolean entrance(int x, int z) {
        return z >= 32 && Math.abs(x) <= 16;
    }

    private static int grain(int x, int y, int z) {
        int h = x * 0x45d9f3b ^ z * 0x119de1f3 ^ y * 0x632be5ab;
        h = (h ^ (h >>> 16)) * 0x45d9f3b;
        return (h ^ (h >>> 16)) & 31;
    }

    private void put(int x, int y, int z, Block block) {
        blocks.put(new BlockPos(x, y, z), block.defaultBlockState());
    }

    private void column(int x, int z, int low, int high, Block block) {
        for (int y = low; y <= high; y++) put(x, y, z, block);
    }

    private int height(int x, int z) {
        return roof[x + EDGE + 1][z + EDGE + 1];
    }

    private void vault() {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                if (entrance(x, z)) continue;
                double r = Math.hypot(x, z);
                double a = Math.atan2(x, z);
                double rim = 40.6 + Math.sin(5*a) + 0.7*Math.cos(9*a) + 0.45*Math.sin(17*a);
                if (r > rim && !(z < -34 && Math.abs(x) <= 14)) continue;
                roof[x + EDGE + 1][z + EDGE + 1] = FissureSkylight.roof(x, z);
            }
        }

        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                int y = height(x,z);
                if (y == 0) continue;
                double r = Math.hypot(x,z);
                put(x, -1, z, beach(x, z, r));
                if (z == 31 && Math.abs(x) <= 16) {
                    // The drop pool backs onto this lip. Keep it watertight even before the stairwell is placed.
                    column(x,z,-5,-2, Blocks.DEEPSLATE);
                    column(x,z,24,25, ASH);
                    continue;
                }
                int low = Math.min(Math.min(height(x-1,z), height(x+1,z)), Math.min(height(x,z-1), height(x,z+1)));
                // Continue the higher column down the face of a fault to close vertical seams.
                low = Math.min(low, y);
                double window = skylight(x,z);
                for (int h = low; h <= y; h++) {
                    Block block = rock(x,h,z);
                    if (window < 0) block = Blocks.LIGHT_GRAY_STAINED_GLASS;
                    else if (window < 1.2) block = grain(x,h,z) < 3 ? GLOW : Blocks.TUFF;
                    put(x,h,z,block);
                }
                if (low > 0 && r > 34.5 && !(z <= -34 && Math.abs(x) < 14)) {
                    int stone = grain(x,0,z);
                    int talus = (int) ((r - 34.5) * (.46 + .46 * Math.sin(.5*x - .4*z)) + stone * .065);
                    for (int h = 0; h < talus; h++) put(x,h,z,rock(x,h,z));
                    if (stone < 9) {
                        int length = 1 + grain(z,1,x) % 8;
                        column(x,z,low-length,low-1,stone < 3 ? Blocks.BASALT : ASH);
                    }
                }
            }
        }
    }

    // Branching crack running north-south. Glass keeps rain and falling entities out of the hall.
    private static double skylight(int x, int z) {
        double u = x - FissureSkylight.center(z);
        double width = 3.9 - .006*z*z + .58*Math.cos(.84*z);
        double branch = Math.abs(u + .7*z + 4) - 1.7 + .014*(z-5)*(z-5);
        return Math.min(Math.abs(u) - width, branch);
    }

    private static Block rock(int x, int y, int z) {
        int n = grain(x,y,z);
        double band = y + .22*x + .16*z + Math.sin(.31*z-.17*x);
        if (Math.cos(.68*band) + n * .012 > 1) return n < 21 ? Blocks.TUFF : ASH;
        if (Math.sin(.64*x + .48*z + y * .09) > .42) return n < 6 ? Blocks.BLACKSTONE : Blocks.BASALT;
        return n < 8 ? ASH : n < 14 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE;
    }

    private static Block beach(int x, int z, double r) {
        int n = grain(x,-1,z);
        if (r > 33) return n < 9 ? Blocks.TUFF : Blocks.DEEPSLATE;
        // Long pools divided by broken lines of sediment. Leave circular outlines to hazard markers.
        double stream = x + .27*z + 3.3*Math.sin(.19*z) + 1.8*Math.cos(.32*x + .17*z);
        double wash = Math.sin(.52*stream) + .65*Math.cos(.45*z - .13*x) + n * .009;
        if (wash > 1.27) return n < 6 ? Blocks.GRAY_CONCRETE : Blocks.CYAN_TERRACOTTA;
        if (wash < -.68) return n < 5 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE;
        if (wash < .25) return n < 4 ? Blocks.GRAY_TERRACOTTA : Blocks.GRAY_CONCRETE;
        return n < 6 ? Blocks.DEEPSLATE : ASH;
    }

    private void shallows() {
        // Bent light wells. A stone cap masks the lamp itself and the flush smoky glass carries the light.
        for (int row = -3; row <= 3; row++) {
            for (int col = -3; col <= 3; col++) {
                int x = 10*col + 5*(row & 1) + grain(col,2,row)%3 - 1;
                int z = 9*row + grain(row,3,col)%3 - 1;
                if (x*x + z*z > 31*31) continue;
                int side = (grain(x,4,z) & 1) == 0 ? 1 : -1;
                column(x,z,-2,-1,Blocks.GRAY_STAINED_GLASS);
                put(x + side,-2,z,GLOW);
                for (int u = -1; u <= 2; u++) {
                    int dx = x + side*u;
                    put(dx,-2,z-1,ASH);
                    put(dx,-2,z+1,ASH);
                    if (u == -1 || u == 2) put(dx,-2,z,ASH);
                    else put(dx,-3,z,Blocks.BLACKSTONE);
                }
            }
        }
    }

    private void shipwrecks() {
        // Two inverted hulls project from the vault, leaving a jagged slit of daylight between them.
        coffin(-7,-7, -5,-1, 28,22,6);
        coffin(12,13, 5,-1, 25,23,5);
        // Partly buried hulls and broken diagonals form the asymmetric shoreline.
        coffin(-38,-11, 0,1, 23,-3,9);
        coffin(38,11, 0,-1, 22,0,11);
        coffin(-32,-22, 1,-1, 15,1,6);
        coffin(22,-32, 1,1, 15,-4,10);
        coffin(-22,32, -1,-1, 15,-3,7);
        coffin(32,22, -1,1, 15,-4,7);
    }

    // Project cell centres into the coffin's long and short axes, keeping diagonal bevels gap-free.
    private void coffin(int x0, int z0, int dx, int dz, int length, int bottom, int rise) {
        double norm = Math.hypot(dx,dz);
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                if (height(x,z) == 0 || z >= 31 && Math.abs(x) <= 16) continue;
                int along = (int) Math.round(((x-x0)*dx + (z-z0)*dz) / norm);
                if (along < 0 || along > length) continue;
                int across = (int) Math.round(Math.abs((x-x0)*dz - (z-z0)*dx) / norm);
                int end = Math.min(along,length-along);
                int width = end == 0 ? 2 : along < 4 ? 2 : 3;
                if (across > width) continue;
                int base = bottom + along*rise/length;
                boolean hanging = bottom > 20;
                if (!hanging && x*x + z*z <= 34*34) continue;
                if (!hanging) column(x,z,0,base-1,rock(x,base,z));
                int seam = grain(x,base,z);
                boolean clasp = along == 3 || along == length-4 || along == length/2;
                for (int h = 0; h <= 5; h++) {
                    int y = base + h;
                    if (y < 0 || y >= height(x,z)) continue;
                    int depth = hanging ? 5-h : h;
                    boolean lip = depth == 0 || depth == 4;
                    // The dark groove between the pale lips stays two blocks high on the broad face.
                    Block block = seam < 7 ? Blocks.ANDESITE : Blocks.POLISHED_ANDESITE;
                    if (across == width && !clasp && end > 0) {
                        if (depth == 5) continue;
                        if (depth == 2 || depth == 3) block = seam < 8 ? Blocks.MOSS_BLOCK : ASH;
                        if (lip && seam < 3) block = Blocks.MOSSY_STONE_BRICKS;
                    }
                    if (lip && seam >= 3) block = seam < 12 ? Blocks.DIORITE : PALE;
                    if (depth == 5) block = across == 0 ? PALE : Blocks.TUFF;
                    if (clasp || end == 0) {
                        block = depth == 2 ? Blocks.CHISELED_STONE_BRICKS : Blocks.BONE_BLOCK;
                        if (depth == 3 && across == width) block = GLOW;
                    }
                    put(x,y,z,block);
                }
                if (hanging && across <= 1 && along > length/3) {
                    column(x,z,base+6,height(x,z)-1,Blocks.COBBLED_DEEPSLATE);
                }
            }
        }
    }

    private void roots() {
        for (int i = 0; i < 21; i++) {
            double a = i * 2 * Math.PI / 21;
            int x = (int) Math.round(Math.sin(a) * 36.5);
            int z = (int) Math.round(Math.cos(a) * 36.5);
            if (z > 27 || z < -31 && Math.abs(x) < 14) continue;
            int length = 7 + grain(x,2,z) % 13;
            for (int v = -2; v <= 2; v++) {
                int bx = x + (int) Math.round(v * Math.cos(a));
                int bz = z - (int) Math.round(v * Math.sin(a));
                int high = height(bx,bz) - 1;
                int low = Math.max(3,high - length + 3*Math.abs(v));
                if (v == 0) {
                    column(bx,bz,low+4,high,Blocks.MUDDY_MANGROVE_ROOTS);
                    column(bx,bz,low,low+3,Blocks.MANGROVE_ROOTS);
                } else {
                    column(bx,bz,low,high, v == 1 ? Blocks.BASALT : Blocks.MANGROVE_ROOTS);
                }
                if (v == -1 && i % 3 == 0) {
                    put(bx,low,bz,GLOW);
                    put(bx,low-1,bz,Blocks.PURPLE_STAINED_GLASS);
                }
            }
        }
        // Tight, short strands on the broken undersides of the two overhead hulls.
        for (int x : new int[]{-27,-19,-18,-11,15,19,22,29}) {
            int z = x < 0 ? -7 + (x+7)/5 : 13 - (x-12)/5;
            column(x,z,22,26,Blocks.MANGROVE_ROOTS);
        }
    }

    /** Broken mineral curtains at the edges of the fault. Their tips never enter the combat clearance. */
    private void flowstone() {
        for (BlockPos window : FissureSkylight.DESIGN_WINDOWS) {
            blocks.put(window.above(), GLOW.defaultBlockState());
        }
        for (int z = -24; z <= 25; z += 3) {
            for (int side : new int[]{-1, 1}) {
                int x = FissureSkylight.axis(z) + side * (5 + grain(z, 6, side) % 5);
                int length = 3 + grain(x, 8, z) % 10;
                for (int u = -2; u <= 2; u++) {
                    for (int v = -1; v <= 1; v++) {
                        int bx = x + v, bz = z + u;
                        if (skylight(bx, bz) < .7) continue;
                        int top = height(bx, bz) - 1;
                        int n = grain(bx, top, bz);
                        int depth = length - 3 * Math.abs(u) - 5 * Math.abs(v) - n % 3;
                        int tip = Math.max(22, top - depth + 1);
                        for (int y = top; y >= tip; y--) {
                            BlockPos pos = new BlockPos(bx, y, bz);
                            // A fault face can extend below its roof. Never cut through a suspended coffin.
                            var state = blocks.get(pos);
                            if (state != null) {
                                if (state.is(Blocks.BASALT) || state.is(ASH) || state.is(Blocks.DEEPSLATE)) continue;
                                break;
                            }
                            Block material = y == tip && n < 9 ? Blocks.TUFF : n < 16 ? Blocks.BASALT : ASH;
                            put(bx, y, bz, material);
                        }
                    }
                }
            }
        }
    }
}
