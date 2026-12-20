package com.tonywww.elder_bosses.platforms.arena;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** Durable per-placement undo data shared by operator-built arenas. */
final class ArenaPlacementJournal {
    static final int FLAGS = 2 | 16; // Send clients, keep authored block shapes.
    static final int MAX_WRITES = 400_000;
    private ArenaPlacementJournal() {}

    @FunctionalInterface
    interface Placement {
        void place() throws IOException;
    }

    static void place(ServerLevel level, Path file, CompoundTag journal, Map<BlockPos, BlockState> writes,
                      Placement placement) throws IOException {
        writeAtomic(file, journal);
        try {
            placement.place();
            for (var write : writes.entrySet()) {
                if (!level.getBlockState(write.getKey()).equals(write.getValue())) {
                    throw new IOException("Arena verification failed at " + write.getKey().toShortString());
                }
            }
        } catch (Exception exception) {
            try {
                restore(level, journal);
                Files.delete(file);
            } catch (Exception rollback) {
                exception.addSuppressed(rollback); // Keep the journal available for /undo.
            }
            throw new IOException("Arena placement failed; recovery journal retained if rollback failed", exception);
        }
    }

    static void undo(ServerLevel level, Path file) throws IOException {
        CompoundTag journal = read(file);
        checkSpace(level, box(journal));
        var palette = states(level, journal);
        long[] positions = journal.getLongArray("Positions");
        int[] before = journal.getIntArray("Before");
        int[] after = journal.getIntArray("After");
        for (int i = 0; i < positions.length; i++) {
            BlockPos position = BlockPos.of(positions[i]);
            BlockState current = level.getBlockState(position);
            if (!current.equals(palette.get(before[i])) && !current.equals(palette.get(after[i]))) {
                throw new IOException("Undo blocked by a later edit at " + position.toShortString());
            }
            if (level.getBlockEntity(position) != null) throw new IOException("Undo would overwrite a block entity");
        }
        restore(level, journal);
        Files.delete(file);
    }

    static void checkBounds(ServerLevel level, BoundingBox bounds) throws IOException {
        BlockPos min = new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ());
        BlockPos max = new BlockPos(bounds.maxX(), bounds.maxY(), bounds.maxZ());
        if (level.isOutsideBuildHeight(min) || level.isOutsideBuildHeight(max)
                || !level.getWorldBorder().isWithinBounds(min) || !level.getWorldBorder().isWithinBounds(max)) {
            throw new IOException("Arena exceeds the build height or world border");
        }
        if (!level.hasChunksAt(min, max)) throw new IOException("Load all target chunks before building or undoing");
    }

    static void checkSpace(ServerLevel level, BoundingBox bounds) throws IOException {
        checkBounds(level, bounds);
        if (!level.getEntities(null, new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX()+1, bounds.maxY()+1, bounds.maxZ()+1)).isEmpty()) {
            throw new IOException("Move players and entities outside the construction volume first");
        }
    }

    static CompoundTag snapshot(ServerLevel level, BlockPos origin, BoundingBox bounds, Map<BlockPos, BlockState> writes) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Format", 1);
        tag.putLong("Origin", origin.asLong());
        tag.putIntArray("Bounds", new int[]{bounds.minX(),bounds.minY(),bounds.minZ(),bounds.maxX(),bounds.maxY(),bounds.maxZ()});
        Map<BlockState, Integer> indices = new LinkedHashMap<>();
        long[] positions = new long[writes.size()];
        int[] before = new int[writes.size()];
        int[] after = new int[writes.size()];
        int i = 0;
        for (var entry : writes.entrySet()) {
            positions[i] = entry.getKey().asLong();
            before[i] = indices.computeIfAbsent(level.getBlockState(entry.getKey()), k -> indices.size());
            after[i] = indices.computeIfAbsent(entry.getValue(), k -> indices.size());
            i++;
        }
        var palette = new ListTag();
        indices.keySet().forEach(state -> palette.add(NbtUtils.writeBlockState(state)));
        tag.put("Palette", palette);
        tag.putLongArray("Positions", positions);
        tag.putIntArray("Before", before);
        tag.putIntArray("After", after);
        return tag;
    }

    private static List<BlockState> states(ServerLevel level, CompoundTag journal) throws IOException {
        var palette = journal.getList("Palette", Tag.TAG_COMPOUND);
        List<BlockState> states = new ArrayList<>();
        var registry = level.registryAccess().registryOrThrow(Registries.BLOCK);
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag entry = palette.getCompound(i);
            var key = com.tonywww.elder_bosses.platforms.PlatformResourceLocation.parse(entry.getString("Name"));
            if (!registry.containsKey(key)) throw new IOException("Missing saved block: " + key);
            states.add(NbtUtils.readBlockState(registry.asLookup(), entry));
        }
        return states;
    }

    private static void restore(ServerLevel level, CompoundTag journal) throws IOException {
        var palette = states(level, journal);
        long[] positions = journal.getLongArray("Positions");
        int[] before = journal.getIntArray("Before");
        for (int i = 0; i < positions.length; i++) {
            BlockPos pos = BlockPos.of(positions[i]);
            BlockState state = palette.get(before[i]);
            level.setBlock(pos, state, FLAGS);
            if (!level.getBlockState(pos).equals(state)) throw new IOException("Could not restore " + pos.toShortString());
        }
    }

    static BoundingBox box(CompoundTag tag) throws IOException {
        int[] b = tag.getIntArray("Bounds");
        if (b.length != 6 || b[0]>b[3] || b[1]>b[4] || b[2]>b[5]) throw new IOException("Invalid saved arena bounds");
        return new BoundingBox(b[0],b[1],b[2],b[3],b[4],b[5]);
    }

    static CompoundTag read(Path path) throws IOException {
        try (var input = Files.newInputStream(path)) {
            CompoundTag tag = PlatformArenaTemplates.readCompressed(input, 64L*1024*1024);
            long[] positions = tag.getLongArray("Positions");
            int[] before = tag.getIntArray("Before");
            int[] after = tag.getIntArray("After");
            int palette = tag.getList("Palette",Tag.TAG_COMPOUND).size();
            if (tag.getInt("Format") != 1 || positions.length == 0 || positions.length > MAX_WRITES
                    || positions.length != before.length || before.length != after.length || palette == 0) {
                throw new IOException("Invalid arena recovery journal");
            }
            BoundingBox bounds = box(tag);
            for (int i = 0; i < positions.length; i++) {
                if (!bounds.isInside(BlockPos.of(positions[i])) || before[i]<0 || before[i]>=palette || after[i]<0 || after[i]>=palette) {
                    throw new IOException("Invalid arena recovery entry");
                }
            }
            return tag;
        }
    }

    private static void writeAtomic(Path file, CompoundTag tag) throws IOException {
        if (Files.exists(file)) throw new IOException("A recovery journal already exists at this origin");
        Path temp = file.resolveSibling(file.getFileName()+".tmp");
        try (var output = Files.newOutputStream(temp)) {
            NbtIo.writeCompressed(tag, output);
        }
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
            Files.move(temp, file);
        }
    }
}
