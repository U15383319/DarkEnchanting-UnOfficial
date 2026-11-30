package io.github.frqnny.darkenchanting;

import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import io.github.frqnny.darkenchanting.init.ModItems;
import io.github.frqnny.darkenchanting.init.ModMenus;
import io.github.frqnny.darkenchanting.network.ModPackets;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(DarkEnchanting.MODID)
public class DarkEnchanting {
    // NeoForge/Forge mod ids must match [a-z][a-z0-9_]{1,63}, so the Fabric id "dark-enchanting" becomes "dark_enchanting".
    public static final String MODID = "dark_enchanting";

    public DarkEnchanting(IEventBus modBus, ModContainer modContainer) {
        ModBlocks.register(modBus);
        ModItems.register(modBus);
        ModMenus.register(modBus);
        DarkEnchantingConfig.register(modContainer, modBus);
        ModPackets.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
