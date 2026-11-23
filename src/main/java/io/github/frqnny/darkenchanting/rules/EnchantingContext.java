package io.github.frqnny.darkenchanting.rules;

import net.minecraft.world.item.enchantment.Enchantment;

/**
 * What one Dark Enchanter offers for one item, given the blocks around it. Created by
 * {@link EnchantingRules#createContext}; the screen and the server use the same context so they agree on what is
 * allowed and what it costs.
 */
public interface EnchantingContext {

    /**
     * Whether {@code enchantment} may be added at this table. Enchantments already on the item are always shown so
     * they can be lowered or removed, even when this returns false.
     */
    boolean isOffered(Enchantment enchantment);

    /** The highest level {@code enchantment} can have at all (what the max-level check compares against). */
    int maxLevel(Enchantment enchantment);

    /** The highest level {@code enchantment} can be raised to at this table; at most {@link #maxLevel}. */
    int unlockedLevel(Enchantment enchantment);

    /** Treasure enchantments cost more and are shown in blue. */
    boolean isTreasure(Enchantment enchantment);

    /**
     * The rarity weight used by the cost formula, which multiplies costs by {@code 11 - weight}.
     *
     * @param refund true when pricing removed levels; must never be lower than the weight used for buying at any
     *               table, or moving an item between tables would turn enchanting into an XP source
     */
    float rarityWeight(Enchantment enchantment, boolean refund);

    /** Cost multiplier for the single level {@code level} of {@code enchantment}; 1 for ordinary levels. */
    float levelCostMultiplier(Enchantment enchantment, int level);
}
