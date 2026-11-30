package io.github.frqnny.darkenchanting.gametest;

import com.mojang.authlib.GameProfile;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.network.ApplyEnchantmentsPacket;
import io.github.frqnny.darkenchanting.network.ApplyInfusionPacket;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.UUID;

/** Helpers shared by the core and Apothic Enchanting game tests. */
final class TestSupport {
    private TestSupport() {
    }

    static Holder<Enchantment> holder(ServerLevel level, ResourceKey<Enchantment> key) {
        return level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
    }

    @SuppressWarnings("unchecked")
    static Object2IntMap<Holder<Enchantment>> levels(Object... enchantmentsAndLevels) {
        Object2IntMap<Holder<Enchantment>> map = new Object2IntOpenHashMap<>();
        for (int i = 0; i < enchantmentsAndLevels.length; i += 2) {
            map.put((Holder<Enchantment>) enchantmentsAndLevels[i], (int) (Integer) enchantmentsAndLevels[i + 1]);
        }
        return map;
    }

    static Object2IntMap<Holder<Enchantment>> onStack(ItemStack stack) {
        return EnchantingUtils.getEnchantments(stack);
    }

    static EnchantingContext context(ServerLevel level, BlockPos pos, ItemStack stack) {
        return EnchantingRules.get().createContext(level, pos, stack);
    }

    /** A survival player with a packet listener on a channel-less connection. */
    static ServerPlayer survivalPlayer(GameTestHelper helper, BlockPos tablePos, int xpLevels) {
        ServerLevel level = helper.getLevel();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "dark-enchanting-test");
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(profile, false));
        // The server only accepts requests from players within reach of the block (menu#stillValid).
        player.moveTo(tablePos.getX() + 0.5D, tablePos.getY() + 1.0D, tablePos.getZ() + 0.5D);
        player.experienceProgress = 0.0F;
        player.setExperienceLevels(xpLevels);
        return player;
    }

    /** Puts {@code stack} into a fresh Dark Enchanter menu, sends the enchant request and returns the slot's item. */
    static ItemStack runEnchant(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack, Object2IntMap<Holder<Enchantment>> request) {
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
