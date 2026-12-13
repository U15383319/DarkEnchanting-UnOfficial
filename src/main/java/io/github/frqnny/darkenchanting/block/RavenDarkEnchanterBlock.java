package io.github.frqnny.darkenchanting.block;

import com.mojang.serialization.MapCodec;
import io.github.frqnny.darkenchanting.blockentity.BlockEntityWithBook;
import io.github.frqnny.darkenchanting.blockentity.RavenDarkEnchanterBlockEntity;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Creative / debug variant of the Dark Enchanter inspired by Apothic Enchanting's Enchanting Table of the Raven.
 * When Apothic Enchanting is installed, its screen exposes controls to manually customize Eterna, Quanta, Arcana,
 * Quantic Stability, and Treasure without surrounding shelves. Without Apothic Enchanting it safely behaves like a
 * normal Dark Enchanter.
 */
public class RavenDarkEnchanterBlock extends DarkEnchanterBlock {
    public static final MapCodec<RavenDarkEnchanterBlock> CODEC = simpleCodec(RavenDarkEnchanterBlock::new);

    public RavenDarkEnchanterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RavenDarkEnchanterBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide()
                ? createTickerHelper(type, ModBlocks.RAVEN_DE_BLOCK_ENTITY.get(), (level1, pos, state1, be) -> BlockEntityWithBook.tick(level1, pos, be))
                : null;
    }
}
