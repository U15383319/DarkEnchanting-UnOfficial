package io.github.frqnny.darkenchanting.gametest;

import com.mojang.authlib.GameProfile;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.network.ApplyEnchantmentsPacket;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import io.github.frqnny.darkenchanting.util.PlayerUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketDirection;
import net.minecraft.network.play.ServerPlayNetHandler;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.IWorldPosCallable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.ForgeConfigSpec;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tests for server-side request validation and preserving pre-existing enchantment levels above the normal max.
 * Run by {@link CompatTestRunner} via {@code ./gradlew runServer -PcompatTests}.
 */
public class EnchantRequestTests {
    private static ServerPlayerEntity survivalPlayer(TestHelper helper, BlockPos pos) {
        ServerWorld level = helper.getLevel();
        ServerPlayerEntity player = new ServerPlayerEntity(level.getServer(), level, new GameProfile(UUID.randomUUID(), "dark-enchanting-req-test"),
                new PlayerInteractionManager(level));
        new ServerPlayNetHandler(level.getServer(), new NetworkManager(PacketDirection.SERVERBOUND), player);
        player.moveTo(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
        player.experienceProgress = 0.0F;
        player.setExperienceLevels(1000);
        return player;
    }

    private static ItemStack runEnchant(ServerPlayerEntity player, ServerWorld level, BlockPos pos, ItemStack stack, Object2IntMap<Enchantment> request) {
        DarkEnchanterMenu menu = new DarkEnchanterMenu(1, player.inventory, IWorldPosCallable.create(level, pos));
        player.containerMenu = menu;
        menu.getSlot(0).set(stack.copy());
        ApplyEnchantmentsPacket.apply(player, request);
        return menu.getEnchantStack().copy();
    }

    private static Object2IntMap<Enchantment> map(Object... entries) {
        Object2IntMap<Enchantment> m = new Object2IntOpenHashMap<>();
        for (int i = 0; i < entries.length; i += 2) {
            m.put((Enchantment) entries[i], (Integer) entries[i + 1]);
        }
        return m;
    }

    private static boolean check(TestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
            return false;
        }
        return true;
    }

    /**
     * An item already holding an enchantment above its normal max keeps that level when other enchantments are edited,
     * allows lowering it, and still rejects raising it further above max.
     */
    public static void aboveMaxExistingLevelIsKeptAndCanBeLowered(TestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, ModBlocks.DARK_ENCHANTER.get());
        BlockPos pos = helper.absolutePos(rel);
        ServerWorld level = helper.getLevel();
        ServerPlayerEntity player = survivalPlayer(helper, pos);

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(Enchantments.SHARPNESS, 10);

        Object2IntMap<Enchantment> onStack = new Object2IntOpenHashMap<>(EnchantmentHelper.getEnchantments(sword));
        if (!check(helper, EnchantingUtils.getSelectableMaxLevel(Enchantments.SHARPNESS, onStack) == 10,
                "selectable max level should extend to owned level 10")) {
            return;
        }

        // Add Unbreaking III while keeping Sharpness X
        ItemStack edited = runEnchant(player, level, pos, sword, map(Enchantments.SHARPNESS, 10, Enchantments.UNBREAKING, 3));
        Map<Enchantment, Integer> editedEnchs = EnchantmentHelper.getEnchantments(edited);
        if (!check(helper, Integer.valueOf(10).equals(editedEnchs.get(Enchantments.SHARPNESS)),
                "Sharpness 10 should be preserved when adding Unbreaking, got " + editedEnchs)) {
            return;
        }
        if (!check(helper, Integer.valueOf(3).equals(editedEnchs.get(Enchantments.UNBREAKING)),
                "Unbreaking 3 should be applied, got " + editedEnchs)) {
            return;
        }

        // Lower Sharpness X -> VII (still above normal max 5)
        ItemStack lowered = runEnchant(player, level, pos, edited, map(Enchantments.SHARPNESS, 7, Enchantments.UNBREAKING, 3));
        Map<Enchantment, Integer> loweredEnchs = EnchantmentHelper.getEnchantments(lowered);
        if (!check(helper, Integer.valueOf(7).equals(loweredEnchs.get(Enchantments.SHARPNESS)),
                "Sharpness should lower to 7, got " + loweredEnchs)) {
            return;
        }

        // Reject raising Sharpness VII -> VIII (above normal max)
        int xpBefore = PlayerUtils.getTotalExperience(player);
        ItemStack rejected = runEnchant(player, level, pos, lowered, map(Enchantments.SHARPNESS, 8, Enchantments.UNBREAKING, 3));
        if (!check(helper, Integer.valueOf(7).equals(EnchantmentHelper.getEnchantments(rejected).get(Enchantments.SHARPNESS)),
                "Raising Sharpness above max (7 -> 8) must be rejected")) {
            return;
        }
        if (!check(helper, PlayerUtils.getTotalExperience(player) == xpBefore,
                "Rejected above-max raise must not charge XP")) {
            return;
        }

        helper.succeed();
    }

    /**
     * Server must ignore requests that add inapplicable, incompatible, above-max, or config-deactivated enchantments
     * without changing the item or charging XP.
     */
    @SuppressWarnings("unchecked")
    public static void invalidServerRequestsAreIgnored(TestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, ModBlocks.DARK_ENCHANTER.get());
        BlockPos pos = helper.absolutePos(rel);
        ServerWorld level = helper.getLevel();
        ServerPlayerEntity player = survivalPlayer(helper, pos);

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);

        // 1. Inapplicable enchantment (Silk Touch on a sword)
        int xpBefore = PlayerUtils.getTotalExperience(player);
        ItemStack res1 = runEnchant(player, level, pos, sword, map(Enchantments.SILK_TOUCH, 1));
        if (!check(helper, EnchantmentHelper.getEnchantments(res1).isEmpty() && PlayerUtils.getTotalExperience(player) == xpBefore,
                "Inapplicable enchantment request must be ignored")) {
            return;
        }

        // 2. Incompatible pair (Sharpness + Smite)
        xpBefore = PlayerUtils.getTotalExperience(player);
        ItemStack res2 = runEnchant(player, level, pos, sword, map(Enchantments.SHARPNESS, 1, Enchantments.SMITE, 1));
        if (!check(helper, EnchantmentHelper.getEnchantments(res2).isEmpty() && PlayerUtils.getTotalExperience(player) == xpBefore,
                "Incompatible enchantment request must be ignored")) {
            return;
        }

        // 3. Level above normal max on an unenchanted sword
        xpBefore = PlayerUtils.getTotalExperience(player);
        ItemStack res3 = runEnchant(player, level, pos, sword, map(Enchantments.SHARPNESS, 6));
        if (!check(helper, EnchantmentHelper.getEnchantments(res3).isEmpty() && PlayerUtils.getTotalExperience(player) == xpBefore,
                "Above-max enchantment request must be ignored")) {
            return;
        }

        // 4. Enchantment deactivated in Dark Enchanting config
        try {
            Field cfgField = DarkEnchantingConfig.class.getDeclaredField("CONFIG_ENCHANTMENTS");
            cfgField.setAccessible(true);
            ForgeConfigSpec.ConfigValue<List<? extends String>> cfgVal =
                    (ForgeConfigSpec.ConfigValue<List<? extends String>>) cfgField.get(null);
            Field cacheField = DarkEnchantingConfig.class.getDeclaredField("parsedEnchantments");
            cacheField.setAccessible(true);

            List<? extends String> original = cfgVal.get();
            cfgVal.set(List.of("minecraft:sharpness,false,1.0,1.0"));
            cacheField.set(null, null);
            try {
                xpBefore = PlayerUtils.getTotalExperience(player);
                ItemStack res4 = runEnchant(player, level, pos, sword, map(Enchantments.SHARPNESS, 1));
                if (!check(helper, EnchantmentHelper.getEnchantments(res4).isEmpty() && PlayerUtils.getTotalExperience(player) == xpBefore,
                        "Config-deactivated enchantment request must be ignored")) {
                    return;
                }
            } finally {
                cfgVal.set(original);
                cacheField.set(null, null);
            }
        } catch (ReflectiveOperationException e) {
            helper.fail("Could not toggle configEnchantments: " + e);
            return;
        }

        helper.succeed();
    }
}
