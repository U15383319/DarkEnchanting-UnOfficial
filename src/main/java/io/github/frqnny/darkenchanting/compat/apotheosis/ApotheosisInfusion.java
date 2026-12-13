package io.github.frqnny.darkenchanting.compat.apotheosis;

import dev.shadowsoffire.apothic_enchanting.table.EnchantingStatRegistry.Stats;
import dev.shadowsoffire.apothic_enchanting.table.EnchantmentTableStats;
import dev.shadowsoffire.apothic_enchanting.table.infusion.InfusionRecipe;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.rules.Infusion;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * An Apothic Enchanting infusion recipe at one Dark Enchanter. The recipe is chosen exactly like at Apothic
 * Enchanting's table, from the table's actual Eterna, Quanta and Arcana; only the payment differs (XP, no lapis).
 */
final class ApotheosisInfusion implements Infusion {
    private final InfusionRecipe recipe;
    private final float eterna;
    private final EnchantmentTableStats stats;
    private final boolean available;

    ApotheosisInfusion(InfusionRecipe recipe, float eterna, EnchantmentTableStats stats, boolean available) {
        this.recipe = recipe;
        this.eterna = eterna;
        this.stats = stats;
        this.available = available;
    }

    @Override
    public boolean isAvailable() {
        return this.available;
    }

    /**
     * Apothic Enchanting's table infuses from its top slot and takes the XP of three levels, counted down from the
     * recipe's Eterna level (in 1.21.1, 1 Eterna = 1 level).
     */
    @Override
    public int experienceCost() {
        int level = Math.round(Math.max(3.0F, this.recipe.getRequirements().eterna()));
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
        ItemStackTemplate outputTemplate = this.recipe.getOutput();
        ItemStack output = outputTemplate != null ? outputTemplate.create() : ItemStack.EMPTY;
        lines.add(output.isEmpty()
                ? Component.translatable("gui.dark_enchanting.infuse").withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.translatable("gui.dark_enchanting.infuse.into", output.getHoverName().copy().withStyle(output.getRarity().getStyleModifier()))
                .withStyle(ChatFormatting.LIGHT_PURPLE));

        Stats min = this.recipe.getRequirements();
        Stats max = this.recipe.getMaxRequirements();
        addRequirement(lines, "eterna", ChatFormatting.GREEN, min.eterna(), max.eterna(), this.eterna, "");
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
        return this.recipe.assemble(input.copy(), this.eterna, this.stats.quanta(), this.stats.arcana());
    }
}
