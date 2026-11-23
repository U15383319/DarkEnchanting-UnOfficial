package io.github.frqnny.darkenchanting.compat.apotheosis;

import dev.shadowsoffire.apotheosis.ench.EnchModule;
import dev.shadowsoffire.apotheosis.ench.EnchantmentInfo;
import dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu;
import dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu.Arcana;
import dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu.TableStats;
import dev.shadowsoffire.apotheosis.ench.table.EnchantingRecipe;
import dev.shadowsoffire.apotheosis.ench.table.EnchantingStatRegistry;
import dev.shadowsoffire.apotheosis.ench.table.IEnchantableItem;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig.LevelGating;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import io.github.frqnny.darkenchanting.rules.Infusion;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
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
        return new Context(stats, stack, pos != null ? level : null);
    }

    @Override
    public boolean isExtraShrineBookshelf(BlockState state, Level level, BlockPos pos) {
        return !state.isAir() && EnchantingStatRegistry.getEterna(state, level, pos) > 0;
    }

    @Override
    public boolean isInfusionInput(Level level, ItemStack stack) {
        return !stack.isEmpty() && EnchantingRecipe.findItemMatch(level, stack) != null;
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
        @Nullable
        private final Level level;
        private final Arcana arcana;
        private final int power;
        private final float quantaBonus;
        private final boolean treasureAllowed;
        private final Set<Enchantment> blacklist;
        private final Object2IntMap<Enchantment> unlockedCache = new Object2IntOpenHashMap<>();

        private final LevelGating gating = DarkEnchantingConfig.apotheosisLevelGating();
        private final boolean requireTreasureShelf = DarkEnchantingConfig.apotheosisRequireTreasureShelf();
        private final float maxArcanaDiscount = DarkEnchantingConfig.apotheosisMaxArcanaDiscount();
        private final float overLevelCostFactor = DarkEnchantingConfig.apotheosisOverLevelCostFactor();

        Context(TableStats stats, ItemStack stack, @Nullable Level level) {
            this.stats = stats;
            this.level = level;
            this.arcana = Arcana.getForThreshold(stats.arcana());
            // Like Apotheosis' table: at least 1.5 Eterna (vanilla's level with no bookshelves), 1 Eterna = 2 levels.
            // Quanta randomly moves the level by up to +-Quanta% there; here only the share that Rectification makes
            // safe counts, as a fixed bonus.
            float eterna = Math.max(1.5F, stats.eterna());
            this.quantaBonus = stats.quanta() / 100F * stats.rectification() / 100F;
            int maxPower = (int) (EnchantingStatRegistry.getAbsoluteMaxEterna() * 4);
            this.power = Mth.clamp(Math.round(eterna * 2 * (1 + this.quantaBonus)), 1, maxPower);
            this.treasureAllowed = stack.isEmpty() ? stats.treasure() : ((IEnchantableItem) stack.getItem()).isTreasureAllowed(stack, stats.treasure());
            this.blacklist = stats.blacklist();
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

        @Override
        public List<Component> describeTable() {
            return List.of(
                    Component.translatable("gui.dark_enchanting.apotheosis.table_stats").withStyle(ChatFormatting.DARK_AQUA),
                    Component.translatable("gui.dark_enchanting.apotheosis.eterna", statName("eterna", ChatFormatting.GREEN),
                            format(this.stats.eterna()), format(EnchantingStatRegistry.getAbsoluteMaxEterna())),
                    Component.translatable("gui.dark_enchanting.apotheosis.percent", statName("quanta", ChatFormatting.RED), format(this.stats.quanta())),
                    Component.translatable("gui.dark_enchanting.apotheosis.percent", statName("arcana", ChatFormatting.DARK_PURPLE), format(this.stats.arcana())),
                    Component.translatable("gui.dark_enchanting.apotheosis.percent", statName("rectification", ChatFormatting.YELLOW), format(this.stats.rectification())));
        }

        @Override
        @Nullable
        public Component levelHint(Enchantment enchantment, int ownedLevel) {
            EnchantmentInfo info = EnchModule.getEnchInfo(enchantment);
            // Not offered: the enchantment is only listed because it is on the item.
            if (!info.isDiscoverable()) {
                return Component.translatable("gui.dark_enchanting.apotheosis.not_discoverable");
            }
            if (this.blacklist.contains(enchantment)) {
                return Component.translatable("gui.dark_enchanting.apotheosis.filtered", Component.translatable("block.apotheosis.filtering_shelf"));
            }
            if (this.requireTreasureShelf && info.isTreasure() && !this.treasureAllowed) {
                return Component.translatable("gui.dark_enchanting.apotheosis.needs_treasure_shelf", Component.translatable("block.apotheosis.treasure_shelf"));
            }

            int next = Math.max(this.unlockedLevel(enchantment), ownedLevel) + 1;
            if (this.gating == LevelGating.NONE || next > info.getMaxLevel()) {
                return null;
            }
            // Eterna needed for the next level's minimum power (power = 2 * Eterna * (1 + Quanta bonus)).
            float needed = info.getMinPower(next) / (2F * (1F + this.quantaBonus));
            MutableComponent hint = Component.translatable("gui.dark_enchanting.apotheosis.needs_eterna",
                    Component.translatableWithFallback("enchantment.level." + next, String.valueOf(next)),
                    format(needed), statName("eterna", ChatFormatting.GREEN));
            if (needed > EnchantingStatRegistry.getAbsoluteMaxEterna()) {
                hint.append(CommonComponents.NEW_LINE).append(Component.translatable("gui.dark_enchanting.apotheosis.above_max_eterna",
                        statName("quanta", ChatFormatting.RED), statName("rectification", ChatFormatting.YELLOW)).withStyle(ChatFormatting.GRAY));
            }
            return hint;
        }

        @Override
        @Nullable
        public Infusion findInfusion(ItemStack stack) {
            if (this.level == null || stack.isEmpty()) {
                return null;
            }
            // Same recipe choice as Apotheosis' table, from the table's actual stats.
            EnchantingRecipe match = EnchantingRecipe.findMatch(this.level, stack, this.stats.eterna(), this.stats.quanta(), this.stats.arcana());
            if (match != null) {
                return new ApotheosisInfusion(match, this.stats, true);
            }
            EnchantingRecipe recipe = EnchantingRecipe.findItemMatch(this.level, stack);
            return recipe == null ? null : new ApotheosisInfusion(recipe, this.stats, false);
        }

        /** Apotheosis' own name for a stat, in the colour its table uses. */
        static Component statName(String stat, ChatFormatting color) {
            return Component.translatable("gui.apotheosis.enchant." + stat).withStyle(color);
        }

        /** One decimal, without a trailing ".0". */
        static String format(float value) {
            String text = String.format(Locale.ROOT, "%.1f", value);
            return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
        }
    }
}
