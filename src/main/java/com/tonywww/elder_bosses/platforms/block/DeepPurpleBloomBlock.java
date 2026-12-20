package com.tonywww.elder_bosses.platforms.block;

//? if neoforge {
/*import com.mojang.serialization.MapCodec;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** The garden's nectar lights are ordinary solid blocks. Only nearby client display ticks emit pollen. */
public final class DeepPurpleBloomBlock extends Block {
    private static final DustParticleOptions LILAC = new DustParticleOptions(new Vector3f(.79F, .58F, 1F), .64F);
    private static final DustParticleOptions PEARL = new DustParticleOptions(new Vector3f(1F, .94F, .86F), .52F);

    //? if neoforge {
    /*public static final MapCodec<DeepPurpleBloomBlock> CODEC = simpleCodec(DeepPurpleBloomBlock::new);

    @Override
    public MapCodec<DeepPurpleBloomBlock> codec() {
        return CODEC;
    }
    *///?}

    public DeepPurpleBloomBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) != 0) return;
        Direction face = Direction.getRandom(random);
        if (!level.isEmptyBlock(pos.relative(face))) return;
        double x = pos.getX() + .5 + face.getStepX() * .75 + (random.nextDouble() - .5) * .44;
        double y = pos.getY() + .5 + face.getStepY() * .75 + (random.nextDouble() - .5) * .44;
        double z = pos.getZ() + .5 + face.getStepZ() * .75 + (random.nextDouble() - .5) * .44;
        level.addParticle(random.nextInt(3) == 0 ? PEARL : LILAC, x, y, z,
                face.getStepX() * .09, -.19, face.getStepZ() * .09);
        if (random.nextInt(96) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT,
                    .18F, .68F + random.nextFloat() * .22F, false);
        }
    }
}
