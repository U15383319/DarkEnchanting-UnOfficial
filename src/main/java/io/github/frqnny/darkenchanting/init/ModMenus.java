package io.github.frqnny.darkenchanting.init;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, DarkEnchanting.MODID);

    // The client receives the block position written by ServerPlayer#openMenu(provider, pos).
    public static final DeferredHolder<MenuType<?>, MenuType<DarkEnchanterMenu>> DARK_ENCHANTER = MENUS.register("dark_enchanter_gui",
            () -> IMenuTypeExtension.create((containerId, inventory, buf) ->
                    new DarkEnchanterMenu(containerId, inventory, ContainerLevelAccess.create(inventory.player.level(), buf.readBlockPos()))));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }
}
