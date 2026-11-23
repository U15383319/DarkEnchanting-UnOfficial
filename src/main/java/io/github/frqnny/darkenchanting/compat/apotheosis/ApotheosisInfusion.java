package io.github.frqnny.darkenchanting.compat.apotheosis;

import dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu.TableStats;
import dev.shadowsoffire.apotheosis.ench.table.EnchantingRecipe;
import dev.shadowsoffire.apotheosis.ench.table.EnchantingStatRegistry.Stats;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.rules.Infusion;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * An Apotheosis enchanting recipe ("Infusion") at one Dark Enchanter. The recipe is chosen exactly like at Apotheosis'
 * table, from the table's actual Eterna, Quanta and Arcana; only the payment differs (XP, no lapis).
 */
final class ApotheosisInfusion implements Infusion {
    private final EnchantingRecipe recipe;
    private final TableStats stats;
    private final boolean available;

    ApotheosisInfusion(EnchantingRecipe recipe, TableStats stats, boolean available) {
        this.recipe = recipe;
        this.stats = stats;
        this.available = available;
    }

    @Override
    public boolean isAvailable() {
        return this.available;
    }

    /**
     * Apotheosis' table infuses from its top slot and takes the XP of three levels, counted down from the level its
     * Eterna stands for (1 Eterna = 2 levels). Here the recipe's own Eterna requirement sets that level, so the price
     * does not depend on how far the table exceeds it.
     */
    @Override
    public int experienceCost() {
        int level = Math.round(Math.max(1.5F, this.recipe.getRequirements().eterna()) * 2);
        int xp = 0;
        for (int i = 0; i < 3; i++) {
            xp += xpToReach(level - i);
        }
        return Math.round(xp * DarkEnchantingConfig.apotheosisInfusionCostFactor());
    }

    /** XP needed to go from {@code level - 1} to {@code level} (vanilla's experience bar). */
    static int xpToReach(int level) {
        int from = level - 1;
        if (from < 0) {
            return 0;
        } else if (from >= 30) {
            return 112 + (from - 30) * 9;
        } else if (from >= 15) {
            return 37 + (from - 15) * 5;
        }
        return 7 + from * 2;
    }

    @Override
    public List<Component> describe() {
        List<Component> lines = new ArrayList<>();
        ItemStack output = this.recipe.getOutput();
        lines.add(output.isEmpty()
                ? Component.translatable("gui.dark_enchanting.infuse").withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.translatable("gui.dark_enchanting.infuse.into", output.getHoverName().copy().withStyle(output.getRarity().getStyleModifier()))
                .withStyle(ChatFormatting.LIGHT_PURPLE));

        Stats min = this.recipe.getRequirements();
        Stats max = this.recipe.getMaxRequirements();
        addRequirement(lines, "eterna", ChatFormatting.GREEN, min.eterna(), max.eterna(), this.stats.eterna(), "");
        addRequirement(lines, "quanta", ChatFormatting.RED, min.quanta(), max.quanta(), this.stats.quanta(), "%");
        addRequirement(lines, "arcana", ChatFormatting.DARK_PURPLE, min.arcana(), max.arcana(), this.stats.arcana(), "%");
        return lines;
    }

    /** One requirement line, gray when the table meets it and red when not; nothing when there is no requirement. */
    private static void addRequirement(List<Component> lines, String stat, ChatFormatting color, float min, float max, float value, String unit) {
        boolean hasMin = min > 0;
        boolean hasMax = max > -1;
        if (!hasMin && !hasMax) {
            return;
        }
        Component name = ApotheosisRules.Context.statName(stat, color);
        String minText = ApotheosisRules.Context.format(min) + unit;
        String maxText = ApotheosisRules.Context.format(max) + unit;
        Component line;
        if (hasMin && hasMax) {
            line = Component.translatable("gui.dark_enchanting.infuse.range", name, minText, maxText);
        } else if (hasMax) {
            line = Component.translatable("gui.dark_enchanting.infuse.at_most", name, maxText);
        } else {
            line = Component.translatable("gui.dark_enchanting.infuse.at_least", name, minText);
        }
        boolean met = value >= min && (!hasMax || value <= max);
        lines.add(line.copy().withStyle(met ? ChatFormatting.GRAY : ChatFormatting.RED));
    }

    @Override
    public ItemStack assemble(ItemStack input) {
        return this.recipe.assemble(input.copy(), this.stats.eterna(), this.stats.quanta(), this.stats.arcana());
    }
}
