package io.github.frqnny.darkenchanting.gametest;

import com.mojang.logging.LogUtils;
import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import io.github.frqnny.darkenchanting.init.ModItems;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.network.SetRavenStatsPacket;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import io.github.frqnny.darkenchanting.rules.Infusion;
import io.github.frqnny.darkenchanting.rules.VanillaRules;
import io.github.frqnny.darkenchanting.util.BookcaseUtils;
import io.github.frqnny.darkenchanting.util.CostUtils;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import io.github.frqnny.darkenchanting.util.PlayerUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.List;

/**
 * Apothic Enchanting integration (dev-only: `./gradlew runGameTestServer -Papotheosis`). Without Apothic Enchanting
 * loaded these tests pass without doing anything. Uses an 11x8x11 template with the table in the middle.
 */
@GameTestHolder(DarkEnchanting.MODID)
@PrefixGameTestTemplate(false)
public class ApotheosisCompatTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String APOTH = "apothic_enchanting";
    private static final String TEMPLATE = "shrine";
    private static final BlockPos TABLE = new BlockPos(5, 2, 5);

    private static boolean skipWithoutApotheosis(GameTestHelper helper) {
        if (ModList.get().isLoaded(APOTH)) {
            return false;
        }
        LOGGER.info("[apotheosis] Apothic Enchanting is not loaded, skipping test");
        helper.succeed();
        return true;
    }

    private static Block apothBlock(String path) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(APOTH, path));
        if (block == Blocks.AIR) {
            throw new IllegalStateException("Missing block " + APOTH + ":" + path);
        }
        return block;
    }

    private static BlockPos placeTable(GameTestHelper helper) {
        helper.setBlock(TABLE, ModBlocks.DARK_ENCHANTER.get());
        return helper.absolutePos(TABLE);
    }

    /** Fills every shelf position Apothic Enchanting's table reads (2 blocks away, bottom two layers). */
    private static void fillApotheosisShelves(GameTestHelper helper, Block shelf) {
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            helper.setBlock(TABLE.offset(offset), shelf);
        }
    }

    private static EnchantingContext context(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        return TestSupport.context(helper.getLevel(), pos, stack);
    }

    @GameTest(template = TEMPLATE)
    public static void apotheosisRulesAreActive(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        helper.assertTrue(EnchantingRules.get() != VanillaRules.INSTANCE, "Apothic Enchanting is loaded but its rules are not active");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void eternaUnlocksLevelsBeyondVanilla(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ServerLevel level = helper.getLevel();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Holder<Enchantment> sharpness = TestSupport.holder(level, Enchantments.SHARPNESS);

        EnchantingContext bare = context(helper, pos, sword);
        int maxLevel = bare.maxLevel(sharpness);
        helper.assertTrue(maxLevel > sharpness.value().getMaxLevel(), "Apothic Enchanting should raise Sharpness above V, max is " + maxLevel);
        helper.assertTrue(bare.unlockedLevel(sharpness) == sharpness.value().getMaxLevel(),
                "A bare table should unlock exactly Sharpness V, got " + bare.unlockedLevel(sharpness));

        fillApotheosisShelves(helper, apothBlock("draconic_endshelf"));
        EnchantingContext full = context(helper, pos, sword);
        int unlocked = full.unlockedLevel(sharpness);
        helper.assertTrue(unlocked > sharpness.value().getMaxLevel() && unlocked <= maxLevel,
                "Full Eterna should unlock Sharpness above V (max " + maxLevel + "), got " + unlocked);

        // Levels above V cost more than the normal levels.
        int fiveLevels = CostUtils.getExperienceCost(TestSupport.levels(sharpness, 5), new Object2IntOpenHashMap<>(), full);
        int sixLevels = CostUtils.getExperienceCost(TestSupport.levels(sharpness, 6), new Object2IntOpenHashMap<>(), full);
        helper.assertTrue(sixLevels - fiveLevels > fiveLevels / 5, "Sharpness VI should cost more than an ordinary level: "
                + fiveLevels + " for I-V, " + (sixLevels - fiveLevels) + " for VI");

        ServerPlayer player = TestSupport.survivalPlayer(helper, pos, 2000);
        ItemStack result = TestSupport.runEnchant(player, level, pos, sword, TestSupport.levels(sharpness, unlocked));
        helper.assertTrue(result.getEnchantmentLevel(sharpness) == unlocked,
                "Sharpness " + unlocked + " was not applied at a full table");

        // The same request at a bare table is refused.
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            helper.setBlock(TABLE.offset(offset), Blocks.AIR);
        }
        ItemStack refused = TestSupport.runEnchant(player, level, pos, sword, TestSupport.levels(sharpness, unlocked));
        helper.assertTrue(!refused.isEnchanted(), "Sharpness " + unlocked + " was applied at a bare table");

        LOGGER.info("[apotheosis] Sharpness: max {}, bare table V, full Eterna {}; cost I-V {} XP, VI {} XP",
                maxLevel, unlocked, fiveLevels, sixLevels - fiveLevels);
        helper.succeed();
    }

    private static String key(Component component) {
        return component != null && component.getContents() instanceof TranslatableContents contents ? contents.getKey() : String.valueOf(component);
    }

    @GameTest(template = TEMPLATE)
    public static void screenHintsExplainLimits(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ServerLevel level = helper.getLevel();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchantingContext bare = context(helper, pos, sword);
        Holder<Enchantment> sharpness = TestSupport.holder(level, Enchantments.SHARPNESS);
        Holder<Enchantment> unbreaking = TestSupport.holder(level, Enchantments.UNBREAKING);
        Holder<Enchantment> mending = TestSupport.holder(level, Enchantments.MENDING);

        List<Component> table = bare.describeTable();
        helper.assertTrue(table.size() == 5 && key(table.get(0)).equals("gui.dark_enchanting.apotheosis.table_stats"),
                "Unexpected table stats lines: " + table);
        helper.assertTrue(VanillaRules.INSTANCE.describeTable().isEmpty(), "Vanilla rules should show no table stats");

        Component sharpnessHint = bare.levelHint(sharpness, 0);
        helper.assertTrue(key(sharpnessHint).equals("gui.dark_enchanting.apotheosis.needs_eterna"), "Sharpness hint: " + sharpnessHint);
        helper.assertTrue(bare.levelHint(unbreaking, 0) == null || bare.maxLevel(unbreaking) > 3,
                "Unbreaking at its max level should have no hint");
        Component mendingHint = bare.levelHint(mending, 1);
        helper.assertTrue(key(mendingHint).equals("gui.dark_enchanting.apotheosis.needs_treasure_shelf"), "Mending hint: " + mendingHint);

        LOGGER.info("[apotheosis] hints: Sharpness '{}', Mending '{}'", sharpnessHint.getString(), mendingHint.getString());
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void infusionTurnsHellshelfIntoInfusedHellshelf(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ServerLevel level = helper.getLevel();
        ItemStack hellshelf = new ItemStack(apothBlock("hellshelf"));
        ItemStack infusedHellshelf = new ItemStack(apothBlock("infused_hellshelf"));
        ServerPlayer player = TestSupport.survivalPlayer(helper, pos, 100);

        helper.assertTrue(TestSupport.menu(player, level, pos).accepts(hellshelf), "The enchanter slot rejects a Hellshelf");

        Infusion bare = context(helper, pos, hellshelf).findInfusion(hellshelf);
        helper.assertTrue(bare != null && !bare.isAvailable(), "A bare table should know the Hellshelf recipe without meeting it");
        int xpBefore = PlayerUtils.getTotalExperience(player);
        ItemStack unchanged = TestSupport.runInfusion(player, level, pos, hellshelf);
        helper.assertTrue(ItemStack.isSameItem(unchanged, hellshelf) && PlayerUtils.getTotalExperience(player) == xpBefore,
                "Infusing at a bare table changed the item or took XP");

        // Blazing Hellshelves give Eterna 65 and full Quanta (recipe: Eterna 45, Quanta 30).
        fillApotheosisShelves(helper, apothBlock("blazing_hellshelf"));
        Infusion full = context(helper, pos, hellshelf).findInfusion(hellshelf);
        helper.assertTrue(full != null && full.isAvailable(), "The recipe should be met at a full table");
        int expectedCost = BookcaseUtils.applyDiscount(full.experienceCost(), level, pos);
        ItemStack result = TestSupport.runInfusion(player, level, pos, hellshelf);
        int charged = xpBefore - PlayerUtils.getTotalExperience(player);
        helper.assertTrue(ItemStack.isSameItem(result, infusedHellshelf), "Expected an Infused Hellshelf, got " + result);
        helper.assertTrue(expectedCost > 0 && charged == expectedCost, "Expected " + expectedCost + " XP, charged " + charged);

        LOGGER.info("[apotheosis] infused a Hellshelf for {} XP; tooltip: {}", charged,
                full.describe().stream().map(Component::getString).toList());
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void treasureEnchantmentsNeedTreasureShelf(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ServerLevel level = helper.getLevel();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Holder<Enchantment> mending = TestSupport.holder(level, Enchantments.MENDING);
        Object2IntMap<Holder<Enchantment>> none = new Object2IntOpenHashMap<>();

        helper.assertTrue(!EnchantingUtils.getAvailableEnchantments(level.registryAccess(), sword, none, none, context(helper, pos, sword)).contains(mending),
                "Mending is offered without a Treasure Shelf");

        helper.setBlock(TABLE.offset(EnchantingTableBlock.BOOKSHELF_OFFSETS.get(0)), apothBlock("treasure_shelf"));
        helper.assertTrue(EnchantingUtils.getAvailableEnchantments(level.registryAccess(), sword, none, none, context(helper, pos, sword)).contains(mending),
                "Mending is not offered with a Treasure Shelf");

        helper.setBlock(TABLE.offset(EnchantingTableBlock.BOOKSHELF_OFFSETS.get(0)), Blocks.AIR);
        ItemStack mended = sword.copy();
        mended.enchant(mending, 1);
        Object2IntMap<Holder<Enchantment>> owned = TestSupport.onStack(mended);
        helper.assertTrue(EnchantingUtils.getAvailableEnchantments(level.registryAccess(), mended, owned, owned, context(helper, pos, mended)).contains(mending),
                "Mending on the item is hidden at a table without a Treasure Shelf");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void filteringShelfHidesItsEnchantments(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ServerLevel level = helper.getLevel();
        Holder<Enchantment> sharpness = TestSupport.holder(level, Enchantments.SHARPNESS);
        Holder<Enchantment> smite = TestSupport.holder(level, Enchantments.SMITE);
        BlockPos shelfPos = TABLE.offset(EnchantingTableBlock.BOOKSHELF_OFFSETS.get(0));
        helper.setBlock(shelfPos, apothBlock("filtering_shelf"));
        if (!(helper.getBlockEntity(shelfPos) instanceof ChiseledBookShelfBlockEntity shelf)) {
            helper.fail("Filtering Shelf has no bookshelf block entity");
            return;
        }
        shelf.setItem(0, EnchantedBookItem.createForEnchantment(new EnchantmentInstance(sharpness, 1)));

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Object2IntMap<Holder<Enchantment>> none = new Object2IntOpenHashMap<>();
        var available = EnchantingUtils.getAvailableEnchantments(level.registryAccess(), sword, none, none, context(helper, pos, sword));
        helper.assertTrue(!available.contains(sharpness), "Sharpness is offered next to a Filtering Shelf holding it");
        helper.assertTrue(available.contains(smite), "Smite should still be offered");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void apotheosisShelvesCountForShrineDiscount(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        Block hellshelf = apothBlock("hellshelf");
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) == 2) {
                    helper.setBlock(TABLE.offset(x, -1, z), Blocks.CRYING_OBSIDIAN);
                    helper.setBlock(TABLE.offset(x, 0, z), hellshelf);
                }
            }
        }
        ServerLevel level = helper.getLevel();
        int count = BookcaseUtils.getBookshelfCount(level, pos);
        helper.assertTrue(count == 15, "Expected the 16 hellshelves to count as 15 (capped) bookshelves, got " + count);
        helper.assertTrue(BookcaseUtils.getDiscount(level, pos) > 0, "No shrine discount from hellshelves");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void arcanaDiscountCannotBeTurnedIntoXp(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ServerLevel level = helper.getLevel();
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        Holder<Enchantment> silkTouch = TestSupport.holder(level, Enchantments.SILK_TOUCH);
        Object2IntMap<Holder<Enchantment>> none = new Object2IntOpenHashMap<>();
        Object2IntMap<Holder<Enchantment>> buy = TestSupport.levels(silkTouch, 1);

        int bareCost = CostUtils.getExperienceCost(buy, none, context(helper, pos, pickaxe));
        int normalCost = CostUtils.getExperienceCost(buy, none, VanillaRules.INSTANCE);

        fillApotheosisShelves(helper, apothBlock("echoing_deepshelf"));
        EnchantingContext rich = context(helper, pos, pickaxe);
        int richCost = CostUtils.getExperienceCost(buy, none, rich);

        ItemStack silky = pickaxe.copy();
        silky.enchant(silkTouch, 1);
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            helper.setBlock(TABLE.offset(offset), Blocks.AIR);
        }
        int refund = -CostUtils.getExperienceCost(TestSupport.levels(silkTouch, 0), TestSupport.onStack(silky), context(helper, pos, silky));

        double maxShrineDiscount = Math.min(1.0D, DarkEnchantingConfig.bookshelvesDiscount() + DarkEnchantingConfig.conduitDiscount());
        helper.assertTrue(bareCost == normalCost, "Without Arcana Silk Touch should cost " + normalCost + ", got " + bareCost);
        helper.assertTrue(richCost < bareCost, "High Arcana should make Silk Touch cheaper: " + richCost + " vs " + bareCost);
        helper.assertTrue(refund > 0 && refund < richCost * (1.0D - maxShrineDiscount),
                "Refund " + refund + " must stay below the cheapest purchase " + richCost + " with the full shrine discount");

        LOGGER.info("[apotheosis] Silk Touch: {} XP normally, {} XP with full Arcana, {} XP back when removed", bareCost, richCost, refund);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void apothicTablesUpgradeToMatchingDarkEnchanters(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(TABLE);
        ServerPlayer player = TestSupport.survivalPlayer(helper, pos, 10);

        // 1. Cosmetic Apothic Enchanting Table upgrades to the normal Dark Enchanter.
        helper.setBlock(TABLE, apothBlock("apothic_enchanting_table"));
        ItemStack upgrade = new ItemStack(ModItems.TABLE_UPGRADE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, upgrade);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        InteractionResult res = upgrade.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(res == InteractionResult.SUCCESS, "TableUpgradeItem should succeed on apothic_enchanting_table, got " + res);
        helper.assertTrue(level.getBlockState(pos).is(ModBlocks.DARK_ENCHANTER.get()), "apothic_enchanting_table was not replaced by Dark Enchanter");
        helper.assertTrue(upgrade.isEmpty(), "TableUpgradeItem should be consumed on upgrade");

        // 2. Raven Enchanting Table upgrades directly to the Raven Dark Enchanter.
        helper.setBlock(TABLE, apothBlock("raven_enchanting_table"));
        ItemStack upgrade2 = new ItemStack(ModItems.TABLE_UPGRADE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, upgrade2);
        InteractionResult res2 = upgrade2.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(res2 == InteractionResult.SUCCESS, "TableUpgradeItem should succeed on raven_enchanting_table, got " + res2);
        helper.assertTrue(level.getBlockState(pos).is(ModBlocks.RAVEN_DARK_ENCHANTER.get()), "raven_enchanting_table was not replaced by Raven Dark Enchanter");
        helper.assertTrue(upgrade2.isEmpty(), "TableUpgradeItem should be consumed when upgrading raven_enchanting_table");

        // 3. The conditional crafting recipe dark_enchanting:raven_dark_enchanter is loaded when Apothic Enchanting is present.
        var recipe = level.getServer().getRecipeManager().byKey(DarkEnchanting.id("raven_dark_enchanter"));
        helper.assertTrue(recipe.isPresent(), "Recipe dark_enchanting:raven_dark_enchanter should be loaded when Apothic Enchanting is installed");
        helper.assertTrue(recipe.get().value().getResultItem(level.registryAccess()).is(ModItems.RAVEN_DARK_ENCHANTER.get()),
                "Recipe dark_enchanting:raven_dark_enchanter should output Raven Dark Enchanter");

        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void playerMaxEternaCapsTableEterna(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        fillApotheosisShelves(helper, apothBlock("draconic_endshelf"));
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.survivalPlayer(helper, pos, 100);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Holder<Enchantment> sharpness = TestSupport.holder(level, Enchantments.SHARPNESS);

        int uncappedLevel = EnchantingRules.get().createContext(level, pos, sword, player).unlockedLevel(sharpness);
        helper.assertTrue(uncappedLevel > sharpness.value().getMaxLevel(),
                "Uncapped player should unlock Sharpness above V with draconic endshelves, got " + uncappedLevel);

        var maxEternaAttr = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath(APOTH, "max_eterna"))
                .orElseThrow(() -> new IllegalStateException("Missing apothic_enchanting:max_eterna attribute"));
        AttributeInstance instance = player.getAttribute(maxEternaAttr);
        helper.assertTrue(instance != null, "Player is missing apothic_enchanting:max_eterna attribute");
        double original = instance.getBaseValue();
        instance.setBaseValue(20.0D);
        try {
            EnchantingContext capped = EnchantingRules.get().createContext(level, pos, sword, player);
            int cappedLevel = capped.unlockedLevel(sharpness);
            helper.assertTrue(cappedLevel < uncappedLevel,
                    "Player capped at 20 max_eterna should unlock a lower Sharpness level than uncapped (" + cappedLevel + " vs " + uncappedLevel + ")");

            // Server-side enchant request above the capped player's unlocked level must be rejected.
            int xpBefore = PlayerUtils.getTotalExperience(player);
            ItemStack rejected = TestSupport.runEnchant(player, level, pos, sword, TestSupport.levels(sharpness, uncappedLevel));
            helper.assertTrue(EnchantingUtils.getEnchantments(rejected).isEmpty() && PlayerUtils.getTotalExperience(player) == xpBefore,
                    "Enchant request above player's max_eterna cap must be ignored");

            // High-Eterna infusion must also be blocked when capped below the recipe's Eterna requirement.
            ItemStack hellshelf = new ItemStack(apothBlock("hellshelf"));
            Infusion infusion = capped.findInfusion(hellshelf);
            helper.assertTrue(infusion != null && !infusion.isAvailable(),
                    "Infusing Hellshelf requires more than 20 Eterna and must be unavailable when player max_eterna is 20");
        } finally {
            instance.setBaseValue(original);
        }

        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void ravenDarkEnchanterControlsAllApothicStats(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        helper.setBlock(TABLE, ModBlocks.RAVEN_DARK_ENCHANTER.get());
        BlockPos pos = helper.absolutePos(TABLE);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.survivalPlayer(helper, pos, 200);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        Holder<Enchantment> sharpness = TestSupport.holder(level, Enchantments.SHARPNESS);
        Holder<Enchantment> mending = TestSupport.holder(level, Enchantments.MENDING);
        Holder<Enchantment> silkTouch = TestSupport.holder(level, Enchantments.SILK_TOUCH);
        Object2IntMap<Holder<Enchantment>> none = new Object2IntOpenHashMap<>();

        // Default Raven stats (0/0/0, stable=false, treasure=false) with zero shelves:
        EnchantingContext initial = EnchantingRules.get().createContext(level, pos, sword, player);
        helper.assertTrue(initial.unlockedLevel(sharpness) == sharpness.value().getMaxLevel(),
                "Default Raven table (0 Eterna) should unlock Sharpness V, got " + initial.unlockedLevel(sharpness));
        helper.assertTrue(!initial.isOffered(mending), "Default Raven table (treasure=false) should not offer Mending");
        ItemStack hellshelf = new ItemStack(apothBlock("hellshelf"));
        Infusion initialInfusion = initial.findInfusion(hellshelf);
        helper.assertTrue(initialInfusion != null && !initialInfusion.isAvailable(),
                "Hellshelf infusion must be unavailable at default Raven stats");
        int baseSilkCost = CostUtils.getExperienceCost(TestSupport.levels(silkTouch, 1), none, initial);

        // Tune Raven stats via packet to 100 Eterna, 100% Quanta, 100% Arcana, Stability=true, Treasure=true:
        DarkEnchanterMenu menu = TestSupport.menu(player, level, pos);
        player.containerMenu = menu;
        SetRavenStatsPacket.apply(player, 100, 100, 100, true, true);

        EnchantingContext maxed = EnchantingRules.get().createContext(level, pos, sword, player);
        int maxSharpness = maxed.maxLevel(sharpness);
        helper.assertTrue(maxed.unlockedLevel(sharpness) == maxSharpness && maxSharpness > sharpness.value().getMaxLevel(),
                "Maxed Raven table (100 Eterna + 100% Quanta + Stability) should unlock max Sharpness " + maxSharpness
                        + ", got " + maxed.unlockedLevel(sharpness));
        helper.assertTrue(maxed.isOffered(mending), "Raven table with treasure=true should offer Mending");
        int arcanaSilkCost = CostUtils.getExperienceCost(TestSupport.levels(silkTouch, 1), none,
                EnchantingRules.get().createContext(level, pos, pickaxe, player));
        helper.assertTrue(arcanaSilkCost < baseSilkCost,
                "100% Arcana on Raven table should discount Silk Touch (" + arcanaSilkCost + " vs " + baseSilkCost + ")");

        // Infusing a Hellshelf should succeed directly at the Raven Dark Enchanter with zero shelves!
        ItemStack infused = TestSupport.runInfusion(player, level, pos, hellshelf);
        helper.assertTrue(infused.is(apothBlock("infused_hellshelf").asItem()),
                "Raven Dark Enchanter with maxed stats should infuse Hellshelf, got " + infused);

        // Disabling treasure hides Mending again.
        player.containerMenu = menu;
        SetRavenStatsPacket.apply(player, 100, 0, 0, false, false);
        EnchantingContext noTreasure = EnchantingRules.get().createContext(level, pos, sword, player);
        helper.assertTrue(!noTreasure.isOffered(mending), "Disabling treasure on Raven table should hide Mending");

        helper.succeed();
    }
}
