package io.github.frqnny.darkenchanting.network;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.blockentity.RavenDarkEnchanterBlockEntity;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: update the custom Apothic Enchanting stats stored on the player's open Raven Dark Enchanter.
 * Ignored when Apothic Enchanting is not installed or the open table is not a Raven Dark Enchanter.
 */
public record SetRavenStatsPacket(int eterna, int quanta, int arcana, boolean stable, boolean treasure) implements CustomPacketPayload {

    public static final Type<SetRavenStatsPacket> TYPE = new Type<>(DarkEnchanting.id("set_raven_stats"));
    public static final StreamCodec<FriendlyByteBuf, SetRavenStatsPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetRavenStatsPacket::eterna,
            ByteBufCodecs.VAR_INT, SetRavenStatsPacket::quanta,
            ByteBufCodecs.VAR_INT, SetRavenStatsPacket::arcana,
            ByteBufCodecs.BOOL, SetRavenStatsPacket::stable,
            ByteBufCodecs.BOOL, SetRavenStatsPacket::treasure,
            SetRavenStatsPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetRavenStatsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                apply(serverPlayer, packet.eterna, packet.quanta, packet.arcana, packet.stable, packet.treasure);
            }
        });
    }

    public static void apply(ServerPlayer player, int eterna, int quanta, int arcana, boolean stable, boolean treasure) {
        if (!EnchantingRules.get().supportsTableStats()) {
            return;
        }
        if (!(player.containerMenu instanceof DarkEnchanterMenu menu) || !menu.stillValid(player)) {
            return;
        }

        int maxEterna = EnchantingRules.get().maxPlayerEterna(player);
        int clampedEterna = Mth.clamp(eterna, 0, maxEterna);
        int clampedQuanta = Mth.clamp(quanta, 0, 100);
        int clampedArcana = Mth.clamp(arcana, 0, 100);

        menu.access.execute((level, pos) -> {
            if (level.getBlockEntity(pos) instanceof RavenDarkEnchanterBlockEntity raven) {
                raven.setStats(clampedEterna, clampedQuanta, clampedArcana, stable, treasure);
            }
        });
    }
}
