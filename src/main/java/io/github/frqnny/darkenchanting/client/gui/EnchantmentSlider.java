package io.github.frqnny.darkenchanting.client.gui;

import net.minecraft.client.gui.widget.AbstractSlider;
import net.minecraft.client.resources.I18n;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

import java.util.function.IntConsumer;

/**
 * Discrete 0..maxLevel slider for a single enchantment. Replaces LibGui's WLabeledSlider.
 */
public class EnchantmentSlider extends AbstractSlider {
    public final Enchantment enchantment;
    private final int maxLevel;
    private final IntConsumer onLevelChanged;
    private int level;

    public EnchantmentSlider(int x, int y, int width, int height, Enchantment enchantment, int level, int maxLevel, IntConsumer onLevelChanged) {
        super(x, y, width, height, StringTextComponent.EMPTY, toValue(level, maxLevel));
        this.enchantment = enchantment;
        this.maxLevel = maxLevel;
        this.onLevelChanged = onLevelChanged;
        this.level = level;
        this.updateMessage();
    }

    private static double toValue(int level, int maxLevel) {
        return maxLevel <= 0 ? 0.0D : Math.min(1.0D, Math.max(0.0D, (double) level / (double) maxLevel));
    }

    public static ITextComponent getLabel(Enchantment enchantment, int level) {
        IFormattableTextComponent text = new TranslationTextComponent(enchantment.getDescriptionId());
        if (enchantment.isCurse()) {
            text.withStyle(TextFormatting.RED);
        } else if (enchantment.isTreasureOnly()) {
            text.withStyle(TextFormatting.BLUE);
        } else {
            text.withStyle(TextFormatting.GRAY);
        }

        if (level > 0) {
            String key = "enchantment.level." + level;
            ITextComponent levelText = I18n.exists(key)
                    ? new TranslationTextComponent(key)
                    : new StringTextComponent(Integer.toString(level));
            text.append(" ").append(levelText);
        }

        return text;
    }

    public int getLevel() {
        return this.level;
    }

    @Override
    protected void updateMessage() {
        // enchantment is still null while the super constructor runs
        if (this.enchantment != null) {
            this.setMessage(getLabel(this.enchantment, this.level));
        }
    }

    @Override
    protected void applyValue() {
        int newLevel = (int) Math.round(this.value * this.maxLevel);
        this.value = toValue(newLevel, this.maxLevel);
        if (newLevel != this.level) {
            this.level = newLevel;
            this.onLevelChanged.accept(newLevel);
        }
    }
}
