package com.tonywww.elder_bosses.platforms.arena;

//? if forge {
import com.mojang.serialization.Codec;
//?} else {
/*import com.mojang.serialization.MapCodec;
*///?}
import com.tonywww.elder_bosses.arena.FissureVolume;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.platforms.registry.ModStructures;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Surface coffins lead from the start chunk to the stairwell across the buried vault. */
public final class PlatformFissureStructure extends Structure {
    // Structure references only reach eight chunks from the start. The furthest edge may
    // be 8*16+7 blocks from its centre in either direction, including after a rotation.
    static final int START_Z = Math.min(MountedArenaSite.ENTRANCE.getZ(), 8*16 + 7 - FissureVolume.EDGE);

    //? if forge {
    public static final Codec<PlatformFissureStructure> CODEC = simpleCodec(PlatformFissureStructure::new);
    //?} else {
    /*public static final MapCodec<PlatformFissureStructure> CODEC = simpleCodec(PlatformFissureStructure::new);
    *///?}

    public PlatformFissureStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var world = context.heightAccessor();
        var generator = context.chunkGenerator();
        int minFloor = world.getMinBuildHeight() - FissureVolume.BOTTOM;
        int maxFloor = world.getMaxBuildHeight() - 1 - FissureVolume.TOP;
        if (maxFloor < minFloor) return Optional.empty();

        // Some dimensions have a terrain ceiling below the build limit. Prefer
        // the generated band and leave room for bedrock, but fit short worlds too.
        int terrainTop = generator.getMinY() + generator.getGenDepth() - 1 - FissureVolume.TOP;
        if (terrainTop >= minFloor) maxFloor = Math.min(maxFloor, terrainTop);
        int margin = Math.min(5, (maxFloor - minFloor) / 2);

        var center = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        Rotation[] rotations = Rotation.values();
        int first = Rotation.getRandom(context.random()).ordinal();
        for (int i = 0; i < rotations.length; i++) {
            Rotation rotation = rotations[(first + i) % rotations.length];
            BlockPos origin = center.offset(new BlockPos(0, 0, -START_Z).rotate(rotation));
            BlockPos doorway = origin.offset(MountedArenaSite.ENTRANCE.rotate(rotation));
            int surface = generator.getFirstFreeHeight(doorway.getX(), doorway.getZ(),
                    Heightmap.Types.WORLD_SURFACE_WG, world, context.randomState());
            int floor = Math.max(minFloor + margin,
                    Math.min(maxFloor - margin, surface - MountedArenaSite.ENTRANCE.getY()));
            var site = new MountedArenaSite(origin.atY(floor), rotation, true);
            var entry = site.entrance();
            // Natural generation supplies the data pack's biome predicate. Allow
            // vanilla /place structure to provide its own predicate as usual.
            var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(entry.getX()),
                    QuartPos.fromBlock(entry.getY()), QuartPos.fromBlock(entry.getZ()), context.randomState().sampler());
            if (!context.validBiome().test(biome)) continue;
            return Optional.of(new GenerationStub(entry, builder -> builder.addPiece(new FissurePiece(site))));
        }
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.FISSURE.get();
    }
}
