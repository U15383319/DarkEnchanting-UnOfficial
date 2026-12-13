package io.github.frqnny.darkenchanting.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

public class WallDarkConduitBlock extends WallTorchBlock {
    public WallDarkConduitBlock(SimpleParticleType particle, Properties properties) {
        super(particle, properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Direction direction = state.getValue(FACING);
        double d = (double) pos.getX() + 0.5D;
        double e = (double) pos.getY() + 0.8D;
        double f = (double) pos.getZ() + 0.5D;
        Direction direction2 = direction.getOpposite();
        level.addParticle(ParticleTypes.ENCHANT, d + 0.27D * (double) direction2.getStepX(), e + 0.22D, f + 0.27D * (double) direction2.getStepZ(), 0.0D, -0.3D, 0.0D);
        level.addParticle(PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F), d + 0.27D * (double) direction2.getStepX(), e + 0.22D, f + 0.27D * (double) direction2.getStepZ(), 0.0D, 0.0D, 0.0D);
    }
}
