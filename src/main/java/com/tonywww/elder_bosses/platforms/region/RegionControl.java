package com.tonywww.elder_bosses.platforms.region;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** No block entities or ticking chunks. The server owns the flags, LIT only holds the public visual. */
public final class RegionControl extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final String id;
    private final VoxelShape shape;

    public RegionControl(String id, VoxelShape shape, Properties properties) {
        super(properties);
        this.id = id;
        this.shape = shape;
        registerDefaultState(defaultBlockState().setValue(LIT,false));
    }

    public String id() { return id; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shape;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean lit = state.getValue(LIT);
        double x=pos.getX()+.5, y=pos.getY()+1.01, z=pos.getZ()+.5;
        if (id.endsWith("_gateway") || id.equals("legacy_return")) {
            var dust = id.equals("belurat_gateway") ? ParticleTypes.WAX_ON : ParticleTypes.END_ROD;
            double phase = (level.getGameTime()+pos.asLong()%73)*.055;
            for (int i=0;i<2;i++) {
                double a=phase+Math.PI*i;
                level.addParticle(dust,x+.48*Math.cos(a),y+.32+.23*Math.sin(a*2),z+.48*Math.sin(a),
                        -.009*Math.cos(a),.018,-.009*Math.sin(a));
            }
        } else if (id.equals("legacy_rest") || (id.equals("ordina_candle") && lit)) {
            level.addParticle(lit ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME,x,y,z,0,.017,0);
            if (lit) level.addParticle(ParticleTypes.END_ROD,x+.14*random.nextGaussian(),y,z+.14*random.nextGaussian(),0,.025,0);
        } else if (id.equals("thorn_seal")) {
            level.addParticle(lit ? ParticleTypes.FLAME : ParticleTypes.SMOKE,x,y,z,0,.04,0);
        } else if (id.equals("legacy_cache") && random.nextBoolean()) {
            level.addParticle(ParticleTypes.WAX_ON,x,y-.22,z,0,.04,0);
        }
    }
}
