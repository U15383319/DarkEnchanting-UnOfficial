package io.github.frqnny.darkenchanting.gametest;

import com.mojang.authlib.GameProfile;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.network.ApplyEnchantmentsPacket;
import io.github.frqnny.darkenchanting.network.ApplyInfusionPacket;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.UUID;

/** Helpers shared by the rules and Apotheosis game tests. */
final class TestSupport {
    private TestSupport() {
    }

    static Object2IntMap<Enchantment> levels(Object... enchantmentsAndLevels) {
        Object2IntMap<Enchantment> map = new Object2IntOpenHashMap<>();
        for (int i = 0; i < enchantmentsAndLevels.length; i += 2) {
            map.put((Enchantment) enchantmentsAndLevels[i], (int) (Integer) enchantmentsAndLevels[i + 1]);
        }
        return map;
    }

    static Object2IntMap<Enchantment> onStack(ItemStack stack) {
        return new Object2IntOpenHashMap<>(EnchantmentHelper.getEnchantments(stack));
    }

    static EnchantingContext context(ServerLevel level, BlockPos pos, ItemStack stack) {
        return EnchantingRules.get().createContext(level, pos, stack);
    }

    /** A survival player with a packet listener on a channel-less connection (see MajruszCompatTests). */
    static ServerPlayer survivalPlayer(GameTestHelper helper, BlockPos tablePos, int xpLevels) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "dark-enchanting-test"));
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player);
        // The server only accepts requests from players within reach of the block (menu#stillValid).
        player.moveTo(tablePos.getX() + 0.5D, tablePos.getY() + 1.0D, tablePos.getZ() + 0.5D);
        player.experienceProgress = 0.0F;
        player.setExperienceLevels(xpLevels);
        return player;
    }

    /** Puts {@code stack} into a fresh Dark Enchanter menu, sends the enchant request and returns the slot's item. */
    static ItemStack runEnchant(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack, Object2IntMap<Enchantment> request) {
        DarkEnchanterMenu menu = new DarkEnchanterMenu(1, player.getInventory(), ContainerLevelAccess.create(level, pos));
        player.containerMenu = menu;
        menu.getSlot(0).set(stack.copy());
        ApplyEnchantmentsPacket.apply(player, request);
        return menu.getEnchantStack().copy();
    }

    /** Puts {@code stack} into a fresh Dark Enchanter menu, sends the infuse request and returns the slot's item. */
    static ItemStack runInfusion(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
        DarkEnchanterMenu menu = new DarkEnchanterMenu(1, player.getInventory(), ContainerLevelAccess.create(level, pos));
        player.containerMenu = menu;
        menu.getSlot(0).set(stack.copy());
        ApplyInfusionPacket.apply(player);
        return menu.getEnchantStack().copy();
    }

    static DarkEnchanterMenu menu(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return new DarkEnchanterMenu(1, player.getInventory(), ContainerLevelAccess.create(level, pos));
    }
}
