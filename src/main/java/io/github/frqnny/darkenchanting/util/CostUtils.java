package io.github.frqnny.darkenchanting.util;

import io.github.frqnny.darkenchanting.config.ConfigEnchantment;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.Optional;

public class CostUtils {

    /**
     * XP cost of changing the item's enchantments from {@code stackEnchantments} to {@code enchantmentsToApply}, before
     * the shrine discount. Negative when removing levels gives XP back.
     */
    public static int getExperienceCost(Object2IntMap<Enchantment> enchantmentsToApply, Object2IntMap<Enchantment> stackEnchantments, EnchantingContext context) {
        int totalCost = 0;

        for (var entry : enchantmentsToApply.object2IntEntrySet()) {
            Enchantment enchantment = entry.getKey();
            int target = Math.max(0, entry.getIntValue());
            int onStack = stackEnchantments.getInt(enchantment);
            //positive if putting on, neg if taking off some/all, 0 if the ench wasn't touched (and should behave as such)
            boolean takingOff = target < onStack;
            int individualCost = 0;
            if (target > onStack) {
                individualCost = getEnchantmentCost(enchantment, onStack, target, false, context);
            } else if (takingOff) {
                individualCost = getEnchantmentCost(enchantment, target, onStack, true, context);
            }

            if (individualCost != -1000) {
                if (takingOff) {
                    individualCost *= DarkEnchantingConfig.receiveFactor();
                    totalCost -= individualCost;
                } else {
                    totalCost += individualCost;
                }
            }
        }

        return totalCost;
    }

    /**
     * Cost of the levels {@code fromLevel + 1} to {@code toLevel} of {@code enchantment}, or -1000 if the enchantment is
     * deactivated in the config.
     */
    public static int getEnchantmentCost(Enchantment enchantment, int fromLevel, int toLevel, boolean takingOff, EnchantingContext context) {
        int cost = DarkEnchantingConfig.baseExperienceCost();
        cost *= Math.max((11.0F - context.rarityWeight(enchantment, takingOff)) * DarkEnchantingConfig.weightFactor(), 1F);

        float levelUnits = 0;
        for (int level = fromLevel + 1; level <= toLevel; level++) {
            levelUnits += context.levelCostMultiplier(enchantment, level);
        }
        if (levelUnits == (int) levelUnits) {
            cost *= (int) levelUnits;
        } else {
            cost *= levelUnits;
        }

        cost *= DarkEnchantingConfig.costFactor();

        if (enchantment.isCurse()) {

            cost *= DarkEnchantingConfig.curseFactor();
        } else if (context.isTreasure(enchantment)) {

            cost *= DarkEnchantingConfig.treasureFactor();
        }

        Optional<ConfigEnchantment> configEnchantmentOptional = ConfigEnchantment.getConfigEnchantmentFor(enchantment);
        if (configEnchantmentOptional.isPresent()) {
            ConfigEnchantment configEnchantment = configEnchantmentOptional.get();
            if (!configEnchantment.activated) {
                return -1000;
            }

            cost *= configEnchantment.personalFactor;
            if (takingOff) {
                cost *= configEnchantment.personalReceiveFactor;
            }

        }


        return cost;
    }


    public static int getRepairCost(ItemStack stack) {
        float cost = 0;
        if (stack.isDamaged()) {
            //Cost is initially XP amount
            cost += stack.getDamageValue();

            //tools don't scale up well, compared to armor
            if (stack.getItem() instanceof TieredItem) {
                cost *= 0.7F;
            }

            cost *= DarkEnchantingConfig.repairFactor();
            return (int) Math.ceil(Math.max(1D, cost));
        }
        return 0;
    }
}
