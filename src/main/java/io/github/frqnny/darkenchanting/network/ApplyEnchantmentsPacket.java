package io.github.frqnny.darkenchanting.network;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.rules.EnchantingContext;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import io.github.frqnny.darkenchanting.util.BookcaseUtils;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Client -> server: apply the selected enchantment levels to the item in the open Dark Enchanter.
 * The block position comes from the server-side menu instead of the packet.
 */
public record ApplyEnchantmentsPacket(Map<ResourceKey<Enchantment>, Integer> enchantments) implements CustomPacketPayload {

    public static final Type<ApplyEnchantmentsPacket> TYPE = new Type<>(DarkEnchanting.id("apply_enchantments"));

    public static final StreamCodec<FriendlyByteBuf, ApplyEnchantmentsPacket> STREAM_CODEC = StreamCodec.of(
            ApplyEnchantmentsPacket::encode,
            ApplyEnchantmentsPacket::decode
    );

    public static ApplyEnchantmentsPacket fromHolders(Object2IntMap<Holder<Enchantment>> selected) {
        Map<ResourceKey<Enchantment>, Integer> map = new LinkedHashMap<>(selected.size());
        for (var entry : selected.object2IntEntrySet()) {
            entry.getKey().unwrapKey().ifPresent(key -> map.put(key, entry.getIntValue()));
        }
        return new ApplyEnchantmentsPacket(map);
    }

    private static void encode(FriendlyByteBuf buf, ApplyEnchantmentsPacket packet) {
        buf.writeVarInt(packet.enchantments.size());
        for (var entry : packet.enchantments.entrySet()) {
            buf.writeResourceKey(entry.getKey());
            buf.writeVarInt(entry.getValue());
        }
    }

    private static ApplyEnchantmentsPacket decode(FriendlyByteBuf buf) {
        int size = Math.min(buf.readVarInt(), 256);
        Map<ResourceKey<Enchantment>, Integer> enchantments = new LinkedHashMap<>(size);
        for (int i = 0; i < size; i++) {
            ResourceKey<Enchantment> key = buf.readResourceKey(Registries.ENCHANTMENT);
            int level = buf.readVarInt();
            enchantments.put(key, level);
        }
        return new ApplyEnchantmentsPacket(enchantments);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ApplyEnchantmentsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                Registry<Enchantment> registry = serverPlayer.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
                Object2IntMap<Holder<Enchantment>> resolved = new Object2IntOpenHashMap<>(packet.enchantments.size());
                for (var entry : packet.enchantments.entrySet()) {
                    registry.getHolder(entry.getKey()).ifPresent(holder -> resolved.put(holder, entry.getValue().intValue()));
                }
                apply(serverPlayer, resolved);
            }
        });
    }

    /**
     * Server side: charge XP and apply {@code enchantments} to the item in the player's open Dark Enchanter.
     * Like the vanilla enchanting table, the menu stays open and the updated item is synced back into the slot.
     */
    public static void apply(ServerPlayer player, Object2IntMap<Holder<Enchantment>> enchantments) {
        if (!(player.containerMenu instanceof DarkEnchanterMenu menu) || !menu.stillValid(player)) {
            return;
        }

        menu.access.execute((level, pos) -> {
            ItemStack stack = menu.getEnchantStack();
            if (stack.isEmpty()) {
                return;
            }

            Object2IntMap<Holder<Enchantment>> currentEnchantments = EnchantingUtils.getEnchantments(stack);
            EnchantingContext context = EnchantingRules.get().createContext(level, pos, stack, player);
            // Only what the screen could offer at this table may be added (a modified client could ask for more).
            if (!EnchantingUtils.isRequestAllowed(level.registryAccess(), stack, enchantments, currentEnchantments, context)) {
                return;
            }
            if (EnchantingUtils.applyEnchantXP(player, enchantments, currentEnchantments, BookcaseUtils.getDiscount(level, pos), context)) {
                EnchantingUtils.set(enchantments, stack, context);
                player.awardStat(Stats.ENCHANT_ITEM);
                CriteriaTriggers.ENCHANTED_ITEM.trigger(player, stack, 1);
                menu.onEnchantStackModified();
                level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, level.random.nextFloat() * 0.2F + 0.9F);
            }
        });
    }
}
