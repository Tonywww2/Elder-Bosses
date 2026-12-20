package com.tonywww.elder_bosses.platforms.arena;

import com.tonywww.elder_bosses.arena.FissureGate;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.arena.MountedScale;
import com.tonywww.elder_bosses.platforms.registry.ModBlocks;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.saveddata.SavedData;
//? if neoforge {
/*import net.minecraft.core.HolderLookup;
*///?}

/** Dimension-local ownership. A completed encounter cannot spend the next rider's claim. */
public final class FissureProgress extends SavedData {
    private static final String NAME = "elder_bosses_fissures";
    private final Map<MountedArenaSite, UUID> active = new HashMap<>();
    private final Set<MountedArenaSite> opened = new HashSet<>();
    private final Set<MountedArenaSite> pending = new HashSet<>();

    public static FissureProgress get(ServerLevel level) {
        //? if forge {
        return level.getDataStorage().computeIfAbsent(FissureProgress::load, FissureProgress::new, NAME);
        //?} else {
        /*return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(FissureProgress::new,
                (tag, registries) -> load(tag), null), NAME);
        *///?}
    }

    boolean hasClaim(MountedArenaSite site) {
        return active.containsKey(site);
    }

    void claim(MountedArenaSite site, UUID rider) {
        active.put(site, rider);
        setDirty();
    }

    public void release(MountedArenaSite site, UUID rider) {
        if (active.remove(site, rider)) setDirty();
    }

    void forget(MountedArenaSite site) {
        active.remove(site);
        opened.remove(site);
        pending.remove(site);
        setDirty();
    }

    public boolean complete(ServerLevel level, MountedArenaSite site, UUID rider) {
        if (!active.remove(site, rider)) return false;
        setDirty();
        if (opened.add(site) && !openGate(level, site)) pending.add(site);
        return true;
    }

    /** Retry just unfinished gates. Never generate a distant chunk on behalf of a dying rider. */
    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 20 != 0) return;
        var data = get(level);
        if (!data.pending.isEmpty() && data.pending.removeIf(site -> openGate(level, site))) data.setDirty();
    }

    private static boolean openGate(ServerLevel level, MountedArenaSite site) {
        for (var local : FissureGate.SEAL) {
            BlockPos pos = site.world(local);
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return false;
        }
        boolean changed = false;
        for (var local : FissureGate.SEAL) {
            BlockPos pos = site.world(local);
            if (!level.getBlockState(pos).is(ModBlocks.FISSURE_SEAL.get())) continue;
            if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)) return false;
            changed = true;
        }
        if (changed) {
            int doorZ = FissureGate.SEAL.get(0).getZ();
            int doorY = MountedScale.blocks(2);
            BlockPos door = site.world(new BlockPos(0, doorY, doorZ));
            level.playSound(null, door, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 3.6F * MountedScale.SCALE, .74F);
            for (int x = -MountedScale.blocks(2); x <= MountedScale.blocks(2); x++) {
                BlockPos pos = site.world(new BlockPos(x, doorY, doorZ));
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + .5, pos.getY(), pos.getZ() + .5,
                        10, .26, MountedScale.distance(1.25), .26, .025);
            }
            // Only the first real opening leaves a trail. Particle positions need no additional chunk loads.
            for (int i = 0; i <= MountedScale.blocks(8); i++) {
                BlockPos pos = site.world(new BlockPos(i % 3 - 1, 0, MountedScale.blocks(-19) - 2 * i));
                level.sendParticles(ParticleTypes.CHERRY_LEAVES, pos.getX() + .5, pos.getY() + 1.6 + i * .24,
                        pos.getZ() + .5, 3, .34, .26, .4, .02);
            }
        }
        return true;
    }

    static FissureProgress load(CompoundTag tag) {
        var progress = new FissureProgress();
        for (var item : tag.getList("Sites", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag) item;
            if (saved.getInt("ArenaRadius") != MountedArenaSite.RADIUS) continue;
            var site = new MountedArenaSite(BlockPos.of(saved.getLong("Origin")),
                    Rotation.valueOf(saved.getString("Rotation")), true);
            if (saved.hasUUID("Rider")) progress.active.put(site, saved.getUUID("Rider"));
            if (saved.getBoolean("Opened")) progress.opened.add(site);
            if (saved.getBoolean("Pending")) progress.pending.add(site);
        }
        return progress;
    }

    //? if forge {
    @Override
    public CompoundTag save(CompoundTag tag) {
    //?} else {
    /*@Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
    *///?}
        Set<MountedArenaSite> sites = new HashSet<>(opened);
        sites.addAll(active.keySet());
        ListTag entries = new ListTag();
        for (var site : sites) {
            var saved = new CompoundTag();
            saved.putLong("Origin", site.origin().asLong());
            saved.putInt("ArenaRadius", MountedArenaSite.RADIUS);
            saved.putString("Rotation", site.rotation().name());
            if (active.containsKey(site)) saved.putUUID("Rider", active.get(site));
            saved.putBoolean("Opened", opened.contains(site));
            saved.putBoolean("Pending", pending.contains(site));
            entries.add(saved);
        }
        tag.put("Sites", entries);
        return tag;
    }
}
