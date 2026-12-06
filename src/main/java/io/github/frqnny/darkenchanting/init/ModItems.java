package io.github.frqnny.darkenchanting.init;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.item.TableUpgradeItem;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DarkEnchanting.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DarkEnchanting.MODID);

    public static final DeferredItem<Item> DARK_ENCHANTER = ITEMS.register("dark_enchanter",
            () -> new BlockItem(ModBlocks.DARK_ENCHANTER.get(), new Item.Properties()));
    public static final DeferredItem<Item> RAVEN_DARK_ENCHANTER = ITEMS.register("raven_dark_enchanter",
            () -> new BlockItem(ModBlocks.RAVEN_DARK_ENCHANTER.get(), new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("block.dark_enchanting.raven_dark_enchanter.desc").withStyle(ChatFormatting.GRAY));
                    if (!EnchantingRules.get().supportsTableStats()) {
                        tooltip.add(Component.translatable("block.dark_enchanting.raven_dark_enchanter.requires_apothic").withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
            });
    public static final DeferredItem<Item> DARK_TORCH = ITEMS.register("dark_conduit",
            () -> new StandingAndWallBlockItem(ModBlocks.DARK_TORCH.get(), ModBlocks.DARK_TORCH_WALL.get(), new Item.Properties(), Direction.DOWN));
    public static final DeferredItem<Item> TABLE_UPGRADE = ITEMS.register("table_upgrade",
            () -> new TableUpgradeItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DARK_ENCHANTING = TABS.register("dark_enchanting_group",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ModBlocks.DARK_ENCHANTER.get()))
                    .displayItems((params, output) -> {
                        output.accept(DARK_ENCHANTER.get());
                        if (EnchantingRules.get().supportsTableStats()) {
                            output.accept(RAVEN_DARK_ENCHANTER.get());
                        }
                        output.accept(DARK_TORCH.get());
                        output.accept(TABLE_UPGRADE.get());
                    })
                    .title(Component.translatable("itemGroup.dark_enchanting.dark_enchanting_group"))
                    .build());

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
