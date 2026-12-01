package io.github.frqnny.darkenchanting.util;

import io.github.frqnny.darkenchanting.config.ConfigEnchantment;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class EnchantingUtils {
    /**
     * Enchantments the Dark Enchanter offers for {@code stack}, in registry order: enabled in config and not in the
     * disabled tag, applicable to the item, and compatible with every enchantment that is kept on the stack or about
     * to be applied.
     *
     * @param enchantmentsToApply levels currently selected in the GUI
     * @param enchantmentsOnStack levels currently on the item
     */
    public static List<Enchantment> getAvailableEnchantments(ItemStack stack, Object2IntMap<Enchantment> enchantmentsToApply, Object2IntMap<Enchantment> enchantmentsOnStack) {
        List<Enchantment> result = new ArrayList<>();
        if (stack.isEmpty()) {
            return result;
        }

        for (Enchantment enchantment : ForgeRegistries.ENCHANTMENTS) {
            Optional<ConfigEnchantment> configEnchantment = ConfigEnchantment.getConfigEnchantmentFor(enchantment);
            if (configEnchantment.isPresent() && !configEnchantment.get().activated) {
                continue;
            }

            if (TagUtils.isEnchantmentDisabled(enchantment) || enchantment.getMaxLevel() < 1 || !enchantment.canEnchant(stack)) {
                continue;
            }

            if (isCompatible(enchantment, enchantmentsToApply, enchantmentsOnStack)) {
                result.add(enchantment);
            }
        }
        return result;
    }

    /**
     * Highest level the slider for {@code enchantment} may select: at least its normal max, extended to the level
     * already on the stack so pre-existing levels above max (e.g. from loot or other mods) are kept and can be lowered.
     */
    public static int getSelectableMaxLevel(Enchantment enchantment, Object2IntMap<Enchantment> enchantmentsOnStack) {
        return Math.max(enchantment.getMaxLevel(), enchantmentsOnStack.getOrDefault(enchantment, 0));
    }

    /**
     * Server-side check for an enchant request: every enchantment added or raised above its current level on the stack
     * must be enabled, applicable to the item, within its max level (unless disabled in config) and compatible with the
     * resulting set. Keeping, lowering or removing enchantments that are already on the stack is always allowed.
     */
    public static boolean isRequestAllowed(ItemStack stack, Object2IntMap<Enchantment> enchantmentsToApply, Object2IntMap<Enchantment> enchantmentsOnStack) {
        if (stack.isEmpty()) {
            return false;
        }

        boolean checkMaxLevel = DarkEnchantingConfig.shouldRejectEnchantmentAttemptsAboveMaxValue();
        for (var entry : enchantmentsToApply.object2IntEntrySet()) {
            Enchantment enchantment = entry.getKey();
            int target = entry.getIntValue();
            if (enchantment == null || target < 0) {
                return false;
            }
            if (target == 0) {
                continue;
            }

            int current = enchantmentsOnStack.getOrDefault(enchantment, 0);
            if (target > current) {
                Optional<ConfigEnchantment> configEnchantment = ConfigEnchantment.getConfigEnchantmentFor(enchantment);
                if (configEnchantment.isPresent() && !configEnchantment.get().activated) {
                    return false;
                }
                if (TagUtils.isEnchantmentDisabled(enchantment) || enchantment.getMaxLevel() < 1 || !enchantment.canEnchant(stack)) {
                    return false;
                }
                if (checkMaxLevel && target > enchantment.getMaxLevel()) {
                    return false;
                }
                if (!isCompatible(enchantment, enchantmentsToApply, enchantmentsOnStack)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isCompatible(Enchantment enchantment, Object2IntMap<Enchantment> enchantmentsToApply, Object2IntMap<Enchantment> enchantmentsOnStack) {
        for (Enchantment onStack : enchantmentsOnStack.keySet()) {
            boolean removed = enchantmentsToApply.getInt(onStack) <= 0;
            if (!removed && !onStack.equals(enchantment) && !onStack.isCompatibleWith(enchantment)) {
                return false;
            }
        }

        for (var entry : enchantmentsToApply.object2IntEntrySet()) {
            Enchantment other = entry.getKey();
            if (entry.getIntValue() > 0 && !other.equals(enchantment) && !other.isCompatibleWith(enchantment)) {
                return false;
            }
        }
        return true;
    }

    public static boolean applyEnchantXP(PlayerEntity player, Object2IntMap<Enchantment> enchantmentsToApply, Object2IntMap<Enchantment> enchantmentsOnStack, double discount) {
        int totalExperience = PlayerUtils.syncAndGetTotalExperience(player);
        int xpCost = BookcaseUtils.applyDiscount(CostUtils.getExperienceCost(enchantmentsToApply, enchantmentsOnStack), discount);

        boolean canApplyXp = totalExperience >= xpCost || player.isCreative();
        if (canApplyXp) {
            PlayerUtils.modifyExperience(player, -xpCost);
        }

        return canApplyXp;
    }

    public static boolean applyRepairXP(PlayerEntity player, ItemStack stack, double discount) {
        int totalExperience = PlayerUtils.syncAndGetTotalExperience(player);
        int xpCost = BookcaseUtils.applyDiscount(CostUtils.getRepairCost(stack), discount);

        boolean canApplyXp = totalExperience >= xpCost || player.isCreative();
        if (canApplyXp) {
            PlayerUtils.modifyExperience(player, -xpCost);
        }

        return canApplyXp;
    }

    public static void set(Object2IntMap<Enchantment> enchantments, ItemStack stack) {
        ListNBT nbtList = new ListNBT();
        Map<Enchantment, Integer> current = EnchantmentHelper.getEnchantments(stack);
        boolean shouldCheckMaxLevelEnch = DarkEnchantingConfig.shouldRejectEnchantmentAttemptsAboveMaxValue();

        for (var entry : enchantments.object2IntEntrySet()) {
            Enchantment enchantment = entry.getKey();
            if (enchantment != null) {
                int i = entry.getIntValue();
                ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
                // Preserve levels that were already on the item above the normal max (e.g. from loot or other mods)
                int maxAllowed = Math.max(enchantment.getMaxLevel(), current.getOrDefault(enchantment, 0));

                if (id != null && i > 0 && (!shouldCheckMaxLevelEnch || i <= maxAllowed)) {
                    nbtList.add(storeEnchantment(id, i));
                }

            }
        }

        if (nbtList.isEmpty()) {
            stack.removeTagKey("Enchantments");
        } else if (stack.getItem() != Items.ENCHANTED_BOOK) {
            stack.getOrCreateTag().put("Enchantments", nbtList);
        }

    }

    /**
     * Same entry format as vanilla's ItemStack#enchant (1.16.5 has no EnchantmentHelper#storeEnchantment).
     */
    private static CompoundNBT storeEnchantment(ResourceLocation id, int level) {
        CompoundNBT tag = new CompoundNBT();
        tag.putString("id", String.valueOf(id));
        tag.putShort("lvl", (short) level);
        return tag;
    }
}
