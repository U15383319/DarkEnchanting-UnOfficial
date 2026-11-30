package io.github.frqnny.darkenchanting.rules;

import io.github.frqnny.darkenchanting.util.TagUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The Dark Enchanter's own rules: every enchantment up to its normal max level, priced by its weight.
 */
public final class VanillaRules implements EnchantingRules, EnchantingContext {
    public static final VanillaRules INSTANCE = new VanillaRules();

    private VanillaRules() {
    }

    @Override
    public EnchantingContext createContext(@Nullable Level level, @Nullable BlockPos pos, ItemStack stack) {
        return this;
    }

    @Override
    public boolean isExtraShrineBookshelf(BlockState state, Level level, BlockPos pos) {
        return false;
    }

    @Override
    public boolean isOffered(Holder<Enchantment> enchantment) {
        return true;
    }

    @Override
    public int maxLevel(Holder<Enchantment> enchantment) {
        return enchantment.value().getMaxLevel();
    }

    @Override
    public int unlockedLevel(Holder<Enchantment> enchantment) {
        return enchantment.value().getMaxLevel();
    }

    @Override
    public boolean isTreasure(Holder<Enchantment> enchantment) {
        return TagUtils.isTreasure(enchantment);
    }

    @Override
    public float rarityWeight(Holder<Enchantment> enchantment, boolean refund) {
        return enchantment.value().getWeight();
    }

    @Override
    public float levelCostMultiplier(Holder<Enchantment> enchantment, int level) {
        return 1.0F;
    }
}
