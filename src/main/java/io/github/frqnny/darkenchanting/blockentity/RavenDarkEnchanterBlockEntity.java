package io.github.frqnny.darkenchanting.blockentity;

import io.github.frqnny.darkenchanting.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Block entity of the Raven Dark Enchanter. Stores customizable Apothic Enchanting stats (Eterna, Quanta, Arcana,
 * Quantic Stability, Treasure) directly in NBT so it has zero hard dependency on Apothic Enchanting and preserves its
 * settings even if Apothic Enchanting is temporarily removed.
 */
public class RavenDarkEnchanterBlockEntity extends DarkEnchanterBlockEntity {
    private static final String TAG_ETERNA = "RavenEterna";
    private static final String TAG_QUANTA = "RavenQuanta";
    private static final String TAG_ARCANA = "RavenArcana";
    private static final String TAG_STABLE = "RavenStable";
    private static final String TAG_TREASURE = "RavenTreasure";

    private int eterna;
    private int quanta;
    private int arcana;
    private boolean stable;
    private boolean treasure;

    public RavenDarkEnchanterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.RAVEN_DE_BLOCK_ENTITY.get(), pos, state);
    }

    public int getEterna() {
        return this.eterna;
    }

    public int getQuanta() {
        return this.quanta;
    }

    public int getArcana() {
        return this.arcana;
    }

    public boolean isStable() {
        return this.stable;
    }

    public boolean isTreasure() {
        return this.treasure;
    }

    public void setStats(int eterna, int quanta, int arcana, boolean stable, boolean treasure) {
        this.setClientStats(eterna, quanta, arcana, stable, treasure);
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    /** Client-side optimistic update before the server block update packet arrives. */
    public void setClientStats(int eterna, int quanta, int arcana, boolean stable, boolean treasure) {
        this.eterna = Mth.clamp(eterna, 0, 100);
        this.quanta = Mth.clamp(quanta, 0, 100);
        this.arcana = Mth.clamp(arcana, 0, 100);
        this.stable = stable;
        this.treasure = treasure;
    }

    /** Compact change token for the open screen to notice updates from other players or chunk syncs. */
    public int statsRevisionHash() {
        int h = this.eterna;
        h = 31 * h + this.quanta;
        h = 31 * h + this.arcana;
        h = 31 * h + (this.stable ? 1 : 0);
        h = 31 * h + (this.treasure ? 1 : 0);
        return h;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.dark_enchanting.raven_dark_enchanter");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt(TAG_ETERNA, this.eterna);
        output.putInt(TAG_QUANTA, this.quanta);
        output.putInt(TAG_ARCANA, this.arcana);
        output.putBoolean(TAG_STABLE, this.stable);
        output.putBoolean(TAG_TREASURE, this.treasure);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.eterna = Mth.clamp(input.getIntOr(TAG_ETERNA, 0), 0, 100);
        this.quanta = Mth.clamp(input.getIntOr(TAG_QUANTA, 0), 0, 100);
        this.arcana = Mth.clamp(input.getIntOr(TAG_ARCANA, 0), 0, 100);
        this.stable = input.getBooleanOr(TAG_STABLE, false);
        this.treasure = input.getBooleanOr(TAG_TREASURE, false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
