package io.github.frqnny.darkenchanting.rules;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;

import java.util.List;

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
    boolean isOffered(Holder<Enchantment> enchantment);

    /** The highest level {@code enchantment} can have at all (what the max-level check compares against). */
    int maxLevel(Holder<Enchantment> enchantment);

    /** The highest level {@code enchantment} can be raised to at this table; at most {@link #maxLevel}. */
    int unlockedLevel(Holder<Enchantment> enchantment);

    /** Treasure enchantments cost more and are shown in blue. */
    boolean isTreasure(Holder<Enchantment> enchantment);

    /**
     * The rarity weight used by the cost formula, which multiplies costs by {@code 11 - weight}.
     *
     * @param refund true when pricing removed levels; must never be lower than the weight used for buying at any
     *               table, or moving an item between tables would turn enchanting into an XP source
     */
    float rarityWeight(Holder<Enchantment> enchantment, boolean refund);

    /** Cost multiplier for the single level {@code level} of {@code enchantment}; 1 for ordinary levels. */
    float levelCostMultiplier(Holder<Enchantment> enchantment, int level);

    /**
     * Lines describing the table for the screen's cost panel, headline first (e.g. Apothic Enchanting's stats); empty
     * when the rules have nothing to show.
     */
    default List<Component> describeTable() {
        return List.of();
    }

    /**
     * Why {@code enchantment} cannot be added or raised further at this table, shown when hovering its slider; null
     * when nothing limits it below its max level.
     *
     * @param ownedLevel the level already on the item (0 if none)
     */
    @Nullable
    default Component levelHint(Holder<Enchantment> enchantment, int ownedLevel) {
        return null;
    }

    /**
     * The infusion for {@code stack} at this table, or null when it is not an infusion input (or the rules have no
     * infusions, or the context has no table).
     */
    @Nullable
    default Infusion findInfusion(ItemStack stack) {
        return null;
    }
}
