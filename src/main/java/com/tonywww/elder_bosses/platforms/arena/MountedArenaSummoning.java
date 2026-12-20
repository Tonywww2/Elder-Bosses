package com.tonywww.elder_bosses.platforms.arena;

import com.mojang.logging.LogUtils;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.registry.ModBlocks;
import com.tonywww.elder_bosses.platforms.registry.ModEntities;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
//? if forge {
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
//?} else {
/*import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
*///?}

/** One server-side admission path for the cliff altar and the operator start command. */
public final class MountedArenaSummoning {
    private static final TagKey<Item> OFFERINGS = TagKey.create(Registries.ITEM, PlatformResourceLocation.id("putrescent_offerings"));
    private static final TicketType<ChunkPos> LOADING = TicketType.create("elder_bosses_fissure_summon",
            Comparator.comparingLong(ChunkPos::toLong), 200);
    private record Pending(ServerLevel level, BlockPos origin) {}
    private static final Set<Pending> PENDING = new HashSet<>();

    private MountedArenaSummoning() {}

    public static void register() {
        //? if forge {
        MinecraftForge.EVENT_BUS.addListener(MountedArenaSummoning::onInteract);
        //?} else {
        /*NeoForge.EVENT_BUS.addListener(MountedArenaSummoning::onInteract);
        *///?}
    }

    private static void onInteract(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()
                || !player.getMainHandItem().is(OFFERINGS)
                || !event.getLevel().getBlockState(event.getPos()).is(ModBlocks.PUTRESCENT_ALTAR.get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(summon(serverPlayer, event.getPos()), true);
        }
    }

    private static Component summon(ServerPlayer player, BlockPos altar) {
        ServerLevel level = player.serverLevel();
        var offering = player.getMainHandItem();
        if (!player.isAlive() || player.distanceToSqr(altar.getX() + .5, altar.getY() + .5, altar.getZ() + .5) > 36) {
            return message("invalid_altar");
        }
        MountedArenaSite bound = null;
        for (var site : MountedArenaPlacement.sites(level)) {
            if (!site.fissure() || !site.altar().equals(altar)) continue;
            if (bound != null) return message("invalid_altar");
            bound = site;
        }
        var natural = FissurePiece.at(level, altar);
        if (natural != null && natural.altar().equals(altar)) {
            if (bound != null) return message("invalid_altar");
            bound = natural;
        }
        if (bound == null) return message("invalid_altar");
        Component failure = start(level, bound, player);
        if (failure != null) return failure;
        if (!player.getAbilities().instabuild) {
            offering.shrink(1);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
        return message("summoned");
    }

    /** Wait for entity deserialization as well as the terrain before deciding that a saved arena is vacant. */
    static boolean ready(ServerLevel level, BoundingBox b, boolean request) {
        boolean ready = true;
        for (int x = b.minX() >> 4; x <= b.maxX() >> 4; x++) {
            for (int z = b.minZ() >> 4; z <= b.maxZ() >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) != null
                        && level.areEntitiesLoaded(ChunkPos.asLong(x, z))) continue;
                if (!request) return false;
                ChunkPos chunk = new ChunkPos(x, z);
                level.getChunkSource().addRegionTicket(LOADING, chunk, 1, chunk);
                ready = false;
            }
        }
        return ready;
    }

    static boolean occupied(ServerLevel level, MountedArenaSite site) {
        if (PENDING.contains(new Pending(level, site.origin()))) return true;
        // A displaced rider still owns its site. Include the entire defeat animation.
        AABB box = site.volume();
        for (var entity : level.getAllEntities()) {
            if (entity instanceof MountedTrialEntity rider && !rider.isRemoved()
                    && (rider.belongsTo(site) || box.intersects(rider.getBoundingBox()))) return true;
        }
        return false;
    }

    /** Returns the localized reason on refusal. addFreshEntity may be cancelled by another mod. */
    public static Component start(ServerLevel level, MountedArenaSite site) {
        return start(level, site, null);
    }

    private static Component start(ServerLevel level, MountedArenaSite site, ServerPlayer summoner) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return message("peaceful");
        if (occupied(level, site)) return message("occupied");
        // Only an unresolved saved claim needs a search for an unloaded rider across the arena.
        // A fresh summon needs the spawn and a few neighbouring footholds, not the distant entrance.
        var spawn = site.spawn();
        int margin = MountedArenaClearance.SPAWN_MARGIN;
        var required = site.fissure() && FissureProgress.get(level).hasClaim(site) ? site.bounds()
                : BoundingBox.fromCorners(spawn.offset(-margin, 0, -margin), spawn.offset(margin, 0, margin));
        if (!ready(level, required, true)) return message("not_ready");
        var clearance = new MountedArenaClearance(level);
        Pending pending = new Pending(level, site.origin());
        PENDING.add(pending);
        MountedTrialEntity rider = null;
        boolean added = false;
        try {
            rider = ModEntities.MOUNTED_TRIAL.get().create(level);
            if (rider == null) return message("spawn_failed");
            rider.bindArena(site);
            var bounds = PlatformArenaSummonSpace.check(level, rider);
            if (bounds != null) return bounds.message();
            var failure = clearance.prepare(site, rider, summoner);
            if (failure != null) return failure;
            // A previous claim was reconciled above before we can replace it.
            if (site.fissure()) FissureProgress.get(level).claim(site, rider.getUUID());
            if (!level.addFreshEntity(rider) || !rider.isAlive() || rider.isRemoved()) return message("spawn_failed");
            added = true;
            return null;
        } catch (RuntimeException e) {
            LogUtils.getLogger().error("Could not summon the Putrescent Knight at {}", site.origin(), e);
            return message("spawn_failed");
        } finally {
            clearance.finish(added);
            PENDING.remove(pending);
            if (!added && rider != null) {
                if (site.fissure()) FissureProgress.get(level).release(site, rider.getUUID());
                if (!rider.isRemoved()) rider.discard();
            }
        }
    }

    static Component message(String name, Object... args) {
        return Component.translatable("commands.elder_bosses.mounted." + name, args);
    }
}
