package com.tonywww.elder_bosses.arena;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The flat shore and the cliff share a single bottom-up placement plan. */
public final class FissureArenaLayout {
    private FissureArenaLayout() {}

    public static Map<BlockPos, BlockState> build(BlockState altar, BlockState seal, BlockState bloom) {
        var result = new TreeMap<BlockPos, BlockState>(MountedArenaLayout.BOTTOM_UP);
        place(altar, seal, bloom, (x, y, z, state) -> result.put(new BlockPos(x,y,z), state));
        return Collections.unmodifiableMap(result);
    }

    /** Natural generation writes directly to the column index, without a second full-size map. */
    static void place(BlockState altar, BlockState seal, BlockState bloom, MountedArenaLayout.Cells target) {
        var blocks = new TreeMap<BlockPos, BlockState>(MountedArenaLayout.BOTTOM_UP);
        FissureHall.build(blocks);
        FissureGarden.build(blocks, bloom);
        FissureGate.build(blocks);
        FissureEntry.build(blocks);
        if (blocks.remove(MountedArenaSite.SHRINE) == null) {
            throw new IllegalStateException("Missing fissure altar pedestal");
        }
        blocks.forEach((pos, state) -> {
            // Keep each nectar light unique. Leave its player-facing pollen vent open.
            if (state == bloom) {
                var light = MountedArenaSite.scaled(pos);
                MountedArenaLayout.expand(pos, Blocks.AMETHYST_BLOCK.defaultBlockState(), FissureVolume.TOP, (x, y, z, fill) -> {
                    if (x != light.getX() || y != light.getY() || z < light.getZ()) target.set(x, y, z, fill);
                });
                target.set(light.getX(), light.getY(), light.getZ(), bloom);
            } else {
                MountedArenaLayout.expand(pos, state, FissureVolume.TOP, target);
            }
        });
        var shrine = MountedArenaSite.ALTAR;
        target.set(shrine.getX(), shrine.getY(), shrine.getZ(), altar);
        for (var pos : FissureGate.SEAL) target.set(pos.getX(), pos.getY(), pos.getZ(), seal);
        for (var pane : FissureSkylight.WINDOWS) {
            target.set(pane.getX(), pane.getY() + 1, pane.getZ(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        }
    }
}
