package io.github.frqnny.darkenchanting.util;

import io.github.frqnny.darkenchanting.config.ConfigEnchantment;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class EnchantingUtils {
    /**
     * Enchantments the Dark Enchanter offers for {@code stack}, in registry order: enabled in config and not in the
     * disabled tag, applicable to the item, offered by {@code context} (or already on the item, so it can be lowered),
     * and compatible with every enchantment that is kept on the stack or about to be applied.
     *
     * @param enchantmentsToApply levels currently selected in the GUI
     * @param enchantmentsOnStack levels currently on the item
     */
    public static List<Enchantment> getAvailableEnchantments(ItemStack stack, Object2IntMap<Enchantment> enchantmentsToApply, Object2IntMap<Enchantment> enchantmentsOnStack, EnchantingContext context) {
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

            if (enchantmentsOnStack.getInt(enchantment) <= 0 && !canAdd(enchantment, context)) {
                continue;
            }

            if (isCompatible(enchantment, enchantmentsToApply, enchantmentsOnStack)) {
                result.add(enchantment);
            }
        }
        return result;
    }

    private static boolean canAdd(Enchantment enchantment, EnchantingContext context) {
        return context.isOffered(enchantment) && context.unlockedLevel(enchantment) >= 1;
    }

    /**
     * The highest level the slider for {@code enchantment} goes to: what the table unlocks, but never below the level
     * already on the item (levels above the normal max, e.g. from loot or other mods, can be kept or lowered).
     */
    public static int getSelectableMaxLevel(Enchantment enchantment, Object2IntMap<Enchantment> enchantmentsOnStack, EnchantingContext context) {
        int unlocked = context.isOffered(enchantment) ? context.unlockedLevel(enchantment) : 0;
        return Math.max(unlocked, enchantmentsOnStack.getInt(enchantment));
    }

    /**
     * Server-side check of an enchant request: every enchantment that is added or raised must be one the screen would
     * offer, at a level its slider could reach. Lowering and removing is always allowed.
     */
    public static boolean isRequestAllowed(ItemStack stack, Object2IntMap<Enchantment> enchantmentsToApply, Object2IntMap<Enchantment> enchantmentsOnStack, EnchantingContext context) {
        List<Enchantment> available = null;
        for (var entry : enchantmentsToApply.object2IntEntrySet()) {
            Enchantment enchantment = entry.getKey();
            int level = entry.getIntValue();
            if (level <= enchantmentsOnStack.getInt(enchantment)) {
                continue;
            }
            if (available == null) {
                available = getAvailableEnchantments(stack, enchantmentsToApply, enchantmentsOnStack, context);
            }
            if (!available.contains(enchantment)) {
                return false;
            }
            if (DarkEnchantingConfig.shouldRejectEnchantmentAttemptsAboveMaxValue() && level > getSelectableMaxLevel(enchantment, enchantmentsOnStack, context)) {
                return false;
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

    public static boolean applyEnchantXP(Player player, Object2IntMap<Enchantment> enchantmentsToApply, Object2IntMap<Enchantment> enchantmentsOnStack, double discount, EnchantingContext context) {
        int totalExperience = PlayerUtils.syncAndGetTotalExperience(player);
        int xpCost = BookcaseUtils.applyDiscount(CostUtils.getExperienceCost(enchantmentsToApply, enchantmentsOnStack, context), discount);

        boolean canApplyXp = totalExperience >= xpCost || player.isCreative();
        if (canApplyXp) {
            PlayerUtils.modifyExperience(player, -xpCost);
        }

        return canApplyXp;
    }

    /** Takes {@code xpCost} XP, like enchanting and repairing; false (taking nothing) if a survival player has too little. */
    public static boolean chargeExperience(Player player, int xpCost) {
        boolean canApplyXp = PlayerUtils.syncAndGetTotalExperience(player) >= xpCost || player.isCreative();
        if (canApplyXp) {
            PlayerUtils.modifyExperience(player, -xpCost);
        }
        return canApplyXp;
    }

    public static boolean applyRepairXP(Player player, ItemStack stack, double discount) {
        int totalExperience = PlayerUtils.syncAndGetTotalExperience(player);
        int xpCost = BookcaseUtils.applyDiscount(CostUtils.getRepairCost(stack), discount);

        boolean canApplyXp = totalExperience >= xpCost || player.isCreative();
        if (canApplyXp) {
            PlayerUtils.modifyExperience(player, -xpCost);
        }

        return canApplyXp;
    }

    /**
     * Writes {@code enchantments} to {@code stack}. With the max-level check on, levels above {@code context}'s max
     * level are dropped, except where the item already had that level.
     */
    public static void set(Object2IntMap<Enchantment> enchantments, ItemStack stack, EnchantingContext context) {
        Map<Enchantment, Integer> current = EnchantmentHelper.getEnchantments(stack);
        ListTag nbtList = new ListTag();

        for (var entry : enchantments.object2IntEntrySet()) {
            Enchantment enchantment = entry.getKey();
            if (enchantment != null) {
                int i = entry.getIntValue();
                ResourceLocation id = EnchantmentHelper.getEnchantmentId(enchantment);

                boolean shouldCheckMaxLevelEnch = DarkEnchantingConfig.shouldRejectEnchantmentAttemptsAboveMaxValue();
                int maxLevel = Math.max(context.maxLevel(enchantment), current.getOrDefault(enchantment, 0));
                if (id != null && i > 0 && (!shouldCheckMaxLevelEnch || i <= maxLevel)) {
                    nbtList.add(EnchantmentHelper.storeEnchantment(id, i));
                }

            }
        }

        if (nbtList.isEmpty()) {
            stack.removeTagKey("Enchantments");
        } else if (!stack.is(Items.ENCHANTED_BOOK)) {
            stack.addTagElement("Enchantments", nbtList);
        }

    }
}
