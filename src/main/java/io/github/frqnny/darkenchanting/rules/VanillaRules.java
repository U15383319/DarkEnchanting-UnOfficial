package io.github.frqnny.darkenchanting.rules;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The Dark Enchanter's own rules: every enchantment up to its normal max level, priced by its rarity.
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
    public boolean isOffered(Enchantment enchantment) {
        return true;
    }

    @Override
    public int maxLevel(Enchantment enchantment) {
        return enchantment.getMaxLevel();
    }

    @Override
    public int unlockedLevel(Enchantment enchantment) {
        return enchantment.getMaxLevel();
    }

    @Override
    public boolean isTreasure(Enchantment enchantment) {
        return enchantment.isTreasureOnly();
    }

    @Override
    public float rarityWeight(Enchantment enchantment, boolean refund) {
        return enchantment.getRarity().getWeight();
    }

    @Override
    public float levelCostMultiplier(Enchantment enchantment, int level) {
        return 1.0F;
    }
}
