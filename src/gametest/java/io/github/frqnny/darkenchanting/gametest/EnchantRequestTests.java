package io.github.frqnny.darkenchanting.gametest;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.blockentity.RavenDarkEnchanterBlockEntity;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.network.ApplyEnchantmentsPacket;
import io.github.frqnny.darkenchanting.network.ApplyRepairPacket;
import io.github.frqnny.darkenchanting.network.SetRavenStatsPacket;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import io.github.frqnny.darkenchanting.util.BookcaseUtils;
import io.github.frqnny.darkenchanting.util.CostUtils;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import io.github.frqnny.darkenchanting.util.PlayerUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Server-side handling of enchant, repair and curse-removal requests, with whichever rules are active.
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
        Holder<Enchantment> sharpness = TestSupport.holder(t.level, Enchantments.SHARPNESS);
        Holder<Enchantment> unbreaking = TestSupport.holder(t.level, Enchantments.UNBREAKING);

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchantingContext context = TestSupport.context(t.level, t.pos, sword);
        int overMax = context.maxLevel(sharpness) + 2;
        sword.enchant(sharpness, overMax);
        Object2IntMap<Holder<Enchantment>> owned = TestSupport.onStack(sword);

        Object2IntMap<Holder<Enchantment>> request = TestSupport.levels(sharpness, overMax, unbreaking, 1);
        int expectedCost = BookcaseUtils.applyDiscount(CostUtils.getExperienceCost(request, owned, context), t.level, t.pos);
        int xpBefore = PlayerUtils.getTotalExperience(t.player);
        ItemStack result = TestSupport.runEnchant(t.player, t.level, t.pos, sword, request);
        int charged = xpBefore - PlayerUtils.getTotalExperience(t.player);

        Object2IntMap<Holder<Enchantment>> applied = TestSupport.onStack(result);
        helper.assertTrue(applied.getInt(sharpness) == overMax, "Sharpness " + overMax + " was lost: " + applied);
        helper.assertTrue(applied.getInt(unbreaking) == 1, "Unbreaking was not added: " + applied);
        helper.assertTrue(Math.abs(charged - expectedCost) <= 1, "Expected " + expectedCost + " XP, charged " + charged);

        // The slider for the owned enchantment reaches its current level, so it can be lowered step by step.
        helper.assertTrue(EnchantingUtils.getSelectableMaxLevel(sharpness, owned, context) == overMax,
                "Slider does not reach the owned level " + overMax);
        ItemStack lowered = TestSupport.runEnchant(t.player, t.level, t.pos, result, TestSupport.levels(sharpness, overMax - 1, unbreaking, 1));
        helper.assertTrue(lowered.getEnchantmentLevel(sharpness) == overMax - 1,
                "Owned level above max could not be lowered");
        helper.succeed();
    }

    /** Asking for more than the table unlocks, or for an enchantment that is not offered, changes nothing. */
    @GameTest(template = TEMPLATE)
    public static void requestsBeyondWhatIsOfferedAreRejected(GameTestHelper helper) {
        Table t = table(helper);
        Holder<Enchantment> sharpness = TestSupport.holder(t.level, Enchantments.SHARPNESS);
        Holder<Enchantment> protection = TestSupport.holder(t.level, Enchantments.PROTECTION);
        Holder<Enchantment> smite = TestSupport.holder(t.level, Enchantments.SMITE);
        Holder<Enchantment> bane = TestSupport.holder(t.level, Enchantments.BANE_OF_ARTHROPODS);

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchantingContext context = TestSupport.context(t.level, t.pos, sword);
        int xpBefore = PlayerUtils.getTotalExperience(t.player);

        int tooHigh = context.unlockedLevel(sharpness) + 1;
        ItemStack raised = TestSupport.runEnchant(t.player, t.level, t.pos, sword, TestSupport.levels(sharpness, tooHigh));
        helper.assertTrue(!raised.isEnchanted(), "Sharpness " + tooHigh + " was applied above the unlocked level");

        ItemStack wrong = TestSupport.runEnchant(t.player, t.level, t.pos, sword, TestSupport.levels(protection, 1));
        helper.assertTrue(!wrong.isEnchanted(), "An enchantment the item cannot have was applied");

        helper.assertTrue(!Enchantment.areCompatible(smite, bane), "Test premise: Smite and Bane should be incompatible");
        ItemStack both = TestSupport.runEnchant(t.player, t.level, t.pos, sword, TestSupport.levels(smite, 1, bane, 1));
        helper.assertTrue(!both.isEnchanted(), "Incompatible enchantments were applied together");

        helper.assertTrue(PlayerUtils.getTotalExperience(t.player) == xpBefore, "XP was charged for a rejected request");
        helper.succeed();
    }

    /** Removing a curse charges XP by default instead of refunding it. */
    @GameTest(template = TEMPLATE)
    public static void curseRemovalCostsXpByDefault(GameTestHelper helper) {
        Table t = table(helper);
        Holder<Enchantment> vanishing = TestSupport.holder(t.level, Enchantments.VANISHING_CURSE);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(vanishing, 1);

        int xpBefore = PlayerUtils.getTotalExperience(t.player);
        ItemStack cleaned = TestSupport.runEnchant(t.player, t.level, t.pos, sword, TestSupport.levels(vanishing, 0));
        int charged = xpBefore - PlayerUtils.getTotalExperience(t.player);

        helper.assertTrue(!cleaned.isEnchanted(), "Vanishing Curse was not removed");
        helper.assertTrue(charged > 0, "Removing a curse should cost XP by default, got delta " + charged);
        helper.succeed();
    }

    /** Repairing keeps the menu open with the repaired item in the slot, and out-of-reach requests are ignored. */
    @GameTest(template = TEMPLATE)
    public static void repairKeepsMenuOpenAndOutOfReachIsIgnored(GameTestHelper helper) {
        Table t = table(helper);
        ItemStack damaged = new ItemStack(Items.DIAMOND_PICKAXE);
        damaged.setDamageValue(500);
        int expectedCost = BookcaseUtils.applyDiscount(CostUtils.getRepairCost(damaged), t.level, t.pos);
        DarkEnchanterMenu menu = new DarkEnchanterMenu(1, t.player.getInventory(), ContainerLevelAccess.create(t.level, t.pos));
        t.player.containerMenu = menu;
        menu.getSlot(0).set(damaged.copy());
        int xpBefore = PlayerUtils.getTotalExperience(t.player);

        ApplyRepairPacket.apply(t.player);

        int charged = xpBefore - PlayerUtils.getTotalExperience(t.player);
        helper.assertTrue(t.player.containerMenu == menu, "Menu was closed after repairing");
        helper.assertTrue(!menu.getEnchantStack().isDamaged(), "Item in the slot was not repaired");
        helper.assertTrue(Math.abs(charged - expectedCost) <= 1, "Expected repair to cost " + expectedCost + " XP, charged " + charged);

        // Out of reach: nothing happens
        Holder<Enchantment> sharpness = TestSupport.holder(t.level, Enchantments.SHARPNESS);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        DarkEnchanterMenu farMenu = new DarkEnchanterMenu(2, t.player.getInventory(), ContainerLevelAccess.create(t.level, t.pos));
        t.player.containerMenu = farMenu;
        farMenu.getSlot(0).set(sword.copy());
        t.player.moveTo(t.pos.getX() + 50.5D, t.pos.getY() + 1.0D, t.pos.getZ() + 0.5D);
        int xpBeforeFar = PlayerUtils.getTotalExperience(t.player);

        ApplyEnchantmentsPacket.apply(t.player, TestSupport.levels(sharpness, 1));

        helper.assertTrue(!farMenu.getEnchantStack().isEnchanted() && PlayerUtils.getTotalExperience(t.player) == xpBeforeFar,
                "Enchant request from a player out of reach was applied");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void ravenDarkEnchanterWorksWithOrWithoutApothic(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 2, 1);
        helper.setBlock(rel, ModBlocks.RAVEN_DARK_ENCHANTER.get());
        BlockPos pos = helper.absolutePos(rel);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.survivalPlayer(helper, pos, 200);

        helper.assertTrue(level.getBlockEntity(pos) instanceof RavenDarkEnchanterBlockEntity,
                "Raven Dark Enchanter block did not create RavenDarkEnchanterBlockEntity");
        RavenDarkEnchanterBlockEntity raven = (RavenDarkEnchanterBlockEntity) level.getBlockEntity(pos);

        // Normal enchanting works on a Raven Dark Enchanter regardless of whether Apothic Enchanting is installed.
        Holder<Enchantment> sharpness = TestSupport.holder(level, Enchantments.SHARPNESS);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack enchanted = TestSupport.runEnchant(player, level, pos, sword, TestSupport.levels(sharpness, 5));
        helper.assertTrue(EnchantingUtils.getEnchantments(enchanted).getInt(sharpness) == 5,
                "Sharpness V should apply on a Raven Dark Enchanter");

        // SetRavenStatsPacket updates the block entity only when table stats are supported (Apothic installed).
        DarkEnchanterMenu menu = TestSupport.menu(player, level, pos);
        player.containerMenu = menu;
        SetRavenStatsPacket.apply(player, 80, 50, 60, true, true);
        if (EnchantingRules.get().supportsTableStats()) {
            helper.assertTrue(raven.getEterna() == 80 && raven.getQuanta() == 50 && raven.getArcana() == 60
                            && raven.isStable() && raven.isTreasure(),
                    "Raven Dark Enchanter stats were not saved when Apothic Enchanting is loaded");
        } else {
            helper.assertTrue(raven.getEterna() == 0 && raven.getQuanta() == 0 && raven.getArcana() == 0
                            && !raven.isStable() && !raven.isTreasure(),
                    "SetRavenStatsPacket should be ignored when Apothic Enchanting is not loaded");
        }

        helper.succeed();
    }
}
