package io.github.frqnny.darkenchanting.network;

import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import io.github.frqnny.darkenchanting.rules.Infusion;
import io.github.frqnny.darkenchanting.util.BookcaseUtils;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> server: infuse the item in the open Dark Enchanter (Apotheosis' enchanting recipes). The server finds the
 * recipe again from the blocks around the table, so the client only asks.
 */
public record ApplyInfusionPacket() {

    public static void encode(ApplyInfusionPacket packet, FriendlyByteBuf buf) {
    }

    public static ApplyInfusionPacket decode(FriendlyByteBuf buf) {
        return new ApplyInfusionPacket();
    }

    public static void handle(ApplyInfusionPacket packet, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null) {
            apply(player);
        }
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
            Infusion infusion = EnchantingRules.get().createContext(level, pos, stack).findInfusion(stack);
            if (infusion == null || !infusion.isAvailable()) {
                return;
            }

            int xpCost = BookcaseUtils.applyDiscount(infusion.experienceCost(), BookcaseUtils.getDiscount(level, pos));
            if (EnchantingUtils.chargeExperience(player, xpCost)) {
                ItemStack result = infusion.assemble(stack);
                menu.setEnchantStack(result);
                player.awardStat(Stats.ENCHANT_ITEM);
                CriteriaTriggers.ENCHANTED_ITEM.trigger(player, result, 1);
                level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, level.random.nextFloat() * 0.2F + 0.9F);
            }
        });
    }
}
