package io.github.frqnny.darkenchanting.network;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModPackets {
    // 4: adds SetRavenStatsPacket for the Raven Dark Enchanter
    private static final String PROTOCOL_VERSION = "4";

    public static void register(IEventBus modBus) {
        modBus.addListener(ModPackets::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToServer(ApplyEnchantmentsPacket.TYPE, ApplyEnchantmentsPacket.STREAM_CODEC, ApplyEnchantmentsPacket::handle);
        registrar.playToServer(ApplyRepairPacket.TYPE, ApplyRepairPacket.STREAM_CODEC, ApplyRepairPacket::handle);
        registrar.playToServer(ApplyInfusionPacket.TYPE, ApplyInfusionPacket.STREAM_CODEC, ApplyInfusionPacket::handle);
        registrar.playToServer(SetRavenStatsPacket.TYPE, SetRavenStatsPacket.STREAM_CODEC, SetRavenStatsPacket::handle);
    }
}
