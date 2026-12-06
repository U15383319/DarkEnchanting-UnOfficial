package io.github.frqnny.darkenchanting.init;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.block.DarkConduitBlock;
import io.github.frqnny.darkenchanting.block.DarkEnchanterBlock;
import io.github.frqnny.darkenchanting.block.RavenDarkEnchanterBlock;
import io.github.frqnny.darkenchanting.block.WallDarkConduitBlock;
import io.github.frqnny.darkenchanting.blockentity.DarkEnchanterBlockEntity;
import io.github.frqnny.darkenchanting.blockentity.RavenDarkEnchanterBlockEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DarkEnchanting.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DarkEnchanting.MODID);

    public static final DeferredBlock<DarkEnchanterBlock> DARK_ENCHANTER = BLOCKS.register("dark_enchanter",
            () -> new DarkEnchanterBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<RavenDarkEnchanterBlock> RAVEN_DARK_ENCHANTER = BLOCKS.register("raven_dark_enchanter",
            () -> new RavenDarkEnchanterBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<DarkConduitBlock> DARK_TORCH = BLOCKS.register("dark_conduit",
            () -> new DarkConduitBlock(ParticleTypes.DRAGON_BREATH, BlockBehaviour.Properties.ofFullCopy(Blocks.TORCH)));
    public static final DeferredBlock<WallDarkConduitBlock> DARK_TORCH_WALL = BLOCKS.register("wall_dark_conduit",
            () -> new WallDarkConduitBlock(ParticleTypes.DRAGON_BREATH, BlockBehaviour.Properties.ofFullCopy(Blocks.WALL_TORCH)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DarkEnchanterBlockEntity>> DE_BLOCK_ENTITY = BLOCK_ENTITIES.register("dark_enchanter",
            () -> BlockEntityType.Builder.of(DarkEnchanterBlockEntity::new, DARK_ENCHANTER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RavenDarkEnchanterBlockEntity>> RAVEN_DE_BLOCK_ENTITY = BLOCK_ENTITIES.register("raven_dark_enchanter",
            () -> BlockEntityType.Builder.of(RavenDarkEnchanterBlockEntity::new, RAVEN_DARK_ENCHANTER.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
