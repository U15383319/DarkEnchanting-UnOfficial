package io.github.frqnny.darkenchanting.compat.apotheosis;

import dev.shadowsoffire.apothic_enchanting.ApothicEnchanting;
import dev.shadowsoffire.apothic_enchanting.Ench;
import dev.shadowsoffire.apothic_enchanting.EnchantmentInfo;
import dev.shadowsoffire.apothic_enchanting.table.Arcana;
import dev.shadowsoffire.apothic_enchanting.table.EnchantingStatRegistry;
import dev.shadowsoffire.apothic_enchanting.table.EnchantmentTableStats;
import dev.shadowsoffire.apothic_enchanting.table.infusion.InfusionRecipe;
import io.github.frqnny.darkenchanting.blockentity.RavenDarkEnchanterBlockEntity;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig.LevelGating;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import io.github.frqnny.darkenchanting.rules.Infusion;
import io.github.frqnny.darkenchanting.util.TagUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Dark Enchanter rules with Apothic Enchanting (1.21.1). The table's stats are read from the same shelf positions
 * Apothic Enchanting's own table uses (2 blocks away, bottom two layers), which are also part of the shrine's inner
 * ring. Their deterministic counterparts:
 * <ul>
 *     <li>Eterna (0..100, 1 Eterna = 1 level), plus Quanta when Quantic Stability is active, is the enchanting power
 *     that unlocks levels using each enchantment's Apothic power function and max level.</li>
 *     <li>Arcana makes rarer enchantments cheaper, using Apothic Enchanting's Arcana weight adjustment.</li>
 *     <li>Filtering Shelves hide enchantments; treasure enchantments need a Treasure Shelf; enchantments outside
 *     both {@code #minecraft:in_enchanting_table} and {@code #minecraft:treasure} are never offered.</li>
 * </ul>
 */
final class ApotheosisRules implements EnchantingRules {
    private static final float MAX_ETERNA = 100.0F;
    private static final int MAX_POWER = 200;

    @Override
    public EnchantingContext createContext(@Nullable Level level, @Nullable BlockPos pos, ItemStack stack) {
        return createContext(level, pos, stack, null);
    }

    @Override
    public EnchantingContext createContext(@Nullable Level level, @Nullable BlockPos pos, ItemStack stack, @Nullable Player player) {
        EnchantmentTableStats stats = level != null && pos != null
                ? EnchantmentTableStats.gatherStats(level, pos)
                : EnchantmentTableStats.vanilla(0);
        if (level != null && pos != null && level.getBlockEntity(pos) instanceof RavenDarkEnchanterBlockEntity raven) {
            stats = new EnchantmentTableStats(
                    raven.getEterna(),
                    raven.getQuanta(),
                    raven.getArcana(),
                    stats.clues(),
                    stats.blacklist(),
                    raven.isTreasure(),
                    raven.isStable());
        }
        boolean hasMaxEterna = player != null && player.getAttributes().hasAttribute(Ench.Attributes.MAX_ETERNA);
        float maxEterna = hasMaxEterna
                ? (float) player.getAttributeValue(Ench.Attributes.MAX_ETERNA)
                : MAX_ETERNA;
        float effectiveEterna = hasMaxEterna ? stats.eterna(player) : stats.tableEterna();
        return new Context(stats, effectiveEterna, maxEterna, pos != null ? level : null);
    }

    @Override
    public boolean supportsTableStats() {
        return true;
    }

    @Override
    public int maxPlayerEterna(@Nullable Player player) {
        if (player != null && player.getAttributes().hasAttribute(Ench.Attributes.MAX_ETERNA)) {
            return Mth.clamp((int) player.getAttributeValue(Ench.Attributes.MAX_ETERNA), 0, (int) MAX_ETERNA);
        }
        return (int) MAX_ETERNA;
    }

    @Override
    public boolean isExtraShrineBookshelf(BlockState state, Level level, BlockPos pos) {
        return !state.isAir() && EnchantingStatRegistry.getEterna(state, level, pos) > 0;
    }

    @Override
    public boolean isInfusionInput(Level level, ItemStack stack) {
        return !stack.isEmpty() && InfusionRecipe.findItemMatch(level, stack) != null;
    }

    /** Highest rarity weight any Arcana tier gives {@code vanillaWeight}: the cheapest an enchantment can get. */
    private static float bestArcanaWeight(int vanillaWeight) {
        float best = vanillaWeight;
        for (Arcana tier : Arcana.values()) {
            best = Math.max(best, tier.adjustWeight(vanillaWeight));
        }
        return best;
    }

    static final class Context implements EnchantingContext {
        private final EnchantmentTableStats stats;
        private final float eterna;
        private final float maxEterna;
        @Nullable
        private final Level level;
        private final Arcana arcana;
        private final int power;
        private final float quantaBonus;
        private final boolean treasureAllowed;
        private final Set<Holder<Enchantment>> blacklist;
        private final Object2IntMap<Holder<Enchantment>> unlockedCache = new Object2IntOpenHashMap<>();

        private final LevelGating gating = DarkEnchantingConfig.apotheosisLevelGating();
        private final boolean requireTreasureShelf = DarkEnchantingConfig.apotheosisRequireTreasureShelf();
        private final float maxArcanaDiscount = DarkEnchantingConfig.apotheosisMaxArcanaDiscount();
        private final float overLevelCostFactor = DarkEnchantingConfig.apotheosisOverLevelCostFactor();

        Context(EnchantmentTableStats stats, float effectiveEterna, float maxEterna, @Nullable Level level) {
            this.stats = stats;
            this.eterna = effectiveEterna;
            this.maxEterna = maxEterna;
            this.level = level;
            this.arcana = Arcana.getForThreshold(stats.arcana());
            // In 1.21.1 Apothic Enchanting, 1 Eterna = 1 level (minimum 3 without shelves).
            // Quanta only gives a guaranteed positive bonus when Quantic Stability is active.
            float eternaLevel = Math.max(3.0F, effectiveEterna);
            this.quantaBonus = stats.stable() ? stats.quanta() / 100F : 0F;
            this.power = Mth.clamp(Math.round(eternaLevel * (1F + this.quantaBonus)), 1, MAX_POWER);
            this.treasureAllowed = stats.treasure();
            this.blacklist = stats.blacklist();
        }

        private static boolean isDiscoverable(Holder<Enchantment> enchantment) {
            return enchantment.is(EnchantmentTags.IN_ENCHANTING_TABLE) || enchantment.is(EnchantmentTags.TREASURE);
        }

        private boolean needsTreasureShelf(Holder<Enchantment> enchantment) {
            return this.requireTreasureShelf
                    && enchantment.is(EnchantmentTags.TREASURE)
                    && !enchantment.is(EnchantmentTags.IN_ENCHANTING_TABLE)
                    && !this.treasureAllowed;
        }

        @Override
        public boolean isOffered(Holder<Enchantment> enchantment) {
            if (!isDiscoverable(enchantment) || this.blacklist.contains(enchantment)) {
                return false;
            }
            return !this.needsTreasureShelf(enchantment);
        }

        @Override
        public int maxLevel(Holder<Enchantment> enchantment) {
            return ApothicEnchanting.getEnchInfo(enchantment).getMaxLevel(enchantment);
        }

        @Override
        public int unlockedLevel(Holder<Enchantment> enchantment) {
            if (this.unlockedCache.containsKey(enchantment)) {
                return this.unlockedCache.getInt(enchantment);
            }
            int unlocked = this.computeUnlockedLevel(enchantment);
            this.unlockedCache.put(enchantment, unlocked);
            return unlocked;
        }

        private int computeUnlockedLevel(Holder<Enchantment> enchantment) {
            EnchantmentInfo info = ApothicEnchanting.getEnchInfo(enchantment);
            int max = info.getMaxLevel(enchantment);
            if (this.gating == LevelGating.NONE) {
                return max;
            }

            int reachable = 0;
            for (int level = max; level >= enchantment.value().getMinLevel(); level--) {
                if (info.getMinPower(level, enchantment) <= this.power) {
                    reachable = level;
                    break;
                }
            }

            if (this.gating == LevelGating.BEYOND_VANILLA) {
                return Math.max(Math.min(enchantment.value().getMaxLevel(), max), reachable);
            }
            return reachable;
        }

        @Override
        public boolean isTreasure(Holder<Enchantment> enchantment) {
            return TagUtils.isTreasure(enchantment);
        }

        @Override
        public float rarityWeight(Holder<Enchantment> enchantment, boolean refund) {
            int vanilla = enchantment.value().getWeight();
            if (this.maxArcanaDiscount <= 0) {
                return vanilla;
            }
            // Refunds are priced at the best Arcana any table can have, so they never exceed what buying cost.
            float arcanaWeight = refund ? bestArcanaWeight(vanilla) : this.arcana.adjustWeight(vanilla);
            // The cost formula multiplies by (11 - weight); keep at least (1 - maxArcanaDiscount) of the normal cost.
            float cap = 11F - (11F - vanilla) * (1F - this.maxArcanaDiscount);
            return Math.min(Math.max(vanilla, arcanaWeight), Math.max(vanilla, cap));
        }

        @Override
        public float levelCostMultiplier(Holder<Enchantment> enchantment, int level) {
            int normalMax = enchantment.value().getMaxLevel();
            return level <= normalMax ? 1.0F : 1.0F + (level - normalMax) * this.overLevelCostFactor;
        }

        @Override
        public List<Component> describeTable() {
            Component stabilityValue = this.stats.stable()
                    ? CommonComponents.GUI_YES.copy().withStyle(ChatFormatting.GREEN)
                    : CommonComponents.GUI_NO.copy().withStyle(ChatFormatting.GRAY);
            return List.of(
                    Component.translatable("gui.dark_enchanting.apotheosis.table_stats").withStyle(ChatFormatting.DARK_AQUA),
                    Component.translatable("gui.dark_enchanting.apotheosis.eterna", statName("eterna", ChatFormatting.GREEN),
                            format(this.eterna), format(this.maxEterna)),
                    Component.translatable("gui.dark_enchanting.apotheosis.percent", statName("quanta", ChatFormatting.RED), format(this.stats.quanta())),
                    Component.translatable("gui.dark_enchanting.apotheosis.percent", statName("arcana", ChatFormatting.DARK_PURPLE), format(this.stats.arcana())),
                    Component.translatable("gui.dark_enchanting.apotheosis.boolean", statName("stability", ChatFormatting.YELLOW), stabilityValue));
        }

        @Override
        @Nullable
        public Component levelHint(Holder<Enchantment> enchantment, int ownedLevel) {
            if (!isDiscoverable(enchantment)) {
                return Component.translatable("gui.dark_enchanting.apotheosis.not_discoverable");
            }
            if (this.blacklist.contains(enchantment)) {
                return Component.translatable("gui.dark_enchanting.apotheosis.filtered", Component.translatable("block.apothic_enchanting.filtering_shelf"));
            }
            if (this.needsTreasureShelf(enchantment)) {
                return Component.translatable("gui.dark_enchanting.apotheosis.needs_treasure_shelf", Component.translatable("block.apothic_enchanting.treasure_shelf"));
            }

            EnchantmentInfo info = ApothicEnchanting.getEnchInfo(enchantment);
            int next = Math.max(this.unlockedLevel(enchantment), ownedLevel) + 1;
            if (this.gating == LevelGating.NONE || next > info.getMaxLevel(enchantment)) {
                return null;
            }
            // Eterna needed for the next level's minimum power (power = Eterna * (1 + Quanta bonus)).
            float needed = info.getMinPower(next, enchantment) / (1F + this.quantaBonus);
            MutableComponent hint = Component.translatable("gui.dark_enchanting.apotheosis.needs_eterna",
                    Component.translatableWithFallback("enchantment.level." + next, String.valueOf(next)),
                    format(needed), statName("eterna", ChatFormatting.GREEN));
            if (needed > MAX_ETERNA) {
                hint.append(CommonComponents.NEW_LINE).append(Component.translatable("gui.dark_enchanting.apotheosis.above_max_eterna",
                        statName("quanta", ChatFormatting.RED), statName("stability", ChatFormatting.YELLOW)).withStyle(ChatFormatting.GRAY));
            }
            return hint;
        }

        @Override
        @Nullable
        public Infusion findInfusion(ItemStack stack) {
            if (this.level == null || stack.isEmpty()) {
                return null;
            }
            InfusionRecipe match = InfusionRecipe.findMatch(this.level, stack, this.eterna, this.stats.quanta(), this.stats.arcana());
            if (match != null) {
                return new ApotheosisInfusion(match, this.eterna, this.stats, true);
            }
            InfusionRecipe recipe = InfusionRecipe.findItemMatch(this.level, stack);
            return recipe == null ? null : new ApotheosisInfusion(recipe, this.eterna, this.stats, false);
        }

        /** Apothic Enchanting's own name for a stat, in the colour its table uses. */
        static Component statName(String stat, ChatFormatting color) {
            return Component.translatable("gui.apothic_enchanting.enchant." + stat).withStyle(color);
        }

        /** One decimal, without a trailing ".0". */
        static String format(float value) {
            String text = String.format(Locale.ROOT, "%.1f", value);
            return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
        }
    }
}
