package com.tonywww.elder_bosses.platforms.region;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tonywww.elder_bosses.region.LegacyRegion;
import com.tonywww.elder_bosses.platforms.registry.ModStructures;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** A small entrance with one fixed address. Generation itself never allocates a city. */
public final class RegionGatewayStructure extends Structure {
    //? if forge {
    public static final Codec<RegionGatewayStructure> CODEC=RecordCodecBuilder.create(i->i.group(
    //?} else {
    /*public static final com.mojang.serialization.MapCodec<RegionGatewayStructure> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
    *///?}
            settingsCodec(i),Codec.STRING.fieldOf("region").forGetter(g->g.region.dimension.location().getPath())
    ).apply(i,RegionGatewayStructure::new));
    private final LegacyRegion region;
    public RegionGatewayStructure(StructureSettings settings,String region){
        super(settings);
        this.region=LegacyRegion.named(region);
    }

    @Override public StructureType<?> type(){ return ModStructures.REGION_GATEWAY.get(); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        if(c.chunkGenerator() instanceof RegionGenerator)return Optional.empty();
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        int y=ground(c,x,z);
        if(y<c.heightAccessor().getMinBuildHeight()+8||y+12>=c.heightAccessor().getMaxBuildHeight())return Optional.empty();
        var column=c.chunkGenerator().getBaseColumn(x,z,c.heightAccessor(),c.randomState());
        if(!column.getBlock(y-1).getFluidState().isEmpty())return Optional.empty();
        for(int dx:new int[]{-5,5})for(int dz:new int[]{-5,5})
            if(Math.abs(ground(c,x+dx,z+dz)-y)>5)return Optional.empty();
        var pos=new BlockPos(x,y,z);
        return Optional.of(new GenerationStub(pos,b->b.addPiece(new Gateway(pos,region))));
    }

    private static int ground(GenerationContext c,int x,int z){
        return c.chunkGenerator().getFirstFreeHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
    }

    public static final class Gateway extends StructurePiece {
        private final LegacyRegion region;

        private Gateway(BlockPos origin,LegacyRegion region){
            super(ModStructures.REGION_GATEWAY_PIECE.get(),0,new BoundingBox(origin.getX()-6,origin.getY()-6,
                    origin.getZ()-6,origin.getX()+6,origin.getY()+10,origin.getZ()+6));
            this.region=region;
        }
        public Gateway(StructurePieceSerializationContext context,CompoundTag tag){
            super(ModStructures.REGION_GATEWAY_PIECE.get(),tag);
            region=LegacyRegion.named(tag.getString("Region"));
        }
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context,CompoundTag tag){
            tag.putString("Region",region.dimension.location().getPath());
        }
        @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,
                                          RandomSource random,BoundingBox clip,ChunkPos chunk,BlockPos pivot){
            boolean gold=region==LegacyRegion.TOWER;
            var stone=material(gold?"belurat_bricks":"elphael_bricks");
            var floor=material(gold?"belurat_tiles":"elphael_marble");
            var trim=material(gold?"belurat_rosette":"elphael_inlay");
            var column=material(gold?"enir_fluted_pillar":"haligtree_ashwood");
            var roof=material(gold?"belurat_roof":"verdigris_tiles");
            var lamp=Blocks.OCHRE_FROGLIGHT.defaultBlockState();
            var air=Blocks.AIR.defaultBlockState();
            var origin=new BlockPos(boundingBox.minX()+6,boundingBox.minY()+6,boundingBox.minZ()+6);
            class Brush {
                void set(int x,int y,int z,BlockState b){
                    var p=origin.offset(x,y,z);
                    if(clip.isInside(p))level.setBlock(p,b,2|16);
                }
            }
            Brush brush=new Brush();
            for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
                int d=Math.abs(x)+Math.abs(z);
                if(d>9)continue;
                for(int y=-6;y< -1;y++)brush.set(x,y,z,stone);
                brush.set(x,-1,z,d==9||Math.abs(x)==4?stone:(d==3 || (x==0&&z>0))?trim:floor);
                for(int y=0;y<=8;y++)brush.set(x,y,z,air);
            }
            // Paired arch, broken watch posts and an inset processional path from the south.
            for(int sign:new int[]{-1,1}){
                for(int z:new int[]{-3,1}){
                    int x=3*sign;
                    for(int y=0;y<7;y++)brush.set(x,y,z,y==0||y==5?trim:column);
                    for(int dx=-1;dx<=1;dx++)brush.set(x+dx,6,z,stone);
                    brush.set(2*sign,5,z,floor);
                    brush.set(sign,6,z,trim);
                    for(int dx=1;dx<=4;dx++)brush.set(sign*dx,7,z,roof);
                    if(!gold)brush.set(sign,8,z,roof);
                }
                for(int z=-2;z<=0;z++)brush.set(3*sign,6,z,stone);
                for(int z=2;z<=5;z++)brush.set(4*sign,0,z,stone);
                brush.set(3*sign,0,5,trim);
                brush.set(3*sign,1,5,lamp);
                brush.set(3*sign,2,5,roof);
                for(int i=0;i<(sign==1?4:2);i++)brush.set(5*sign,i,-1,column);
                brush.set(5*sign,sign==1?4:2,-1,trim);
            }
            for(int z:new int[]{-3,1}){
                brush.set(0,6,z,lamp);
                brush.set(0,7,z,trim);
                brush.set(0,8,z,gold?roof:lamp);
                if(!gold)brush.set(0,9,z,roof);
            }
            brush.set(0,0,-1,floor);
            brush.set(0,1,-1,material(region.gateway));
        }
        private static BlockState material(String name){return RegionBlocks.block(name).defaultBlockState();}
    }
}
