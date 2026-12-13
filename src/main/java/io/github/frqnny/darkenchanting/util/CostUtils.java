package io.github.frqnny.darkenchanting.util;

import io.github.frqnny.darkenchanting.config.ConfigEnchantment;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.Optional;

public class CostUtils {

    /**
     * XP cost of changing the item's enchantments from {@code stackEnchantments} to {@code enchantmentsToApply}, before
     * the shrine discount. Negative when removing levels gives XP back.
     */
    public static int getExperienceCost(Object2IntMap<Holder<Enchantment>> enchantmentsToApply,
                                        Object2IntMap<Holder<Enchantment>> stackEnchantments,
                                        EnchantingContext context) {
        float totalCost = 0;

        for (var entry : enchantmentsToApply.object2IntEntrySet()) {
            Holder<Enchantment> enchantment = entry.getKey();
            int target = Math.max(0, entry.getIntValue());
            int onStack = stackEnchantments.getInt(enchantment);
            boolean takingOff = target < onStack;
            boolean curseRemovalCost = takingOff && TagUtils.isCurse(enchantment) && DarkEnchantingConfig.curseRemovalCostsXP();

            float individualCost = 0;
            if (target > onStack) {
                individualCost = getEnchantmentCost(enchantment, onStack, target, false, context);
            } else if (takingOff) {
                boolean refund = !curseRemovalCost && !DarkEnchantingConfig.takingOffLevelsCostsXP();
                individualCost = getEnchantmentCost(enchantment, target, onStack, refund, context);
            }

            if (individualCost >= 0) {
                if (curseRemovalCost) {
                    totalCost += individualCost;
                } else if (takingOff) {
                    individualCost *= DarkEnchantingConfig.receiveFactor();
                    if (DarkEnchantingConfig.takingOffLevelsCostsXP()) {
                        totalCost += individualCost;
                    } else {
                        totalCost -= individualCost;
                    }
                } else {
                    totalCost += individualCost;
                }
            }
        }

        return Math.round(totalCost);
    }

    /**
     * Cost of the levels {@code fromLevel + 1} to {@code toLevel} of {@code enchantment}, or -1 if the enchantment is
     * deactivated in the config.
     */
    public static float getEnchantmentCost(Holder<Enchantment> enchantment, int fromLevel, int toLevel, boolean refund, EnchantingContext context) {
        float cost = DarkEnchantingConfig.baseExperienceCost();
        cost *= Math.max((11.0F - context.rarityWeight(enchantment, refund)) * DarkEnchantingConfig.weightFactor(), 1F);

        float levelUnits = 0;
        for (int level = fromLevel + 1; level <= toLevel; level++) {
            levelUnits += context.levelCostMultiplier(enchantment, level);
        }
        cost *= levelUnits;
        cost *= DarkEnchantingConfig.costFactor();

        if (TagUtils.isCurse(enchantment)) {
            cost *= DarkEnchantingConfig.curseFactor();
        } else if (context.isTreasure(enchantment)) {
            cost *= DarkEnchantingConfig.treasureFactor();
        }

        Optional<ConfigEnchantment> configEnchantmentOptional = ConfigEnchantment.getConfigEnchantmentFor(enchantment);
        if (configEnchantmentOptional.isPresent()) {
            ConfigEnchantment configEnchantment = configEnchantmentOptional.get();
            if (!configEnchantment.activated) {
                return -1F;
            }

            cost *= configEnchantment.personalFactor;
            if (refund) {
                cost *= configEnchantment.personalReceiveFactor;
            }
        }

        return cost;
    }

    public static int getRepairCost(ItemStack stack) {
        float cost = 0;
        if (stack.isDamaged()) {
            cost += stack.getDamageValue();

            // tools don't scale up well, compared to armor
            if (stack.has(DataComponents.TOOL)) {
                cost *= 0.7F;
            }

            cost *= DarkEnchantingConfig.repairFactor();
            return (int) Math.ceil(Math.max(1D, cost));
        }
        return 0;
    }
}
