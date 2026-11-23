package io.github.frqnny.darkenchanting.gametest;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.util.BookcaseUtils;
import io.github.frqnny.darkenchanting.util.CostUtils;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import io.github.frqnny.darkenchanting.util.PlayerUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

/**
 * Server-side handling of enchant requests, with whichever rules are active (runs with and without Apotheosis).
 */
@GameTestHolder(DarkEnchanting.MODID)
@PrefixGameTestTemplate(false)
public class EnchantRequestTests {
    private static final String TEMPLATE = "empty";

    private record Table(ServerLevel level, BlockPos pos, ServerPlayer player) {
    }

    private static Table table(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, ModBlocks.DARK_ENCHANTER.get());
        BlockPos pos = helper.absolutePos(rel);
        return new Table(helper.getLevel(), pos, TestSupport.survivalPlayer(helper, pos, 1000));
    }

    /** A level above the normal max (from loot, an anvil or another mod) must survive editing other enchantments. */
    @GameTest(template = TEMPLATE)
    public static void levelAboveMaxIsKeptWhenOtherEnchantmentsChange(GameTestHelper helper) {
        Table t = table(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchantingContext context = TestSupport.context(t.level, t.pos, sword);
        int overMax = context.maxLevel(Enchantments.SHARPNESS) + 2;
        sword.enchant(Enchantments.SHARPNESS, overMax);
        Object2IntMap<Enchantment> owned = TestSupport.onStack(sword);

        Object2IntMap<Enchantment> request = TestSupport.levels(Enchantments.SHARPNESS, overMax, Enchantments.UNBREAKING, 1);
        int expectedCost = BookcaseUtils.applyDiscount(CostUtils.getExperienceCost(request, owned, context), t.level, t.pos);
        int xpBefore = PlayerUtils.getTotalExperience(t.player);
        ItemStack result = TestSupport.runEnchant(t.player, t.level, t.pos, sword, request);
        int charged = xpBefore - PlayerUtils.getTotalExperience(t.player);

        Map<Enchantment, Integer> applied = EnchantmentHelper.getEnchantments(result);
        helper.assertTrue(applied.getOrDefault(Enchantments.SHARPNESS, 0) == overMax,
                "Sharpness " + overMax + " was lost: " + applied);
        helper.assertTrue(applied.getOrDefault(Enchantments.UNBREAKING, 0) == 1, "Unbreaking was not added: " + applied);
        helper.assertTrue(Math.abs(charged - expectedCost) <= 1, "Expected " + expectedCost + " XP, charged " + charged);

        // The slider for the owned enchantment reaches its current level, so it can be lowered step by step.
        helper.assertTrue(EnchantingUtils.getSelectableMaxLevel(Enchantments.SHARPNESS, owned, context) == overMax,
                "Slider does not reach the owned level " + overMax);
        ItemStack lowered = TestSupport.runEnchant(t.player, t.level, t.pos, result, TestSupport.levels(Enchantments.SHARPNESS, overMax - 1, Enchantments.UNBREAKING, 1));
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, lowered) == overMax - 1,
                "Owned level above max could not be lowered");
        helper.succeed();
    }

    /** Asking for more than the table unlocks, or for an enchantment that is not offered, changes nothing. */
    @GameTest(template = TEMPLATE)
    public static void requestsBeyondWhatIsOfferedAreRejected(GameTestHelper helper) {
        Table t = table(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchantingContext context = TestSupport.context(t.level, t.pos, sword);
        int xpBefore = PlayerUtils.getTotalExperience(t.player);

        int tooHigh = context.unlockedLevel(Enchantments.SHARPNESS) + 1;
        ItemStack raised = TestSupport.runEnchant(t.player, t.level, t.pos, sword, TestSupport.levels(Enchantments.SHARPNESS, tooHigh));
        helper.assertTrue(!raised.isEnchanted(), "Sharpness " + tooHigh + " was applied above the unlocked level");

        // Protection cannot go on a sword; the screen never offers it.
        ItemStack wrong = TestSupport.runEnchant(t.player, t.level, t.pos, sword, TestSupport.levels(Enchantments.ALL_DAMAGE_PROTECTION, 1));
        helper.assertTrue(!wrong.isEnchanted(), "An enchantment the item cannot have was applied");

        // Smite and Bane of Arthropods are incompatible (also with Apotheosis, which makes Sharpness compatible with
        // both); asking for both at once is not something the screen allows.
        helper.assertTrue(!Enchantments.SMITE.isCompatibleWith(Enchantments.BANE_OF_ARTHROPODS), "Test premise: Smite and Bane should be incompatible");
        ItemStack both = TestSupport.runEnchant(t.player, t.level, t.pos, sword, TestSupport.levels(Enchantments.SMITE, 1, Enchantments.BANE_OF_ARTHROPODS, 1));
        helper.assertTrue(!both.isEnchanted(), "Incompatible enchantments were applied together");

        helper.assertTrue(PlayerUtils.getTotalExperience(t.player) == xpBefore, "XP was charged for a rejected request");
        helper.succeed();
    }
}
