package com.tonywww.elder_bosses.platforms.arena;

import com.mojang.logging.LogUtils;
import com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Server-tick recovery; never runs world operations during entity NBT loading. */
public final class PlatformArenaRecovery {
    private static final TicketType<ChunkPos> LOADING = TicketType.create(
            "elder_bosses_arena_recovery", Comparator.comparingLong(ChunkPos::toLong), 200);
    private final String dimension;
    private boolean returnFailed;
    private int waitingTicks;
    private int retryTicks;

    public PlatformArenaRecovery(String dimension) {
        this.dimension = dimension;
    }

    public String dimension() { return dimension; }

    public void tick(PromisedConsortEntity boss) {
        if (retryTicks > 0) { retryTicks--; return; }
        var source = (ServerLevel) boss.level();
        var binding = boss.arenaBinding().orElseThrow();
        ServerLevel destination = destination(source);
        try {
            if (!returnFailed) {
                if (destination != null && destination != source) {
                    var spawn = binding.anchor("boss_spawn");
                    if (!chunksReady(destination, new BoundingBox(spawn.getX() - 8, spawn.getY(), spawn.getZ() - 8,
                            spawn.getX() + 8, spawn.getY(), spawn.getZ() + 8))) {
                        if (++waitingTicks < 100) return;
                    } else if (returnToArena(boss, source, destination, binding)) {
                        return;
                    }
                }
                returnFailed = true;
                LogUtils.getLogger().warn("Consort {} cannot return to arena dimension {}; creating logical arena at {} in {}",
                        boss.getUUID(), dimension, boss.blockPosition(), source.dimension().location());
            }
        } catch (RuntimeException exception) {
            returnFailed = true;
            LogUtils.getLogger().warn("Consort arena transfer failed; using local recovery for {}", boss.getUUID(), exception);
        }
        try {
            var replacement = PromisedConsortArenaBinding.logical(boss.position(), boss.getYRot());
            // Logical arenas live with their boss; only the abandoned physical arena has a lease.
            if (!binding.logicalOnly()) {
                PlatformArenaSavedData.get(source).release(binding.origin(), boss.getUUID());
                if (destination != null && destination != source && destination.getEntity(boss.getUUID()) == null) {
                    PlatformArenaSavedData.get(destination).release(binding.origin(), boss.getUUID());
                }
            }
            boss.completeArenaRecovery(replacement);
            LogUtils.getLogger().info("Recovered consort {} in a logical arena at {} in {}",
                    boss.getUUID(), replacement.origin(), source.dimension().location());
        } catch (Exception exception) {
            // Retain the intended dimension while retrying failed saved-data cleanup.
            retryTicks = 600;
            LogUtils.getLogger().warn("Consort {} logical arena recovery deferred; will retry in 30 seconds", boss.getUUID(), exception);
        }
    }

    private ServerLevel destination(ServerLevel source) {
        try {
            return source.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, PlatformResourceLocation.parse(dimension)));
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static boolean returnToArena(PromisedConsortEntity boss, ServerLevel source, ServerLevel destination,
                                         PromisedConsortArenaBinding binding) {
        if (destination.getEntity(boss.getUUID()) != null || !spawnClear(destination, boss, binding)) return false;
        var instances = binding.logicalOnly() ? null : PlatformArenaSavedData.get(destination);
        var occupant = instances == null ? null : instances.occupant(binding.origin());
        if (occupant != null && !occupant.equals(boss.getUUID())) return false;
        // Honor travel vetoes, but use no portals, coordinate scaling or End spawn platform.
        //? if forge {
        if (!net.minecraftforge.common.ForgeHooks.onTravelToDimension(boss, destination.dimension())) return false;
        //?} else {
        /*if (!net.neoforged.neoforge.common.CommonHooks.onTravelToDimension(boss, destination.dimension())) return false;
        *///?}
        var moved = (PromisedConsortEntity) boss.getType().create(destination);
        if (moved == null) return false;
        boolean claimed = false;
        boolean added = false;
        try {
            moved.restoreFrom(boss); // Preserves UUID/name; the saved dimension already matches here.
            if (instances != null) {
                if (!instances.claim(binding, moved.getUUID())) return false;
                claimed = true;
            }
            added = destination.addFreshEntity(moved) && !moved.isRemoved();
            if (!added) return false;
        } finally {
            if (!added) {
                // Do not invoke the subclass removal hook: it could release an existing lease.
                moved.setRemoved(Entity.RemovalReason.DISCARDED);
                if (claimed && occupant == null) instances.release(binding.origin(), moved.getUUID());
                else if (claimed) instances.claim(binding, boss.getUUID());
            }
        }
        // Commit only after the destination accepted the entity (including mod event hooks).
        if (!binding.logicalOnly()) PlatformArenaSavedData.get(source).release(binding.origin(), boss.getUUID());
        boss.remove(Entity.RemovalReason.CHANGED_DIMENSION);
        LogUtils.getLogger().info("Returned consort {} to its arena in {}", moved.getUUID(), destination.dimension().location());
        return true;
    }

    static boolean chunksReady(ServerLevel level, BoundingBox bounds) {
        boolean ready = true;
        for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
            for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                var chunk = new ChunkPos(x, z);
                level.getChunkSource().addRegionTicket(LOADING, chunk, 1, chunk);
                if (level.getChunkSource().getChunkNow(x, z) == null || !level.areEntitiesLoaded(chunk.toLong())) ready = false;
            }
        }
        return ready;
    }

    static boolean spawnClear(ServerLevel level, PromisedConsortEntity boss, PromisedConsortArenaBinding binding) {
        Vec3 spawn = binding.dormantPosition();
        var box = boss.getBoundingBox().move(spawn.subtract(boss.position()));
        BlockPos floor = binding.anchor("boss_spawn").below();
        return box.minY >= level.getMinBuildHeight() && box.maxY < level.getMaxBuildHeight()
                && level.getWorldBorder().isWithinBounds(box) && level.noCollision(boss, box)
                && !level.containsAnyLiquid(box) && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }
}
