package io.github.frqnny.darkenchanting.network;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import io.github.frqnny.darkenchanting.rules.Infusion;
import io.github.frqnny.darkenchanting.util.BookcaseUtils;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: infuse the item in the open Dark Enchanter (Apothic Enchanting's enchanting recipes). The server
 * finds the recipe again from the blocks around the table, so the client only asks.
 */
public record ApplyInfusionPacket() implements CustomPacketPayload {

    public static final Type<ApplyInfusionPacket> TYPE = new Type<>(DarkEnchanting.id("apply_infusion"));
    public static final StreamCodec<FriendlyByteBuf, ApplyInfusionPacket> STREAM_CODEC = StreamCodec.unit(new ApplyInfusionPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ApplyInfusionPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                apply(serverPlayer);
            }
        });
    }

    /**
     * Server side: charge XP and replace the item in the player's open Dark Enchanter with its infused result.
     * Nothing happens when the table does not meet the recipe or the player has too little XP.
     */
    public static void apply(ServerPlayer player) {
        if (!(player.containerMenu instanceof DarkEnchanterMenu menu) || !menu.stillValid(player)) {
            return;
        }

        menu.access.execute((level, pos) -> {
            ItemStack stack = menu.getEnchantStack();
            if (stack.isEmpty()) {
                return;
            }
            Infusion infusion = EnchantingRules.get().createContext(level, pos, stack, player).findInfusion(stack);
            if (infusion == null || !infusion.isAvailable()) {
                return;
            }

            int xpCost = BookcaseUtils.applyDiscount(infusion.experienceCost(), BookcaseUtils.getDiscount(level, pos));
            if (EnchantingUtils.chargeExperience(player, xpCost)) {
                ItemStack result = infusion.assemble(stack);
                menu.setEnchantStack(result);
                player.awardStat(Stats.ENCHANT_ITEM);
                CriteriaTriggers.ENCHANTED_ITEM.trigger(player, result, 1);
                level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.2F + 0.9F);
            }
        });
    }
}
