package io.github.frqnny.darkenchanting.client.gui;

import io.github.frqnny.darkenchanting.util.TagUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.function.IntConsumer;

/**
 * Discrete 0..maxLevel slider for a single enchantment.
 */
public class EnchantmentSlider extends AbstractSliderButton {
    public final Holder<Enchantment> enchantment;
    private final int maxLevel;
    private final boolean treasure;
    private final IntConsumer onLevelChanged;
    private int level;

    /**
     * @param maxLevel highest selectable level (see EnchantingUtils#getSelectableMaxLevel)
     * @param treasure whether to show the name as a treasure enchantment
     */
    public EnchantmentSlider(int x, int y, int width, int height, Holder<Enchantment> enchantment, int level, int maxLevel, boolean treasure, IntConsumer onLevelChanged) {
        super(x, y, width, height, Component.empty(), toValue(level, maxLevel));
        this.enchantment = enchantment;
        this.maxLevel = maxLevel;
        this.treasure = treasure;
        this.onLevelChanged = onLevelChanged;
        this.level = level;
        this.updateMessage();
    }

    private static double toValue(int level, int maxLevel) {
        return maxLevel <= 0 ? 0.0D : Math.min(1.0D, Math.max(0.0D, (double) level / (double) maxLevel));
    }

    public static Component getLabel(Holder<Enchantment> enchantment, int level, boolean treasure) {
        MutableComponent text = enchantment.value().description().copy();
        if (TagUtils.isCurse(enchantment)) {
            text.withStyle(ChatFormatting.RED);
        } else if (treasure) {
            text.withStyle(ChatFormatting.BLUE);
        } else {
            text.withStyle(ChatFormatting.GRAY);
        }

        if (level > 0) {
            // Vanilla only translates levels 1-10; higher levels (e.g. with Apothic Enchanting) fall back to the number.
            text.append(" ").append(Component.translatableWithFallback("enchantment.level." + level, String.valueOf(level)));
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
            this.setMessage(getLabel(this.enchantment, this.level, this.treasure));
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
