package com.tonywww.elder_bosses.platforms.arena;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import com.mojang.logging.LogUtils;
import com.tonywww.elder_bosses.arena.MaleniaArenaBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.LevelResource;

/** Operator placement of fixed templates with a durable, dimension-local undo journal. */
public final class PlatformMaleniaArenaPlacement {
    private static final Map<ServerLevel, List<MaleniaArenaBinding>> MANUAL_BINDINGS = new WeakHashMap<>();
    private PlatformMaleniaArenaPlacement() {}

    public static CompoundTag build(ServerLevel level, BlockPos origin, Rotation rotation) throws IOException {
        var loaded = PlatformMaleniaArenaTemplates.load(level.getServer().getResourceManager(),
                level.registryAccess().registryOrThrow(Registries.BLOCK));
        BoundingBox bounds = null;
        for (var part : loaded.layout().parts()) {
            var box = loaded.templates().get(part.name()).getBoundingBox(settings(rotation), part.placementOrigin(origin, rotation));
            if (bounds == null) bounds = box;
            else bounds.encapsulate(box);
        }
        if (bounds == null) throw new IOException("Missing arena parts");
        ArenaPlacementJournal.checkSpace(level, bounds);
        Path directory = directory(level);
        Files.createDirectories(directory);
        try (var files = Files.list(directory)) {
            for (Path path : files.filter(p -> p.getFileName().toString().endsWith(".nbt")).toList()) {
                if (ArenaPlacementJournal.box(ArenaPlacementJournal.read(path)).intersects(bounds)) throw new IOException("Arena overlaps a recorded Malenia chamber");
            }
        }
        // Record exactly the validated templates' writes, including explicit air.
        Map<BlockPos, BlockState> writes = new LinkedHashMap<>();
        for (var entry : loaded.composition().entrySet()) {
            BlockPos world = origin.offset(entry.getKey().rotate(rotation));
            BlockState before = level.getBlockState(world);
            if (before.hasBlockEntity() || before.getDestroySpeed(level, world) < 0 || !before.getFluidState().isEmpty()) {
                throw new IOException("Container, unbreakable block or fluid at " + world.toShortString());
            }
            writes.put(world, entry.getValue().rotate(rotation));
        }
        CompoundTag journal = ArenaPlacementJournal.snapshot(level, origin, bounds, writes);
        journal.put("Metadata", loaded.layout().instanceMetadata(origin, rotation, loaded.hashes().get("root")));
        Path file = file(level, origin);
        MANUAL_BINDINGS.remove(level);
        ArenaPlacementJournal.place(level, file, journal, writes, () -> {
            for (var part : loaded.layout().parts()) {
                BlockPos position = part.placementOrigin(origin, rotation);
                if (!loaded.templates().get(part.name()).placeInWorld(level, position, position, settings(rotation), level.random, ArenaPlacementJournal.FLAGS)) {
                    throw new IOException("Template placement failed: " + part.name());
                }
            }
        });
        return journal.getCompound("Metadata");
    }

    public static void undo(ServerLevel level, BlockPos origin) throws IOException {
        if (PlatformMaleniaArenaSavedData.get(level).occupied(origin)) {
            throw new IOException("Dismiss or defeat the bound Malenia before undoing this arena");
        }
        ArenaPlacementJournal.undo(level, file(level, origin));
        MANUAL_BINDINGS.remove(level);
    }

    /** Read journals once per loaded level, rather than doing disk I/O on each spawn attempt. */
    public static List<MaleniaArenaBinding> manualBindings(ServerLevel level) {
        return MANUAL_BINDINGS.computeIfAbsent(level, ignored -> {
            var bindings = new ArrayList<MaleniaArenaBinding>();
            Path directory = directory(level);
            if (!Files.isDirectory(directory)) return List.of();
            try (var files = Files.list(directory)) {
                for (Path path : files.filter(p -> p.getFileName().toString().endsWith(".nbt")).toList()) {
                    try {
                        bindings.add(new MaleniaArenaBinding(ArenaPlacementJournal.read(path).getCompound("Metadata")));
                    } catch (IOException | IllegalArgumentException exception) {
                        LogUtils.getLogger().warn("Cannot read manual Malenia arena binding {}", path, exception);
                    }
                }
            } catch (IOException exception) {
                LogUtils.getLogger().warn("Cannot list manual Malenia arenas in {}", directory, exception);
            }
            return List.copyOf(bindings);
        });
    }

    public static BlockPos anchor(ServerLevel level, BlockPos origin, String name) throws IOException {
        CompoundTag metadata = ArenaPlacementJournal.read(file(level, origin)).getCompound("Metadata");
        var anchors = metadata.getCompound("Anchors");
        if (!anchors.contains(name, Tag.TAG_LONG)) throw new IOException("Missing arena anchor: " + name);
        return origin.offset(BlockPos.of(anchors.getLong(name)).rotate(Rotation.valueOf(metadata.getString("Rotation"))));
    }

    public static com.tonywww.elder_bosses.arena.MaleniaArenaBinding bindingAt(ServerLevel level, BlockPos altar) throws IOException {
        Path directory = directory(level);
        if (!Files.isDirectory(directory)) return null;
        com.tonywww.elder_bosses.arena.MaleniaArenaBinding found = null;
        try (var files = Files.list(directory)) {
            for (Path path : files.filter(p -> p.getFileName().toString().endsWith(".nbt")).toList()) {
                var journal = ArenaPlacementJournal.read(path);
                if (!ArenaPlacementJournal.box(journal).isInside(altar)) continue;
                var candidate = new com.tonywww.elder_bosses.arena.MaleniaArenaBinding(journal.getCompound("Metadata"));
                if (!candidate.altar().equals(altar)) continue;
                if (found != null) throw new IOException("Ambiguous Malenia arena at altar");
                found = candidate;
            }
        }
        return found;
    }

    private static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setIgnoreEntities(true).setKnownShape(true)
                .addProcessor(new BlockIgnoreProcessor(List.of(Blocks.STRUCTURE_BLOCK, Blocks.STRUCTURE_VOID)));
    }

    private static Path directory(ServerLevel level) {
        var dimension = level.dimension().location();
        return level.getServer().getWorldPath(LevelResource.ROOT).resolve("elder_bosses_malenia_backups")
                .resolve(dimension.getNamespace()).resolve(dimension.getPath());
    }

    private static Path file(ServerLevel level, BlockPos origin) {
        return directory(level).resolve(origin.getX()+"_"+origin.getY()+"_"+origin.getZ()+".nbt");
    }
}
