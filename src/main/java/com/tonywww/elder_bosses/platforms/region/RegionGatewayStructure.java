package com.tonywww.elder_bosses.platforms.region;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tonywww.elder_bosses.region.LegacyRegion;
import com.tonywww.elder_bosses.platforms.registry.ModStructures;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** A small entrance with one fixed address. Generation itself never allocates a city. */
public final class RegionGatewayStructure extends Structure {
    // Keep every column within the origin chunk, including the graded front path.
    private static final int RADIUS = 7;
    private static final int DEPTH = 6;
    private static final int HEIGHT = 14;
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
        if (y-DEPTH < c.heightAccessor().getMinBuildHeight() ||
                y+HEIGHT >= c.heightAccessor().getMaxBuildHeight()) return Optional.empty();
        for (int dx : new int[]{-5,0,5}) {
            for (int dz : new int[]{-5,0,5}) {
                int surface = dx==0 && dz==0 ? y : ground(c,x+dx,z+dz);
                if (Math.abs(surface-y)>4) return Optional.empty();
                var column = c.chunkGenerator().getBaseColumn(x+dx,z+dz,c.heightAccessor(),c.randomState());
                if (!column.getBlock(surface-1).getFluidState().isEmpty()) return Optional.empty();
            }
        }
        if (Math.abs(ground(c,x,z+RADIUS)-y)>3) return Optional.empty();
        var pos=new BlockPos(x,y,z);
        return Optional.of(new GenerationStub(pos,b->b.addPiece(new Gateway(pos,region))));
    }

    private static int ground(GenerationContext c,int x,int z){
        return c.chunkGenerator().getFirstFreeHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
    }

    public static final class Gateway extends StructurePiece {
        private final LegacyRegion region;

        private Gateway(BlockPos origin,LegacyRegion region){
            super(ModStructures.REGION_GATEWAY_PIECE.get(),0,new BoundingBox(
                    origin.getX()-RADIUS,origin.getY()-DEPTH,origin.getZ()-RADIUS,
                    origin.getX()+RADIUS,origin.getY()+HEIGHT,origin.getZ()+RADIUS));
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
            // Some village pieces are made of the same sandstone as the surrounding hill.
            // Respect their footprints even when they have yet to place a single block.
            for (var start : structures.startsForStructure(chunk, s -> !(s instanceof RegionGatewayStructure))) {
                for (var piece : start.getPieces()) {
                    if (piece.getBoundingBox().intersects(boundingBox)) return;
                }
            }
            var origin = new BlockPos(boundingBox.minX()+RADIUS, boundingBox.minY()+DEPTH, boundingBox.minZ()+RADIUS);
            Brush brush = new Brush(origin, level, clip);
            boolean tower = region == LegacyRegion.TOWER;
            if (!brush.terrace(tower)) return;
            if (tower) belurat(brush);
            else ordina(brush);

            // The return fallback is gate.south(2), with its feet one block above the court.
            brush.box(-1,0,-2,1,0,1, material(tower ? "belurat_sandstone" : "elphael_marble"));
            brush.box(-1,0,2,1,0,2, stairs(tower, Direction.NORTH));
            brush.set(0,0,-1, material(tower ? "belurat_rosette" : "elphael_inlay"));
            brush.set(0,1,-1, material(region.gateway));
            brush.place();
        }

        private static BlockState material(String name) {
            return RegionBlocks.block(name).defaultBlockState();
        }

        private static BlockState stairs(boolean tower, Direction side) {
            return material(tower ? "belurat_brick_stairs" : "elphael_marble_stairs")
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, side);
        }

        /** The south gate in miniature, with unequal crenellated towers and a blue-tiled gallery. */
        private static void belurat(Brush b) {
            var brick = material("belurat_bricks");
            var stone = material("belurat_sandstone");
            var column = material("enir_fluted_pillar");
            var flower = material("belurat_rosette");
            var cornice = material("belurat_cornice");
            var slate = material("belurat_roof");
            var cap = material("belurat_roof_slab");
            var light = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
            var pennant = Blocks.YELLOW_TERRACOTTA.defaultBlockState();

            for (int side : new int[]{-1,1}) {
                int x = side*4;
                int crown = side<0 ? 11 : 8;
                b.box(x-1,0,-4,x+1,crown,1,brick);
                for (int y : new int[]{1,5,crown-1}) {
                    b.box(x-1,y,-4,x+1,y,1,cornice);
                }
                // Front and rear arrow slits, pilasters and the ochre gate banners.
                for (int z : new int[]{-4,1}) {
                    b.box(x,2,z,x,4,z,pennant);
                    b.set(x,1,z,flower);
                    b.box(x,6,z,x,crown-2,z,light);
                    b.box(x-side,2,z,x-side,4,z,column);
                }
                b.box(x+2*side,0,-3,x+2*side,4,0,stone);
                b.box(x+2*side,5,-3,x+2*side,5,0,cornice);
                b.set(x+2*side,3,-1,flower);
                b.box(x-2,crown,-5,x+2,crown,2,slate);
                for (int dx : new int[]{-1,1}) {
                    for (int z : new int[]{-4,-2,1}) {
                        // One fallen merlon on the lower tower exposes the slate.
                        if (side>0 && z==1 && dx==1) continue;
                        b.set(x+dx,crown+1,z,stone);
                        b.set(x+dx,crown+2,z,cap);
                    }
                }
                b.box(x,0,2,x,0,5,brick);
                b.set(x,1,5,flower);
                b.set(x,2,5,light);
                b.set(x,3,5,cap);
            }
            for (int z : new int[]{-4,1}) {
                for (int side : new int[]{-1,1}) {
                    b.box(2*side,0,z,2*side,4,z,column);
                    b.set(2*side,0,z,stone);
                    b.set(2*side,4,z,cornice);
                    b.set(side,5,z,stone);
                }
                b.box(-2,6,z,2,6,z,brick);
                b.set(0,6,z,flower);
            }
            b.box(-2,7,-4,2,7,1,slate);
            b.box(-2,8,-3,2,8,0,cap);
            b.set(0,6,-1,light);
            b.set(0,5,-1,Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING,true));
            b.box(-2,0,-3,2,0,-3,cornice);
            b.box(-1,1,-3,1,3,-3,stone);
            b.set(0,2,-3,material("enir_inlay"));
        }

        /** A snow-covered open chapel. Four warm votives echo the four lights on the town gate. */
        private static void ordina(Brush b) {
            var ash = material("haligtree_ashwood");
            var stone = material("elphael_bricks");
            var marble = material("elphael_marble");
            var flower = material("elphael_inlay");
            var copper = material("verdigris_tiles");
            var light = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
            var snow = Blocks.SNOW.defaultBlockState().setValue(BlockStateProperties.LAYERS,3);
            var candles = Blocks.WHITE_CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES,3)
                    .setValue(BlockStateProperties.LIT,true);

            b.box(-3,0,-4,3,5,-4,stone);
            b.box(-1,1,-4,1,4,-4,marble);
            b.set(0,3,-4,flower);
            for (int side : new int[]{-1,1}) {
                int x = 3*side;
                for (int z : new int[]{-4,-1,2}) {
                    b.box(x,0,z,x,5,z,ash);
                    b.set(x,0,z,stone);
                    b.set(x,4,z,flower);
                    b.box(x+side,0,z,x+side,1,z,marble);
                    b.set(x+side,2,z,snow);
                }
                b.box(x,0,-3,x,0,1,marble);
                b.box(x,5,-4,x,5,2,stone);
                for (int z : new int[]{-3,0}) {
                    b.box(x,1,z,x,3,z+1,Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
                    b.set(x,2,z,light);
                }
                for (int z : new int[]{3,5}) {
                    b.set(x,0,z,flower);
                    b.set(x,1,z,candles);
                    b.set(x+side,0,z,Blocks.SNOW_BLOCK.defaultBlockState());
                }
                b.box(2*side,4,2,2*side,5,2,marble);
                b.set(side,5,2,marble);

                // Exposed copper edges, stepped snow planes and a narrow belfry.
                for (int i=0; i<5; i++) {
                    int u = (5-i)*side;
                    int y = 5+i;
                    b.box(u,y,-5,u,y,3,copper);
                    b.box(u,y+1,-4,u,y+1,2,snow);
                    for (int z : new int[]{-4,2}) {
                        b.box(0,y,z,u-side,y,z,marble);
                    }
                }
            }
            b.box(0,10,-5,0,10,3,copper);
            b.box(0,11,-5,0,11,3,snow);
            b.set(0,7,2,light);
            b.set(0,8,2,flower);
            b.box(-1,10,-4,1,10,-2,marble);
            b.box(0,11,-3,0,12,-3,light);
            for (int side : new int[]{-1,1}) {
                b.box(side,11,-3,side,12,-3,ash);
            }
            b.box(-1,13,-4,1,13,-2,copper);
            b.set(0,14,-3,Blocks.LIGHTNING_ROD.defaultBlockState());
        }

        /** Stage one chunk's small footprint before writing, so a protected block vetoes the entire site. */
        private static final class Brush {
            private final BlockPos origin;
            private final WorldGenLevel level;
            private final BoundingBox clip;
            private final Map<BlockPos,BlockState> blocks = new LinkedHashMap<>();

            Brush(BlockPos origin, WorldGenLevel level, BoundingBox clip) {
                this.origin = origin;
                this.level = level;
                this.clip = clip;
            }

            void set(int x, int y, int z, BlockState block) {
                blocks.put(origin.offset(x,y,z),block);
            }

            void box(int x1,int y1,int z1,int x2,int y2,int z2,BlockState block) {
                for (int x=Math.min(x1,x2); x<=Math.max(x1,x2); x++) {
                    for (int y=y1; y<=y2; y++) {
                        for (int z=z1; z<=z2; z++) set(x,y,z,block);
                    }
                }
            }

            private int grade(int x,int z) {
                return level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,origin.getX()+x,origin.getZ()+z)-origin.getY();
            }

            boolean terrace(boolean tower) {
                var stone = material(tower ? "belurat_bricks" : "elphael_bricks");
                var floor = material(tower ? "belurat_tiles" : "elphael_marble");
                var trim = material(tower ? "belurat_rosette" : "elphael_inlay");
                int approach = grade(0,RADIUS);
                if (Math.abs(approach)>3) return false;
                for (int x=-RADIUS; x<=RADIUS; x++) {
                    for (int z=-RADIUS; z<=RADIUS; z++) {
                        int d = Math.abs(x)+Math.abs(z);
                        if (d>11) continue;
                        int surface = grade(x,z);
                        if (surface < 1-DEPTH || surface>5) return false;
                        int top = -1;
                        BlockState paving = d==11 || Math.abs(x)==5 ? stone : d==3 || x==0 ? trim : floor;
                        if (z>4 && Math.abs(x)<=2 && approach!=0) {
                            // The last three rows meet the slope from either direction.
                            int step = z-4;
                            top += Math.min(step,Math.abs(approach))*Integer.signum(approach);
                            if (step<=Math.abs(approach)) {
                                if (approach<0) top++;
                                paving = stairs(tower,approach>0 ? Direction.SOUTH : Direction.NORTH);
                            }
                        }
                        for (int y=surface; y<top; y++) set(x,y,z,stone);
                        set(x,top,z,paving);
                        for (int y=top+1; y<surface; y++) set(x,y,z,Blocks.AIR.defaultBlockState());
                    }
                }
                return true;
            }

            void place() {
                for (var pos : blocks.keySet()) {
                    if (!clip.isInside(pos)) return;
                    BlockState old = level.getBlockState(pos);
                    if (old.isAir()) continue;
                    if (old.hasBlockEntity() || !old.getFluidState().isEmpty() || old.is(BlockTags.WITHER_IMMUNE)
                            || old.getDestroySpeed(level,pos)<0 || !terrain(old)) return;
                }
                blocks.forEach((p,state) -> level.setBlock(p,state,2|16));
            }

            private static boolean terrain(BlockState state) {
                return state.canBeReplaced() || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                        || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
                        || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.GRAVEL)
                        || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.ICE)
                        || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE) || state.is(Blocks.CALCITE);
            }
        }
    }
}
