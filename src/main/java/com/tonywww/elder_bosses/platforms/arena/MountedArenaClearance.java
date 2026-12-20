package com.tonywww.elder_bosses.platforms.arena;

import com.mojang.logging.LogUtils;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.platforms.block.ConsortAltarBlock;
import com.tonywww.elder_bosses.platforms.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;

/** Prefer a free foothold. Only a last-resort spawn at the original anchor may edit blocks. */
final class MountedArenaClearance {
    private static final int STEP = (int) Math.ceil(MountedTrialEntity.FOOTPRINT);
    static final int SPAWN_MARGIN = STEP + (int) Math.ceil(MountedTrialEntity.FOOTPRINT / 2) + 1;
    private record Edit(BlockPos pos, BlockState before) {}
    private final ServerLevel level;
    private final List<Edit> edits = new ArrayList<>();
    private int applied;

    MountedArenaClearance(ServerLevel level) {
        this.level = level;
    }

    Component prepare(MountedArenaSite site, MountedTrialEntity rider, ServerPlayer summoner) {
        var home = site.home();
        if (rider.trySpawnAt(home)) return null;
        // Try the four sides before the corners. A missing floor, a chest or a player can stay put.
        for (int ring = 1; ring <= 2; ring++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (Math.abs(x) + Math.abs(z) == ring && rider.trySpawnAt(home.add(x * STEP, 0, z * STEP))) {
                        return null;
                    }
                }
            }
        }

        var box = rider.getBoundingBox().deflate(0.001);
        var body = Shapes.create(box);
        var context = CollisionContext.of(rider);
        for (var pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            var shape = state.getCollisionShape(level, pos, context);
            if (shape.isEmpty() || !Shapes.joinIsNotEmpty(body, shape.move(pos.getX(), pos.getY(), pos.getZ()),
                    BooleanOp.AND)) continue;
            if (state.hasBlockEntity() || level.getBlockEntity(pos) != null
                    || state.getDestroySpeed(level, pos) < 0 || state.is(BlockTags.WITHER_IMMUNE)
                    || state.getBlock() instanceof ConsortAltarBlock || state.is(ModBlocks.HALIGTREE_ALTAR.get())
                    || state.is(ModBlocks.PUTRESCENT_ALTAR.get()) || !level.getWorldBorder().isWithinBounds(pos)
                    || summoner != null && !level.mayInteract(summoner, pos)) {
                return blocked(pos);
            }
            edits.add(new Edit(pos.immutable(), state));
        }
        // Fire platform protection hooks only for actual obstructions, before changing any of them.
        for (var edit : edits) {
            if (!canClear(rider, edit.pos())) return blocked(edit.pos());
        }
        for (var edit : edits) {
            var at = edit.pos();
            if (level.getBlockState(at) != edit.before() || level.getBlockEntity(at) != null) return blocked(at);
            applied++;
            // No drops or neighbour cascades while addFreshEntity can still be cancelled.
            if (!level.setBlock(at, Blocks.AIR.defaultBlockState(), ArenaPlacementJournal.FLAGS)
                    || !level.getBlockState(at).isAir()) return blocked(at);
        }
        return !edits.isEmpty() && rider.trySpawnAt(home) ? null
                : MountedArenaSummoning.message("blocked", site.spawn().toShortString());
    }

    private boolean canClear(MountedTrialEntity rider, BlockPos pos) {
        //? if forge {
        return net.minecraftforge.common.ForgeHooks.canEntityDestroy(level, pos, rider);
        //?} else {
        /*return net.neoforged.neoforge.common.CommonHooks.canEntityDestroy(level, pos, rider);
        *///?}
    }

    private static Component blocked(BlockPos pos) {
        return MountedArenaSummoning.message("protected_block", pos.toShortString());
    }

    void finish(boolean summoned) {
        for (int i = applied - 1; i >= 0; i--) {
            var edit = edits.get(i);
            var pos = edit.pos();
            try {
                // Do not overwrite another mod's replacement during a cancelled spawn.
                if (!level.getBlockState(pos).isAir()) continue;
                if (summoned) {
                    level.blockUpdated(pos, edit.before().getBlock());
                    Blocks.AIR.defaultBlockState().updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
                } else if (!level.setBlock(pos, edit.before(), ArenaPlacementJournal.FLAGS)) {
                    LogUtils.getLogger().error("Could not restore mounted arena block at {}", pos);
                }
            } catch (RuntimeException e) {
                LogUtils.getLogger().error("Could not finish mounted arena clearance at {}", pos, e);
            }
        }
    }
}
