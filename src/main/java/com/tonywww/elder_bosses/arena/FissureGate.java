package com.tonywww.elder_bosses.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Only the seal inside the north arch dissolves when the knight falls. */
public final class FissureGate {
    private static final int Z = -34;
    public static final List<BlockPos> SEAL = seal();

    private FissureGate() {}

    private static int crown(int x) {
        return 5 - Math.abs(x) / 2;
    }

    private static List<BlockPos> seal() {
        List<BlockPos> positions = new ArrayList<>();
        for (int u = -2; u <= 2; u++) {
            for (int x = MountedArenaLayout.first(u); x <= -MountedArenaLayout.first(-u); x++) {
                for (int y = 0; y < MountedScale.blocks(crown(u)); y++) {
                    positions.add(new BlockPos(x, y, MountedScale.blocks(Z)));
                }
            }
        }
        return List.copyOf(positions);
    }

    static void build(Map<BlockPos, BlockState> blocks) {
        // The last few stones of the dry causeway sit flush with the shore, beyond the attack disk.
        for (int z = Z; z <= -31; z++) {
            for (int x = -2; x <= 2; x++) {
                int edge = Math.abs(x);
                Block path = edge == 2 ? Blocks.POLISHED_BASALT : edge == 1 ? Blocks.TUFF :
                        z % 2 == 0 ? Blocks.CALCITE : Blocks.POLISHED_ANDESITE;
                blocks.put(new BlockPos(x, -1, z), path.defaultBlockState());
            }
        }
        for (int x = -14; x <= 14; x++) {
            int d = Math.abs(x);
            int top = d <= 3 ? crown(x) + 2 : 6 + Math.floorMod(3*x + 1, 4);
            for (int y = 0; y <= top; y++) {
                if (d < 3 && y < crown(x)) continue;
                Block material;
                if (d == 3 || d < 3 && y == crown(x)) material = Blocks.CALCITE;
                else if (d == 4 || y == top) material = Blocks.MUDDY_MANGROVE_ROOTS;
                else material = (d + y) % 4 == 0 ? Blocks.TUFF : Blocks.POLISHED_BASALT;
                blocks.put(new BlockPos(x, y, Z), material.defaultBlockState());
            }
            if (d == 3 || d == 5) {
                for (int y = 0; y < 6; y++) {
                    Block block = y == 4 ? Blocks.PEARLESCENT_FROGLIGHT :
                            y == 3 || y == 5 ? Blocks.AMETHYST_BLOCK : Blocks.BONE_BLOCK;
                    blocks.put(new BlockPos(x, y, Z + 1), block.defaultBlockState());
                }
            }
        }
        for (int side : new int[]{-14, 14}) {
            for (int z = -41; z < Z; z++) {
                for (int y = 0; y < 7; y++) {
                    blocks.put(new BlockPos(side, y, z), Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState());
                }
            }
        }
        // A split stone calyx echoes the relief over the entrance. Preserve the complete five-wide opening.
        for (int sign : new int[]{-1, 1}) {
            for (int i = 0; i < 5; i++) {
                int x = sign * (i + 1), y = 6 + i / 2;
                blocks.put(new BlockPos(x, y, Z + 1), Blocks.CALCITE.defaultBlockState());
                blocks.put(new BlockPos(x, y + 1, Z), Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState());
                blocks.put(new BlockPos(x, y + 1, Z + 1),
                        (i == 4 ? Blocks.AMETHYST_BLOCK : Blocks.PURPLE_STAINED_GLASS).defaultBlockState());
            }
        }
        blocks.put(new BlockPos(0, 6, Z), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        blocks.put(new BlockPos(0, 6, Z + 1), Blocks.MAGENTA_STAINED_GLASS.defaultBlockState());
    }
}
