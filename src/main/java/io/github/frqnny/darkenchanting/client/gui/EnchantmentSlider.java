package io.github.frqnny.darkenchanting.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.IntConsumer;

/**
 * Discrete 0..maxLevel slider for a single enchantment. Replaces LibGui's WLabeledSlider.
 */
public class EnchantmentSlider extends AbstractSliderButton {
    public final Enchantment enchantment;
    private final int maxLevel;
    private final boolean treasure;
    private final IntConsumer onLevelChanged;
    private int level;

    /**
     * @param maxLevel highest selectable level (see EnchantingUtils#getSelectableMaxLevel)
     * @param treasure whether to show the name as a treasure enchantment
     */
    public EnchantmentSlider(int x, int y, int width, int height, Enchantment enchantment, int level, int maxLevel, boolean treasure, IntConsumer onLevelChanged) {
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

    public static Component getLabel(Enchantment enchantment, int level, boolean treasure) {
        MutableComponent text = Component.translatable(enchantment.getDescriptionId());
        if (enchantment.isCurse()) {
            text.withStyle(ChatFormatting.RED);
        } else if (treasure) {
            text.withStyle(ChatFormatting.BLUE);
        } else {
            text.withStyle(ChatFormatting.GRAY);
        }

        if (level > 0) {
            // Vanilla only translates levels 1-10; higher levels (e.g. with Apotheosis) fall back to the number.
            text.append(" ").append(Component.translatableWithFallback("enchantment.level." + level, String.valueOf(level)));
        }

        return text;
    }

    /**
     * Looks up a localized description for {@code enchantment} using the standard Enchantment Descriptions
     * ({@code enchantment.<ns>.<path>.desc}) and {@code .description} language keys, returning null when absent.
     */
    @Nullable
    public static Component getDescription(Enchantment enchantment) {
        String key = findDescriptionKey(enchantment);
        return key != null ? Component.translatable(key).withStyle(ChatFormatting.GRAY) : null;
    }

    @Nullable
    private static String findDescriptionKey(Enchantment enchantment) {
        ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
        String primary = id != null ? Util.makeDescriptionId("enchantment", id) : null;
        String found = existingDescKey(primary);
        if (found != null) {
            return found;
        }
        String descId = enchantment.getDescriptionId();
        if (!descId.equals(primary)) {
            return existingDescKey(descId);
        }
        return null;
    }

    @Nullable
    private static String existingDescKey(@Nullable String baseKey) {
        if (baseKey == null) {
            return null;
        }
        if (I18n.exists(baseKey + ".desc")) {
            return baseKey + ".desc";
        }
        if (I18n.exists(baseKey + ".description")) {
            return baseKey + ".description";
        }
        return null;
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
