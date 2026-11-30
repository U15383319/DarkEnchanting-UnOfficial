package io.github.frqnny.darkenchanting.util;

import io.github.frqnny.darkenchanting.init.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;

public class TagUtils {

    public static boolean isEnchantmentDisabled(Holder<Enchantment> enchantment) {
        return enchantment.is(ModTags.DISABLED);
    }

    public static boolean isCurse(Holder<Enchantment> enchantment) {
        return enchantment.is(EnchantmentTags.CURSE);
    }

    public static boolean isTreasure(Holder<Enchantment> enchantment) {
        return enchantment.is(EnchantmentTags.TREASURE);
    }
}
