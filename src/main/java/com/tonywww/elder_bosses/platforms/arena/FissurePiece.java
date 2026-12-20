package com.tonywww.elder_bosses.platforms.arena;

import com.tonywww.elder_bosses.arena.FissureVolume;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.registry.ModBlocks;
import com.tonywww.elder_bosses.platforms.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** A single rotated cavern. Each postProcess call writes only its intersection with the current chunk. */
public final class FissurePiece extends StructurePiece {
    private static final int FORMAT = 2;
    private static final class Layout {
        static final FissureVolume VOLUME = new FissureVolume(ModBlocks.PUTRESCENT_ALTAR.get().defaultBlockState(),
                ModBlocks.FISSURE_SEAL.get().defaultBlockState(), ModBlocks.DEEP_PURPLE_BLOOM.get().defaultBlockState());
    }

    private final int format;
    private MountedArenaSite site;

    public FissurePiece(MountedArenaSite site) {
        super(ModStructures.FISSURE_PIECE.get(), 0, bounds(site));
        format = FORMAT;
        this.site = site;
    }

    public FissurePiece(StructurePieceSerializationContext context, CompoundTag data) {
        super(ModStructures.FISSURE_PIECE.get(), data);
        format = data.getInt("FissureFormat");
        if ((format != 1 && format != FORMAT) || !data.contains("Origin", Tag.TAG_LONG)) {
            throw new IllegalArgumentException("Invalid Stone Coffin Fissure");
        }
        site = new MountedArenaSite(BlockPos.of(data.getLong("Origin")), Rotation.valueOf(data.getString("Rotation")), true);
        // A saved smaller cavern keeps the original bounding box decoded by StructurePiece.
        // Do not expand it into neighbouring terrain or offer it to the enlarged arena's clearance pass.
        if (format == FORMAT) boundingBox = bounds(site);
    }

    public static BoundingBox bounds(MountedArenaSite site) {
        return BoundingBox.fromCorners(site.world(new BlockPos(-FissureVolume.EDGE, FissureVolume.BOTTOM, -FissureVolume.EDGE)),
                site.world(new BlockPos(FissureVolume.EDGE, FissureVolume.TOP, FissureVolume.END)));
    }

    public static MountedArenaSite at(ServerLevel level, BlockPos pos) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(PlatformResourceLocation.id("stone_coffin_fissure"));
        if (!(structure instanceof PlatformFissureStructure)) return null;
        var start = level.structureManager().getStructureAt(pos, structure);
        if (!start.isValid() || start.getPieces().size() != 1
                || !(start.getPieces().get(0) instanceof FissurePiece piece)) return null;
        return piece.format == FORMAT ? piece.site : null;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag data) {
        data.putInt("FissureFormat", format);
        data.putLong("Origin", site.origin().asLong());
        data.putString("Rotation", site.rotation().name());
    }

    @Override
    public void move(int x, int y, int z) {
        super.move(x, y, z);
        site = new MountedArenaSite(site.origin().offset(x, y, z), site.rotation(), true);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                            RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos pivot) {
        if (format != FORMAT) return;
        var origin = site.origin();
        Rotation inverse = switch (site.rotation()) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> site.rotation();
        };
        int y0 = Math.max(boundingBox.minY(), clip.minY()), y1 = Math.min(boundingBox.maxY(), clip.maxY());
        var pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(boundingBox.minX(), clip.minX()); x <= Math.min(boundingBox.maxX(), clip.maxX()); x++) {
            for (int z = Math.max(boundingBox.minZ(), clip.minZ()); z <= Math.min(boundingBox.maxZ(), clip.maxZ()); z++) {
                var local = new BlockPos(x - origin.getX(), 0, z - origin.getZ()).rotate(inverse);
                for (int y = y0; y <= y1; y++) {
                    var state = Layout.VOLUME.get(local.getX(), y - origin.getY(), local.getZ());
                    if (state == null) continue;
                    pos.set(x, y, z);
                    var current = level.getBlockState(pos);
                    if (state.isAir() && current.isAir() || protectedBlock(level, pos, current)) continue;
                    level.setBlock(pos, state.rotate(site.rotation()), ArenaPlacementJournal.FLAGS);
                }
            }
        }
        // Keep each waymark wholly within its own chunk. The pointed, lit end leads
        // towards the next stone, then the open stairwell, in all four rotations.
        for (int i = 0; i < 3; i++) {
            int z = PlatformFissureStructure.START_Z + 16*i;
            BlockPos center = site.world(new BlockPos(0, 0, z));
            if (clip.isInside(center)) waymark(level, clip, center, z, i == 0);
        }
    }

    private static boolean protectedBlock(WorldGenLevel level, BlockPos pos, BlockState state) {
        return state.hasBlockEntity() || state.is(BlockTags.WITHER_IMMUNE) || state.getDestroySpeed(level, pos) < 0;
    }

    private void waymark(WorldGenLevel level, BoundingBox clip, BlockPos center, int z, boolean main) {
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, center.getX(), center.getZ());
        int length = main ? 6 : 3, half = main ? 3 : 1;
        for (int d = -length; d <= length; d++) {
            int width = d == -length ? half-1 : Math.min(half, length-d);
            int top = Math.min(boundingBox.maxY(), surface + 1 + (length-d)/(main ? 2 : 3));
            for (int x = -width; x <= width; x++) {
                BlockPos at = site.world(new BlockPos(x, 0, z + d));
                if (!clip.isInside(at)) continue;
                int base = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, at.getX(), at.getZ());
                for (int y = Math.max(base, boundingBox.minY()); y <= top; y++) {
                    BlockPos pos = at.atY(y);
                    if (!clip.isInside(pos) || protectedBlock(level, pos, level.getBlockState(pos))) continue;
                    Block block = Blocks.SMOOTH_BASALT;
                    if (y == top) {
                        if (x == 0) block = d % 3 == 0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.AMETHYST_BLOCK;
                        else block = Math.abs(x) == width ? Blocks.CALCITE : Blocks.POLISHED_DIORITE;
                    } else if (y >= surface && d % 3 == 0) {
                        block = y == top - 1 ? Blocks.BONE_BLOCK : Blocks.POLISHED_BASALT;
                    }
                    level.setBlock(pos, block.defaultBlockState(), ArenaPlacementJournal.FLAGS);
                }
            }
        }
    }
}
