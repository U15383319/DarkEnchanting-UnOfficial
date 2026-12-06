package io.github.frqnny.darkenchanting.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;

/**
 * Compact discrete 0..maxValue slider used in the Raven Dark Enchanter side panel to tune Eterna, Quanta, and Arcana.
 */
public class RavenStatSlider extends AbstractSliderButton {
    private final Component label;
    private final String suffix;
    private final int maxValue;
    private final IntConsumer onValueChanged;
    private int intValue;

    public RavenStatSlider(int x, int y, int width, int height, String statKey, ChatFormatting color,
                           int initialValue, int maxValue, String suffix, IntConsumer onValueChanged) {
        super(x, y, width, height, CommonComponents.EMPTY, toProgress(initialValue, maxValue));
        this.label = Component.translatable(statKey).withStyle(color);
        this.suffix = suffix;
        this.maxValue = Math.max(0, maxValue);
        this.onValueChanged = onValueChanged;
        this.intValue = Mth.clamp(initialValue, 0, this.maxValue);
        this.updateMessage();
    }

    private static double toProgress(int value, int maxValue) {
        return maxValue <= 0 ? 0.0D : Mth.clamp((double) value / (double) maxValue, 0.0D, 1.0D);
    }

    public int getIntValue() {
        return this.intValue;
    }

    public void setIntValue(int newValue) {
        this.intValue = Mth.clamp(newValue, 0, this.maxValue);
        this.value = toProgress(this.intValue, this.maxValue);
        this.updateMessage();
    }

    @Override
    protected void updateMessage() {
        if (this.label != null) {
            this.setMessage(Component.empty().append(this.label).append(": " + this.intValue + this.suffix));
        }
    }

    @Override
    protected void applyValue() {
        int next = (int) Math.round(this.value * this.maxValue);
        this.value = toProgress(next, this.maxValue);
        if (next != this.intValue) {
            this.intValue = next;
            this.updateMessage();
            this.onValueChanged.accept(next);
        }
    }
}
