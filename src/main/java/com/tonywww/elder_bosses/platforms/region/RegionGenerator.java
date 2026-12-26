package com.tonywww.elder_bosses.platforms.region;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.arena.PlatformArenaStructure;
import com.tonywww.elder_bosses.platforms.arena.PlatformArenaWorldgen;
import com.tonywww.elder_bosses.platforms.arena.PlatformMaleniaArenaStructure;
import com.tonywww.elder_bosses.platforms.arena.PlatformMaleniaArenaWorldgen;
import com.tonywww.elder_bosses.region.LegacyRegion;
import com.tonywww.elder_bosses.region.RegionPlan;
import com.tonywww.elder_bosses.region.RegionPlot;
import com.tonywww.elder_bosses.region.RegionTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
//?} else {
/*import com.mojang.serialization.MapCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
*///?}

/** No overworld structures, carvers or noise in these dimensions. The boss structure alone
 * uses a real StructureStart so altar lookup, snapshots and arena leases still work. */
public final class RegionGenerator extends ChunkGenerator {
    //? if forge {
    private static final Codec<RegionGenerator> CODEC=RecordCodecBuilder.create(i->i.group(
    //?} else {
    /*private static final MapCodec<RegionGenerator> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
    *///?}
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            Codec.STRING.fieldOf("region").forGetter(g->g.region.dimension.location().getPath())
    ).apply(i,RegionGenerator::new));

    public static void register(IEventBus bus){
        var types=DeferredRegister.create(Registries.CHUNK_GENERATOR,ElderBosses.MOD_ID);
        types.register("legacy_region",()->CODEC);
        types.register(bus);
    }

    private final LegacyRegion region;
    private volatile RegionTemplate template;

    public RegionGenerator(BiomeSource biomeSource,String region) {
        super(biomeSource);
        this.region=LegacyRegion.named(region);
    }

    //? if forge {
    @Override protected Codec<? extends ChunkGenerator> codec(){return CODEC;}
    @Override public CompletableFuture<ChunkAccess> fillFromNoise(java.util.concurrent.Executor worker,
            Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
    //?} else {
    /*@Override protected MapCodec<? extends ChunkGenerator> codec(){return CODEC;}
    @Override public CompletableFuture<ChunkAccess> fillFromNoise(
            Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
    *///?}
        // Called on the generator worker. Writes are strictly local to this ProtoChunk.
        template().place(chunk);
        return CompletableFuture.completedFuture(chunk);
    }

    private RegionTemplate template(){
        RegionTemplate ready=template;
        if(ready!=null)return ready;
        synchronized(this){
            if(template==null)template=new RegionTemplate(region);
            return template;
        }
    }

    @Override public void applyBiomeDecoration(WorldGenLevel world, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(world, chunk, structures);
        // A narrow doorway and the final landing in the root passage. Arena NBT and
        // overworld generation stay untouched. A worker can only finish its own chunk.
        var seams = RegionPlan.of(region).seams;
        if (seams.isEmpty()) return;
        int x = chunk.getPos().getMinBlockX(), z = chunk.getPos().getMinBlockZ();
        var plot = RegionPlot.at(x, z);
        for (var seam : seams) {
            var lo = plot.world(seam.min());
            var hi = plot.world(seam.max());
            if (hi.getX() < x || hi.getZ() < z || lo.getX() > x+15 || lo.getZ() > z+15) continue;
            for (var p : BlockPos.betweenClosed(Math.max(x,lo.getX()), lo.getY(), Math.max(z,lo.getZ()),
                    Math.min(x+15,hi.getX()), hi.getY(), Math.min(z+15,hi.getZ()))) {
                world.setBlock(p, seam.state(), 18);
            }
        }
    }

    @Override public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state,
            StructureManager manager, ChunkAccess chunk, StructureTemplateManager templates) {
        var c=chunk.getPos();
        var p=new BlockPos(c.getMiddleBlockX(),region.core.getY(),c.getMiddleBlockZ());
        if(!RegionPlot.at(p).local(p).equals(region.core))return;
        var structure=registries.registryOrThrow(Registries.STRUCTURE).get(PlatformResourceLocation.id(region.arena));
        if(structure==null || chunk.getStartForStructure(structure)!=null)return;
        List<StructurePiece> pieces=new ArrayList<>();
        if(region==LegacyRegion.TOWER && structure instanceof PlatformArenaStructure){
            PlatformArenaWorldgen.definition(templates).ifPresent(d ->
                    PlatformArenaStructure.addPieces(d,p,Rotation.NONE,pieces::add));
        }else if(region==LegacyRegion.TREE && structure instanceof PlatformMaleniaArenaStructure){
            PlatformMaleniaArenaWorldgen.definition(templates).ifPresent(d ->
                    PlatformMaleniaArenaStructure.addPieces(d,p,Rotation.NONE,pieces::add));
        }
        if(!pieces.isEmpty()) chunk.setStartForStructure(structure,new StructureStart(structure,c,0,new PiecesContainer(pieces)));
    }

    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor level,RandomState state){
        var column=template().column(x,z,level);
        for(int i=column.length-1;i>=0;i--)if(type.isOpaque().test(column[i]))return level.getMinBuildHeight()+i+1;
        return level.getMinBuildHeight();
    }
    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor level,RandomState state) {
        return new NoiseColumn(level.getMinBuildHeight(),template().column(x,z,level));
    }
    @Override public int getGenDepth(){ return LegacyRegion.HEIGHT; }
    @Override public int getMinY(){ return LegacyRegion.MIN_Y; }
    @Override public int getSeaLevel(){ return LegacyRegion.MIN_Y; }
    @Override public void applyCarvers(WorldGenRegion level,long seed,RandomState random,BiomeManager biomes,
                                        StructureManager structures,ChunkAccess chunk,GenerationStep.Carving step){}
    @Override public void buildSurface(WorldGenRegion level,StructureManager manager,RandomState random,ChunkAccess chunk){}
    @Override public void spawnOriginalMobs(WorldGenRegion level){}
    @Override public void addDebugScreenInfo(List<String> lines,RandomState state,BlockPos pos){}
}
