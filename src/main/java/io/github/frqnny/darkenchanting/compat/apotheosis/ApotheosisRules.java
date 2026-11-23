package io.github.frqnny.darkenchanting.compat.apotheosis;

import dev.shadowsoffire.apotheosis.ench.EnchModule;
import dev.shadowsoffire.apotheosis.ench.EnchantmentInfo;
import dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu;
import dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu.Arcana;
import dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu.TableStats;
import dev.shadowsoffire.apotheosis.ench.table.EnchantingStatRegistry;
import dev.shadowsoffire.apotheosis.ench.table.IEnchantableItem;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig.LevelGating;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * Dark Enchanter rules with Apotheosis' enchantment module. The table's Apotheosis stats are read from the same
 * shelf positions Apotheosis' own table uses (2 blocks away, bottom two layers), which are also part of the shrine's
 * inner ring. Their deterministic counterparts:
 * <ul>
 *     <li>Eterna (plus Quanta, in proportion to Rectification) is the enchanting power that unlocks levels, using
 *     each enchantment's Apotheosis power function and max level.</li>
 *     <li>Arcana makes rarer enchantments cheaper, using Apotheosis' Arcana rarity weights.</li>
 *     <li>Filtering Shelves hide enchantments; treasure enchantments need a Treasure Shelf; enchantments that
 *     Apotheosis marks as not discoverable are never offered.</li>
 *     <li>Clues have no meaning here: every enchantment is always visible.</li>
 * </ul>
 */
final class ApotheosisRules implements EnchantingRules {

    @Override
    public EnchantingContext createContext(@Nullable Level level, @Nullable BlockPos pos, ItemStack stack) {
        TableStats stats = level != null && pos != null
                ? ApothEnchantmentMenu.gatherStats(level, pos, stack.getEnchantmentValue())
                : new TableStats.Builder(stack.getEnchantmentValue()).build();
        return new Context(stats, stack);
    }

    @Override
    public boolean isExtraShrineBookshelf(BlockState state, Level level, BlockPos pos) {
        return !state.isAir() && EnchantingStatRegistry.getEterna(state, level, pos) > 0;
    }

    /** Highest rarity weight any Arcana tier gives {@code rarity}: the cheapest an enchantment can get. */
    private static float bestArcanaWeight(Enchantment.Rarity rarity) {
        float best = 0;
        for (Arcana tier : Arcana.values()) {
            best = Math.max(best, tier.getRarities()[rarity.ordinal()]);
        }
        return best;
    }

    static final class Context implements EnchantingContext {
        private final TableStats stats;
        private final Arcana arcana;
        private final int power;
        private final boolean treasureAllowed;
        private final Set<Enchantment> blacklist;
        private final Object2IntMap<Enchantment> unlockedCache = new Object2IntOpenHashMap<>();

        private final LevelGating gating = DarkEnchantingConfig.apotheosisLevelGating();
        private final boolean requireTreasureShelf = DarkEnchantingConfig.apotheosisRequireTreasureShelf();
        private final float maxArcanaDiscount = DarkEnchantingConfig.apotheosisMaxArcanaDiscount();
        private final float overLevelCostFactor = DarkEnchantingConfig.apotheosisOverLevelCostFactor();

        Context(TableStats stats, ItemStack stack) {
            this.stats = stats;
            this.arcana = Arcana.getForThreshold(stats.arcana());
            // Like Apotheosis' table: at least 1.5 Eterna (vanilla's level with no bookshelves), 1 Eterna = 2 levels.
            // Quanta randomly moves the level by up to +-Quanta% there; here only the share that Rectification makes
            // safe counts, as a fixed bonus.
            float eterna = Math.max(1.5F, stats.eterna());
            float quantaBonus = stats.quanta() / 100F * stats.rectification() / 100F;
            int maxPower = (int) (EnchantingStatRegistry.getAbsoluteMaxEterna() * 4);
            this.power = Mth.clamp(Math.round(eterna * 2 * (1 + quantaBonus)), 1, maxPower);
            this.treasureAllowed = stack.isEmpty() ? stats.treasure() : ((IEnchantableItem) stack.getItem()).isTreasureAllowed(stack, stats.treasure());
            this.blacklist = stats.blacklist();
        }

        TableStats stats() {
            return this.stats;
        }

        int power() {
            return this.power;
        }

        @Override
        public boolean isOffered(Enchantment enchantment) {
            EnchantmentInfo info = EnchModule.getEnchInfo(enchantment);
            if (!info.isDiscoverable() || this.blacklist.contains(enchantment)) {
                return false;
            }
            return !(this.requireTreasureShelf && info.isTreasure() && !this.treasureAllowed);
        }

        @Override
        public int maxLevel(Enchantment enchantment) {
            return EnchModule.getEnchInfo(enchantment).getMaxLevel();
        }

        @Override
        public int unlockedLevel(Enchantment enchantment) {
            if (this.unlockedCache.containsKey(enchantment)) {
                return this.unlockedCache.getInt(enchantment);
            }
            int unlocked = this.computeUnlockedLevel(enchantment);
            this.unlockedCache.put(enchantment, unlocked);
            return unlocked;
        }

        private int computeUnlockedLevel(Enchantment enchantment) {
            EnchantmentInfo info = EnchModule.getEnchInfo(enchantment);
            int max = info.getMaxLevel();
            if (this.gating == LevelGating.NONE) {
                return max;
            }

            // Like Apotheosis' table: the highest level whose minimum power the table reaches.
            int reachable = 0;
            for (int level = max; level >= enchantment.getMinLevel(); level--) {
                if (info.getMinPower(level) <= this.power) {
                    reachable = level;
                    break;
                }
            }

            if (this.gating == LevelGating.BEYOND_VANILLA) {
                return Math.max(Math.min(enchantment.getMaxLevel(), max), reachable);
            }
            return reachable;
        }

        @Override
        public boolean isTreasure(Enchantment enchantment) {
            return EnchModule.getEnchInfo(enchantment).isTreasure();
        }

        @Override
        public float rarityWeight(Enchantment enchantment, boolean refund) {
            Enchantment.Rarity rarity = enchantment.getRarity();
            float vanilla = rarity.getWeight();
            if (this.maxArcanaDiscount <= 0) {
                return vanilla;
            }
            // Refunds are priced at the best Arcana any table can have, so they never exceed what buying cost.
            float arcanaWeight = refund ? bestArcanaWeight(rarity) : this.arcana.getRarities()[rarity.ordinal()];
            // The cost formula multiplies by (11 - weight); keep at least (1 - maxArcanaDiscount) of the normal cost.
            float cap = 11F - (11F - vanilla) * (1F - this.maxArcanaDiscount);
            return Math.min(Math.max(vanilla, arcanaWeight), Math.max(vanilla, cap));
        }

        @Override
        public float levelCostMultiplier(Enchantment enchantment, int level) {
            int normalMax = enchantment.getMaxLevel();
            return level <= normalMax ? 1.0F : 1.0F + (level - normalMax) * this.overLevelCostFactor;
        }
    }
}
