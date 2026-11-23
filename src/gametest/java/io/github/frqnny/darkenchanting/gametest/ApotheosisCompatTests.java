package io.github.frqnny.darkenchanting.gametest;

import com.mojang.logging.LogUtils;
import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.init.ModBlocks;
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
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantmentTableBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.util.List;

/**
 * Apotheosis integration (dev-only: `./gradlew runGameTestServer -Papotheosis`). Without Apotheosis loaded these
 * tests pass without doing anything. Uses an 11x8x11 template with the table in the middle, so the whole shrine fits.
 */
@GameTestHolder(DarkEnchanting.MODID)
@PrefixGameTestTemplate(false)
public class ApotheosisCompatTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String APOTHEOSIS = "apotheosis";
    private static final String TEMPLATE = "shrine";
    private static final BlockPos TABLE = new BlockPos(5, 2, 5);

    private static boolean skipWithoutApotheosis(GameTestHelper helper) {
        if (ModList.get().isLoaded(APOTHEOSIS)) {
            return false;
        }
        LOGGER.info("[apotheosis] Apotheosis is not loaded, skipping an Apotheosis test");
        helper.succeed();
        return true;
    }

    private static Block apotheosisBlock(String path) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(APOTHEOSIS, path));
        if (block == null || block == Blocks.AIR) {
            throw new IllegalStateException("Missing block apotheosis:" + path);
        }
        return block;
    }

    private static BlockPos placeTable(GameTestHelper helper) {
        helper.setBlock(TABLE, ModBlocks.DARK_ENCHANTER.get());
        return helper.absolutePos(TABLE);
    }

    /** Fills every shelf position Apotheosis' table reads (2 blocks away, bottom two layers). */
    private static void fillApotheosisShelves(GameTestHelper helper, Block shelf) {
        for (BlockPos offset : EnchantmentTableBlock.BOOKSHELF_OFFSETS) {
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
        helper.assertTrue(EnchantingRules.get() != VanillaRules.INSTANCE, "Apotheosis is loaded but its rules are not active");
        helper.succeed();
    }

    /**
     * With the default BEYOND_VANILLA gating, a bare table offers the normal levels; Eterna from shelves unlocks the
     * levels Apotheosis adds, and they can be bought through the server path at a higher price per level.
     */
    @GameTest(template = TEMPLATE)
    public static void eternaUnlocksLevelsBeyondVanilla(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Enchantment sharpness = Enchantments.SHARPNESS;

        EnchantingContext bare = context(helper, pos, sword);
        int maxLevel = bare.maxLevel(sharpness);
        helper.assertTrue(maxLevel > sharpness.getMaxLevel(), "Apotheosis should raise Sharpness above V, max is " + maxLevel);
        helper.assertTrue(bare.unlockedLevel(sharpness) == sharpness.getMaxLevel(),
                "A bare table should unlock exactly Sharpness V, got " + bare.unlockedLevel(sharpness));

        fillApotheosisShelves(helper, apotheosisBlock("draconic_endshelf"));
        EnchantingContext full = context(helper, pos, sword);
        int unlocked = full.unlockedLevel(sharpness);
        helper.assertTrue(unlocked > sharpness.getMaxLevel() && unlocked <= maxLevel,
                "Full Eterna should unlock Sharpness above V (max " + maxLevel + "), got " + unlocked);

        // Levels above V cost more than the normal levels.
        int fiveLevels = CostUtils.getExperienceCost(TestSupport.levels(sharpness, 5), new Object2IntOpenHashMap<>(), full);
        int sixLevels = CostUtils.getExperienceCost(TestSupport.levels(sharpness, 6), new Object2IntOpenHashMap<>(), full);
        helper.assertTrue(sixLevels - fiveLevels > fiveLevels / 5, "Sharpness VI should cost more than an ordinary level: "
                + fiveLevels + " for I-V, " + (sixLevels - fiveLevels) + " for VI");

        ServerPlayer player = TestSupport.survivalPlayer(helper, pos, 2000);
        ItemStack result = TestSupport.runEnchant(player, helper.getLevel(), pos, sword, TestSupport.levels(sharpness, unlocked));
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(sharpness, result) == unlocked,
                "Sharpness " + unlocked + " was not applied at a full table");

        // The same request at a bare table is refused.
        for (BlockPos offset : EnchantmentTableBlock.BOOKSHELF_OFFSETS) {
            helper.setBlock(TABLE.offset(offset), Blocks.AIR);
        }
        ItemStack refused = TestSupport.runEnchant(player, helper.getLevel(), pos, sword, TestSupport.levels(sharpness, unlocked));
        helper.assertTrue(!refused.isEnchanted(), "Sharpness " + unlocked + " was applied at a bare table");

        LOGGER.info("[apotheosis] Sharpness: max {}, bare table V, full Eterna {}; cost I-V {} XP, VI {} XP",
                maxLevel, unlocked, fiveLevels, sixLevels - fiveLevels);
        helper.succeed();
    }

    private static String key(Component component) {
        return component != null && component.getContents() instanceof TranslatableContents contents ? contents.getKey() : String.valueOf(component);
    }

    /** The screen shows the table's stats, and capped or locked sliders explain why. */
    @GameTest(template = TEMPLATE)
    public static void screenHintsExplainLimits(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchantingContext bare = context(helper, pos, sword);

        List<Component> table = bare.describeTable();
        helper.assertTrue(table.size() == 5 && key(table.get(0)).equals("gui.dark_enchanting.apotheosis.table_stats"),
                "Unexpected table stats lines: " + table);
        helper.assertTrue(VanillaRules.INSTANCE.describeTable().isEmpty(), "The Dark Enchanter's own rules should show no table stats");

        // Sharpness stops at V on a bare table: the hint names the Eterna that VI needs.
        Component sharpness = bare.levelHint(Enchantments.SHARPNESS, 0);
        helper.assertTrue(key(sharpness).equals("gui.dark_enchanting.apotheosis.needs_eterna"), "Sharpness hint: " + sharpness);
        // Unbreaking cannot go above III anyway: no hint.
        helper.assertTrue(bare.levelHint(Enchantments.UNBREAKING, 0) == null || bare.maxLevel(Enchantments.UNBREAKING) > 3,
                "Unbreaking at its max level should have no hint");
        // Mending on the item without a Treasure Shelf: can only be lowered, and the hint says why.
        Component mending = bare.levelHint(Enchantments.MENDING, 1);
        helper.assertTrue(key(mending).equals("gui.dark_enchanting.apotheosis.needs_treasure_shelf"), "Mending hint: " + mending);

        LOGGER.info("[apotheosis] hints: Sharpness '{}', Mending '{}'", sharpness.getString(), mending.getString());
        helper.succeed();
    }

    /**
     * A Hellshelf can be put into the enchanter and infused into an Infused Hellshelf once the table has the Eterna
     * and Quanta Apotheosis' recipe asks for; at a bare table the request does nothing and costs nothing.
     */
    @GameTest(template = TEMPLATE)
    public static void infusionTurnsHellshelfIntoInfusedHellshelf(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ServerLevel level = helper.getLevel();
        ItemStack hellshelf = new ItemStack(apotheosisBlock("hellshelf"));
        ItemStack infusedHellshelf = new ItemStack(apotheosisBlock("infused_hellshelf"));
        ServerPlayer player = TestSupport.survivalPlayer(helper, pos, 100);

        helper.assertTrue(TestSupport.menu(player, level, pos).accepts(hellshelf), "The enchanter slot rejects a Hellshelf");

        // Bare table: the recipe is known but not met.
        Infusion bare = context(helper, pos, hellshelf).findInfusion(hellshelf);
        helper.assertTrue(bare != null && !bare.isAvailable(), "A bare table should know the Hellshelf recipe without meeting it");
        int xpBefore = PlayerUtils.getTotalExperience(player);
        ItemStack unchanged = TestSupport.runInfusion(player, level, pos, hellshelf);
        helper.assertTrue(ItemStack.isSameItem(unchanged, hellshelf) && PlayerUtils.getTotalExperience(player) == xpBefore,
                "Infusing at a bare table changed the item or took XP");

        // Blazing Hellshelves give Eterna 30 and full Quanta (recipe: Eterna 22.5, Quanta 30).
        fillApotheosisShelves(helper, apotheosisBlock("blazing_hellshelf"));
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
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Object2IntMap<Enchantment> none = new Object2IntOpenHashMap<>();

        helper.assertTrue(!EnchantingUtils.getAvailableEnchantments(sword, none, none, context(helper, pos, sword)).contains(Enchantments.MENDING),
                "Mending is offered without a Treasure Shelf");

        helper.setBlock(TABLE.offset(EnchantmentTableBlock.BOOKSHELF_OFFSETS.get(0)), apotheosisBlock("treasure_shelf"));
        helper.assertTrue(EnchantingUtils.getAvailableEnchantments(sword, none, none, context(helper, pos, sword)).contains(Enchantments.MENDING),
                "Mending is not offered with a Treasure Shelf");

        // Mending already on the item can still be removed at a table without the shelf.
        helper.setBlock(TABLE.offset(EnchantmentTableBlock.BOOKSHELF_OFFSETS.get(0)), Blocks.AIR);
        ItemStack mended = sword.copy();
        mended.enchant(Enchantments.MENDING, 1);
        Object2IntMap<Enchantment> owned = TestSupport.onStack(mended);
        helper.assertTrue(EnchantingUtils.getAvailableEnchantments(mended, owned, owned, context(helper, pos, mended)).contains(Enchantments.MENDING),
                "Mending on the item is hidden at a table without a Treasure Shelf, so it cannot be removed");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void filteringShelfHidesItsEnchantments(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        BlockPos shelfPos = TABLE.offset(EnchantmentTableBlock.BOOKSHELF_OFFSETS.get(0));
        helper.setBlock(shelfPos, apotheosisBlock("filtering_shelf"));
        if (!(helper.getBlockEntity(shelfPos) instanceof ChiseledBookShelfBlockEntity shelf)) {
            helper.fail("Filtering Shelf has no bookshelf block entity");
            return;
        }
        shelf.setItem(0, EnchantedBookItem.createForEnchantment(new EnchantmentInstance(Enchantments.SHARPNESS, 1)));

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Object2IntMap<Enchantment> none = new Object2IntOpenHashMap<>();
        var available = EnchantingUtils.getAvailableEnchantments(sword, none, none, context(helper, pos, sword));
        helper.assertTrue(!available.contains(Enchantments.SHARPNESS), "Sharpness is offered next to a Filtering Shelf holding it");
        helper.assertTrue(available.contains(Enchantments.SMITE), "Smite should still be offered");
        helper.succeed();
    }

    /** Apotheosis shelves count as bookshelves for the shrine discount (inner ring on crying obsidian). */
    @GameTest(template = TEMPLATE)
    public static void apotheosisShelvesCountForShrineDiscount(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        Block hellshelf = apotheosisBlock("hellshelf");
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

    /**
     * Arcana lowers the price of rare enchantments, but removing them anywhere (even at a table without Arcana or a
     * shrine) never gives back more XP than buying them cost at the best table.
     */
    @GameTest(template = TEMPLATE)
    public static void arcanaDiscountCannotBeTurnedIntoXp(GameTestHelper helper) {
        if (skipWithoutApotheosis(helper)) {
            return;
        }
        BlockPos pos = placeTable(helper);
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        Enchantment silkTouch = Enchantments.SILK_TOUCH;
        Object2IntMap<Enchantment> none = new Object2IntOpenHashMap<>();
        Object2IntMap<Enchantment> buy = TestSupport.levels(silkTouch, 1);

        int bareCost = CostUtils.getExperienceCost(buy, none, context(helper, pos, pickaxe));
        int normalCost = CostUtils.getExperienceCost(buy, none, VanillaRules.INSTANCE);

        fillApotheosisShelves(helper, apotheosisBlock("echoing_deepshelf"));
        EnchantingContext rich = context(helper, pos, pickaxe);
        int richCost = CostUtils.getExperienceCost(buy, none, rich);

        ItemStack silky = pickaxe.copy();
        silky.enchant(silkTouch, 1);
        for (BlockPos offset : EnchantmentTableBlock.BOOKSHELF_OFFSETS) {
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
}
