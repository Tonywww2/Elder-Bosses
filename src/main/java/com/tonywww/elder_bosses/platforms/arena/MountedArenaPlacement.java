package com.tonywww.elder_bosses.platforms.arena;

import com.mojang.logging.LogUtils;
import com.tonywww.elder_bosses.arena.FissureVolume;
import com.tonywww.elder_bosses.arena.MountedArenaLayout;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.platforms.registry.ModBlocks;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;

/** Operator-built courts. Keep an undo snapshot for all authored states and cleared plants. */
public final class MountedArenaPlacement {
    private static final Map<ServerLevel, List<MountedArenaSite>> SITES = new WeakHashMap<>();
    private MountedArenaPlacement() {}

    public static void build(ServerLevel level, MountedArenaSite site) throws IOException {
        var bounds = site.bounds();
        if (site.fissure()) ArenaPlacementJournal.checkBounds(level, bounds);
        else ArenaPlacementJournal.checkSpace(level, bounds);
        Path file = journal(level, site.origin());
        if (Files.exists(file)) throw new IOException("An arena record already exists at this center");
        var writes = new LinkedHashMap<BlockPos, BlockState>();
        if (site.fissure()) {
            planFissure(level, site, writes);
            checkFissureOccupants(level, site, writes);
        } else {
            planCourt(level, site, writes);
        }
        Files.createDirectories(file.getParent());
        var data = ArenaPlacementJournal.snapshot(level, site.origin(), bounds, writes);
        data.putString("Rotation", site.rotation().name());
        data.putBoolean("Fissure", site.fissure());
        ArenaPlacementJournal.place(level, file, data, writes, () -> {
            for (var block : writes.entrySet()) {
                if (!level.setBlock(block.getKey(), block.getValue(), ArenaPlacementJournal.FLAGS)) {
                    throw new IOException("Could not place block at " + block.getKey().toShortString());
                }
            }
        });
        SITES.remove(level);
    }

    private static void checkFissureOccupants(ServerLevel level, MountedArenaSite site, Map<BlockPos, BlockState> writes)
            throws IOException {
        // Most of the bounding box is empty. Only a block write intersecting a body can bury it.
        var volume = site.volume();
        for (var entity : level.getEntities(null, volume)) {
            var box = entity.getBoundingBox().intersect(volume);
            var min = BlockPos.containing(box.minX, box.minY, box.minZ);
            var max = BlockPos.containing(Math.nextDown(box.maxX), Math.nextDown(box.maxY), Math.nextDown(box.maxZ));
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                if (writes.containsKey(pos)) {
                    throw new IOException("Move the entity clear of the fissure block at " + pos.toShortString());
                }
            }
        }
    }

    private static void planFissure(ServerLevel level, MountedArenaSite site, Map<BlockPos, BlockState> writes)
            throws IOException {
        var volume = new FissureVolume(ModBlocks.PUTRESCENT_ALTAR.get().defaultBlockState(),
                ModBlocks.FISSURE_SEAL.get().defaultBlockState(), ModBlocks.DEEP_PURPLE_BLOOM.get().defaultBlockState(), false);
        var bounds = site.bounds();
        var pos = new BlockPos.MutableBlockPos();
        // Use the actual shell and hollow interior. Outside terrain in the
        // rectangular reservation stays untouched, including above the vault.
        for (int z = -FissureVolume.EDGE; z <= FissureVolume.END; z++) {
            for (int x = -FissureVolume.EDGE; x <= FissureVolume.EDGE; x++) {
                var column = site.world(new BlockPos(x, 0, z));
                for (int y = FissureVolume.BOTTOM; y <= FissureVolume.TOP; y++) {
                    var state = volume.get(x, y, z);
                    if (state == null) continue;
                    pos.set(column.getX(), column.getY() + y, column.getZ());
                    if (!bounds.isInside(pos)) throw new IOException("Arena layout exceeds its reserved space");
                    var current = level.getBlockState(pos);
                    if (current.isAir() && state.isAir()) continue;
                    var target = state.rotate(site.rotation());
                    if (current == target) continue;
                    if (!current.isAir() && (!current.canBeReplaced() || current.hasBlockEntity()
                            || current.is(BlockTags.WITHER_IMMUNE) || current.getDestroySpeed(level, pos) < 0)) {
                        throw new IOException("Protected or solid block in the fissure at " + pos.toShortString());
                    }
                    if (writes.size() >= ArenaPlacementJournal.MAX_WRITES) {
                        throw new IOException("Too many changes for the arena recovery journal");
                    }
                    writes.put(pos.immutable(), target);
                }
            }
        }
    }

    private static void planCourt(ServerLevel level, MountedArenaSite site, Map<BlockPos, BlockState> writes)
            throws IOException {
        var bounds = site.bounds();
        // Also reserve the empty fighting volume. A floating platform must not enclose existing builds.
        for (int cx = SectionPos.blockToSectionCoord(bounds.minX()); cx <= SectionPos.blockToSectionCoord(bounds.maxX()); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(bounds.minZ()); cz <= SectionPos.blockToSectionCoord(bounds.maxZ()); cz++) {
                var chunk = level.getChunk(cx, cz);
                if (chunk.isYSpaceEmpty(bounds.minY(), bounds.maxY())) continue;
                var area = chunk.getPos();
                for (BlockPos pos : BlockPos.betweenClosed(
                        Math.max(area.getMinBlockX(), bounds.minX()), bounds.minY(), Math.max(area.getMinBlockZ(), bounds.minZ()),
                        Math.min(area.getMaxBlockX(), bounds.maxX()), bounds.maxY(), Math.min(area.getMaxBlockZ(), bounds.maxZ()))) {
                    var existing = chunk.getBlockState(pos);
                    if (!existing.isAir() || existing.hasBlockEntity() || !existing.getFluidState().isEmpty()) {
                        throw new IOException("The arena needs empty space. Obstruction at " + pos.toShortString());
                    }
                }
            }
        }
        var layout = MountedArenaLayout.build();
        for (var entry : layout.entrySet()) {
            BlockPos pos = site.world(entry.getKey());
            if (!bounds.isInside(pos)) throw new IOException("Arena layout exceeds its reserved space");
            writes.put(pos, entry.getValue().rotate(site.rotation()));
        }
    }

    public static MountedArenaSite find(ServerLevel level, BlockPos origin) throws IOException {
        Path file = journal(level, origin);
        if (!Files.isRegularFile(file)) throw new IOException("No mounted arena at " + origin.toShortString());
        var site = read(file);
        if (!site.origin().equals(origin)) throw new IOException("Invalid arena center");
        return site;
    }

    private static MountedArenaSite read(Path file) throws IOException {
        var data = ArenaPlacementJournal.read(file);
        if (!data.contains("Origin", Tag.TAG_LONG)) throw new IOException("Missing arena center");
        var site = new MountedArenaSite(BlockPos.of(data.getLong("Origin")),
                Rotation.valueOf(data.getString("Rotation")), data.getBoolean("Fissure"));
        if (!site.bounds().equals(ArenaPlacementJournal.box(data))) throw new IOException("Invalid arena bounds");
        return site;
    }

    /** Cache just the anchors. A natural spawn attempt should never decode the block journal again. */
    static List<MountedArenaSite> sites(ServerLevel level) {
        return SITES.computeIfAbsent(level, ignored -> {
            Path folder = directory(level);
            if (!Files.isDirectory(folder)) return List.of();
            var found = new ArrayList<MountedArenaSite>();
            try (var files = Files.list(folder)) {
                for (var file : files.filter(p -> p.getFileName().toString().endsWith(".nbt")).toList()) {
                    try {
                        var site = read(file);
                        if (file.equals(journal(level, site.origin()))) found.add(site);
                    } catch (IOException | IllegalArgumentException e) {
                        LogUtils.getLogger().warn("Could not read mounted arena {}", file, e);
                    }
                }
            } catch (IOException e) {
                LogUtils.getLogger().warn("Could not list mounted arenas in {}", folder, e);
            }
            return List.copyOf(found);
        });
    }

    /** Recovery uses the recorded footprint even if a new arena would now occupy more chunks. */
    public static void undo(ServerLevel level, BlockPos origin, boolean fissure) throws IOException {
        Path file = journal(level, origin);
        if (!Files.isRegularFile(file)) throw new IOException("No mounted arena at " + origin.toShortString());
        var data = ArenaPlacementJournal.read(file);
        var bounds = ArenaPlacementJournal.box(data);
        if (!data.contains("Origin", Tag.TAG_LONG) || data.getLong("Origin") != origin.asLong()
                || data.getBoolean("Fissure") != fissure || !bounds.isInside(origin)) throw new IOException("Wrong arena");
        var site = new MountedArenaSite(origin, Rotation.valueOf(data.getString("Rotation")), fissure);
        if (!MountedArenaSummoning.ready(level, bounds, false) || MountedArenaSummoning.occupied(level, site)) {
            throw new IOException("Load the arena and dismiss its knight before restoring the site");
        }
        ArenaPlacementJournal.undo(level, file);
        if (site.fissure()) FissureProgress.get(level).forget(site);
        SITES.remove(level);
    }

    public static void checkLoaded(ServerLevel level, MountedArenaSite site) throws IOException {
        ArenaPlacementJournal.checkBounds(level, site.bounds());
    }

    private static Path directory(ServerLevel level) {
        var dimension = level.dimension().location();
        return level.getServer().getWorldPath(LevelResource.ROOT).resolve("elder_bosses_mounted_backups")
                .resolve(dimension.getNamespace()).resolve(dimension.getPath());
    }

    private static Path journal(ServerLevel level, BlockPos origin) {
        return directory(level).resolve(origin.getX() + "_" + origin.getY() + "_" + origin.getZ() + ".nbt");
    }
}
