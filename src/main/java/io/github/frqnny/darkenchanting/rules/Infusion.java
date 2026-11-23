package io.github.frqnny.darkenchanting.rules;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Turning the item in the Dark Enchanter into another item (Apotheosis' "Infusion" enchanting recipes), as found by
 * {@link EnchantingContext#findInfusion}.
 */
public interface Infusion {

    /** Whether the table meets the recipe's requirements, so the item can be infused right now. */
    boolean isAvailable();

    /** XP cost before the shrine discount. */
    int experienceCost();

    /** Tooltip lines: what the item becomes and the recipe's requirements, marked as met or not. */
    List<Component> describe();

    /** The infused item; only call when {@link #isAvailable()}. Does not modify {@code input}. */
    ItemStack assemble(ItemStack input);
}
