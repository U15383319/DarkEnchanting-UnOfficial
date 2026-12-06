package io.github.frqnny.darkenchanting.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.function.IntConsumer;

/**
 * Discrete 0..maxLevel slider for a single enchantment. Replaces LibGui's WLabeledSlider.
 */
public class EnchantmentSlider extends AbstractSliderButton {
    public final Enchantment enchantment;
    private final int maxLevel;
    private final IntConsumer onLevelChanged;
    private int level;

    public EnchantmentSlider(int x, int y, int width, int height, Enchantment enchantment, int level, int maxLevel, IntConsumer onLevelChanged) {
        super(x, y, width, height, TextComponent.EMPTY, toValue(level, maxLevel));
        this.enchantment = enchantment;
        this.maxLevel = maxLevel;
        this.onLevelChanged = onLevelChanged;
        this.level = level;
        this.updateMessage();
    }

    private static double toValue(int level, int maxLevel) {
        return maxLevel <= 0 ? 0.0D : Math.min(1.0D, Math.max(0.0D, (double) level / (double) maxLevel));
    }

    public static Component getLabel(Enchantment enchantment, int level) {
        MutableComponent text = new TranslatableComponent(enchantment.getDescriptionId());
        if (enchantment.isCurse()) {
            text.withStyle(ChatFormatting.RED);
        } else if (enchantment.isTreasureOnly()) {
            text.withStyle(ChatFormatting.BLUE);
        } else {
            text.withStyle(ChatFormatting.GRAY);
        }

        if (level > 0) {
            String key = "enchantment.level." + level;
            text.append(" ").append(I18n.exists(key) ? new TranslatableComponent(key) : new TextComponent(String.valueOf(level)));
        }

        return text;
    }

    /**
     * Looks up a localized enchantment description using the community convention
     * ({@code enchantment.<namespace>.<path>.desc}, falling back to {@code .description}),
     * matching mods such as Enchantment Descriptions without requiring a hard dependency.
     */
    @Nullable
    public static Component getDescription(Enchantment enchantment) {
        ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
        String key = findDescriptionKey(id != null ? Util.makeDescriptionId("enchantment", id) : null);
        if (key == null) {
            key = findDescriptionKey(enchantment.getDescriptionId());
        }
        return key != null ? new TranslatableComponent(key).withStyle(ChatFormatting.GRAY) : null;
    }

    @Nullable
    private static String findDescriptionKey(@Nullable String baseKey) {
        if (baseKey == null || baseKey.isEmpty()) {
            return null;
        }
        String descKey = baseKey + ".desc";
        if (I18n.exists(descKey)) {
            return descKey;
        }
        String descriptionKey = baseKey + ".description";
        if (I18n.exists(descriptionKey)) {
            return descriptionKey;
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
