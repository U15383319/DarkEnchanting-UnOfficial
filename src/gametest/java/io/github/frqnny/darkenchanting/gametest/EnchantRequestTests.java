package io.github.frqnny.darkenchanting.gametest;

import com.mojang.authlib.GameProfile;
import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.network.ApplyEnchantmentsPacket;
import io.github.frqnny.darkenchanting.util.BookcaseUtils;
import io.github.frqnny.darkenchanting.util.CostUtils;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import io.github.frqnny.darkenchanting.util.PlayerUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.UUID;

/**
 * Server-side handling of enchant requests: keeping owned levels above max and rejecting disallowed requests.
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
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "dark-enchanting-test"), null);
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player);
        player.moveTo(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
        player.experienceProgress = 0.0F;
        player.setExperienceLevels(1000);
        return new Table(level, pos, player);
    }

    private static Object2IntMap<Enchantment> levels(Object... enchantmentsAndLevels) {
        Object2IntMap<Enchantment> map = new Object2IntOpenHashMap<>();
        for (int i = 0; i < enchantmentsAndLevels.length; i += 2) {
            map.put((Enchantment) enchantmentsAndLevels[i], (int) (Integer) enchantmentsAndLevels[i + 1]);
        }
        return map;
    }

    private static ItemStack runEnchant(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack, Object2IntMap<Enchantment> request) {
        DarkEnchanterMenu menu = new DarkEnchanterMenu(1, player.getInventory(), ContainerLevelAccess.create(level, pos));
        player.containerMenu = menu;
        menu.getSlot(0).set(stack.copy());
        ApplyEnchantmentsPacket.apply(player, request);
        return menu.getEnchantStack().copy();
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    /** A level above the normal max (from loot, an anvil or another mod) must survive editing other enchantments. */
    @GameTest(template = TEMPLATE)
    public static void levelAboveMaxIsKeptWhenOtherEnchantmentsChange(GameTestHelper helper) {
        Table t = table(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        int overMax = Enchantments.SHARPNESS.getMaxLevel() + 2;
        sword.enchant(Enchantments.SHARPNESS, overMax);
        Object2IntMap<Enchantment> owned = new Object2IntOpenHashMap<>(EnchantmentHelper.getEnchantments(sword));

        Object2IntMap<Enchantment> request = levels(Enchantments.SHARPNESS, overMax, Enchantments.UNBREAKING, 1);
        int expectedCost = BookcaseUtils.applyDiscount(CostUtils.getExperienceCost(request, owned), t.level, t.pos);
        int xpBefore = PlayerUtils.getTotalExperience(t.player);
        ItemStack result = runEnchant(t.player, t.level, t.pos, sword, request);
        int charged = xpBefore - PlayerUtils.getTotalExperience(t.player);

        Map<Enchantment, Integer> applied = EnchantmentHelper.getEnchantments(result);
        check(helper, applied.getOrDefault(Enchantments.SHARPNESS, 0) == overMax,
                "Sharpness " + overMax + " was lost: " + applied);
        check(helper, applied.getOrDefault(Enchantments.UNBREAKING, 0) == 1, "Unbreaking was not added: " + applied);
        check(helper, Math.abs(charged - expectedCost) <= 1, "Expected " + expectedCost + " XP, charged " + charged);

        check(helper, EnchantingUtils.getSelectableMaxLevel(Enchantments.SHARPNESS, owned) == overMax,
                "Slider does not reach the owned level " + overMax);
        ItemStack lowered = runEnchant(t.player, t.level, t.pos, result, levels(Enchantments.SHARPNESS, overMax - 1, Enchantments.UNBREAKING, 1));
        check(helper, EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, lowered) == overMax - 1,
                "Owned level above max could not be lowered");
        helper.succeed();
    }

    /** Asking for levels above max, or for an enchantment that is not offered, changes nothing. */
    @GameTest(template = TEMPLATE)
    public static void requestsBeyondWhatIsOfferedAreRejected(GameTestHelper helper) {
        Table t = table(helper);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        int xpBefore = PlayerUtils.getTotalExperience(t.player);

        int tooHigh = Enchantments.SHARPNESS.getMaxLevel() + 1;
        ItemStack raised = runEnchant(t.player, t.level, t.pos, sword, levels(Enchantments.SHARPNESS, tooHigh));
        check(helper, !raised.isEnchanted(), "Sharpness " + tooHigh + " was applied above max level");

        ItemStack wrong = runEnchant(t.player, t.level, t.pos, sword, levels(Enchantments.ALL_DAMAGE_PROTECTION, 1));
        check(helper, !wrong.isEnchanted(), "An enchantment the item cannot have was applied");

        check(helper, !Enchantments.SMITE.isCompatibleWith(Enchantments.BANE_OF_ARTHROPODS), "Test premise: Smite and Bane should be incompatible");
        ItemStack both = runEnchant(t.player, t.level, t.pos, sword, levels(Enchantments.SMITE, 1, Enchantments.BANE_OF_ARTHROPODS, 1));
        check(helper, !both.isEnchanted(), "Incompatible enchantments were applied together");

        check(helper, PlayerUtils.getTotalExperience(t.player) == xpBefore, "XP was charged for a rejected request");
        helper.succeed();
    }
}
