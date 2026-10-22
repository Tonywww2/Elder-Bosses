package com.tonywww.elder_bosses.platforms.arena;

import com.mojang.logging.LogUtils;
import com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.block.ConsortAltarBlock;
import com.tonywww.elder_bosses.platforms.registry.ModEntities;
import java.util.LinkedHashSet;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.ChunkPos;
//? if forge {
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
//?} else {
/*import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
*///?}

public final class PlatformArenaSummoning {
    private static final TagKey<Item> OFFERINGS = TagKey.create(Registries.ITEM, PlatformResourceLocation.id("consort_offerings"));
    private static final TicketType<ChunkPos> SUMMON_LOADING = TicketType.create(
            "elder_bosses_consort_summon", Comparator.comparingLong(ChunkPos::toLong), 200);

    private PlatformArenaSummoning() {
    }

    public static void register() {
        //? if forge {
        MinecraftForge.EVENT_BUS.addListener(PlatformArenaSummoning::onInteract);
        //?} else {
        /*NeoForge.EVENT_BUS.addListener(PlatformArenaSummoning::onInteract);
        *///?}
    }

    private static void onInteract(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()
                || !player.getMainHandItem().is(OFFERINGS)
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof ConsortAltarBlock)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (player instanceof ServerPlayer serverPlayer) summon(serverPlayer, event.getPos());
    }

    private static void summon(ServerPlayer player, BlockPos altar) {
        ServerLevel level = player.serverLevel();
        ItemStack offering = player.getMainHandItem();
        if (!player.isAlive() || player.isSpectator() || !player.isShiftKeyDown() || !offering.is(OFFERINGS)) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            message(player, "peaceful");
            return;
        }
        PromisedConsortEntity boss = null;
        PromisedConsortArenaBinding binding = null;
        boolean added = false;
        try {
            var instances = PlatformArenaSavedData.get(level);
            var start = findStart(level, altar);
            binding = start == null ? null : binding(start, altar);
            if (binding == null) {
                message(player, "invalid");
                return;
            }
            var occupant = instances.occupant(binding.origin());
            if (occupant != null && level.getEntity(occupant) != null) {
                message(player, "occupied");
                return;
            }
            var bounds = start.getBoundingBox();
            boolean ready = true;
            for (int chunkX = bounds.minX() >> 4; chunkX <= bounds.maxX() >> 4; chunkX++) {
                for (int chunkZ = bounds.minZ() >> 4; chunkZ <= bounds.maxZ() >> 4; chunkZ++) {
                    if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null
                            || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ))) {
                        // The expanded far edge can lie beyond the altar's view distance.
                        // Keep the full entity-load check before reconciling a saved boss lease.
                        var chunk = new ChunkPos(chunkX, chunkZ);
                        level.getChunkSource().addRegionTicket(SUMMON_LOADING, chunk, 1, chunk);
                        ready = false;
                    }
                }
            }
            if (!ready) {
                message(player, "not_ready");
                return;
            }
            // Loading can reject an entity's NBT without invoking its remove()
            // hook. The persistent arena lease must not survive a missing boss.
            // Also recover a live bound boss whose lease was lost; health zero
            // still counts until its defeat sequence actually removes it.
            java.util.UUID presentBoss = null;
            BlockPos arenaOrigin = binding.origin();
            for (var entity : level.getAllEntities()) {
                if (entity instanceof PromisedConsortEntity consort && !consort.isRemoved()
                        && !consort.isRecoveringArena()
                        && consort.arenaBinding().map(b -> !b.logicalOnly() && b.origin().equals(arenaOrigin)).orElse(false)) {
                    presentBoss = consort.getUUID();
                    break;
                }
            }
            if (instances.reconcileLoaded(binding, presentBoss)) {
                message(player, "occupied");
                return;
            }
            boss = ModEntities.PROMISED_CONSORT.get().create(level);
            if (boss == null) {
                message(player, "failed");
                return;
            }
            boss.bindArena(binding);
            var obstruction = PlatformArenaSummonSpace.check(level, boss);
            if (obstruction != null) {
                player.displayClientMessage(obstruction.message(), true);
                LogUtils.getLogger().info("Consort summon blocked at altar {}: {}", altar, obstruction);
                return;
            }
            if (!instances.claim(binding, boss.getUUID())) {
                message(player, "occupied");
                return;
            }
            if (!level.addFreshEntity(boss) || boss.isRemoved()) {
                message(player, "failed");
                return;
            }
            added = true;
            if (!player.getAbilities().instabuild) offering.shrink(1);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            message(player, "summoned");
            LogUtils.getLogger().info("Consort arena summoned boss {} at {} in {}", boss.getUUID(), binding.origin(), level.dimension().location());
        } catch (RuntimeException exception) {
            LogUtils.getLogger().error("Consort altar summon failed at {}", altar, exception);
            message(player, "failed");
        } finally {
            if (!added && boss != null) {
                if (binding != null) PlatformArenaSavedData.get(level).release(binding.origin(), boss.getUUID());
                boss.discard();
            }
        }
    }

    private static StructureStart findStart(ServerLevel level, BlockPos altar) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(PlatformResourceLocation.id("promised_consort_arena"));
        if (!(structure instanceof PlatformArenaStructure)) return null;
        var chunk = level.getChunkSource().getChunkNow(altar.getX() >> 4, altar.getZ() >> 4);
        if (chunk == null) return null;
        var starts = new LinkedHashSet<StructureStart>();
        var local = chunk.getStartForStructure(structure);
        if (local != null && local.isValid()) starts.add(local);
        for (long reference : chunk.getReferencesForStructure(structure)) {
            var position = new net.minecraft.world.level.ChunkPos(reference);
            var originChunk = level.getChunkSource().getChunkNow(position.x, position.z);
            if (originChunk == null) continue;
            var start = originChunk.getStartForStructure(structure);
            if (start != null && start.isValid()) starts.add(start);
        }
        StructureStart found = null;
        for (var start : starts) {
            if (binding(start, altar) == null) continue;
            if (found != null) return null;
            found = start;
        }
        return found;
    }

    private static PromisedConsortArenaBinding binding(StructureStart start, BlockPos altar) {
        PromisedConsortArenaBinding binding = null;
        for (var piece : start.getPieces()) {
            if (!(piece instanceof PlatformArenaPiece arena)) return null;
            var candidate = new PromisedConsortArenaBinding(arena.arenaMetadata());
            if (!candidate.anchor("summon_altar").equals(altar)) return null;
            if (binding != null && !binding.save().equals(candidate.save())) return null;
            binding = candidate;
        }
        return binding;
    }

    private static void message(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("block.elder_bosses.consort_altar." + key), true);
    }
}
