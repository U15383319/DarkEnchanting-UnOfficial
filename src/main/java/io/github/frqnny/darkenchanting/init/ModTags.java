package io.github.frqnny.darkenchanting.init;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;

public class ModTags {
    // dark_enchanting:bookshelves contains minecraft:bookshelf plus the optional #forge:bookshelves and #c:bookshelves tags.
    public static final TagKey<Block> BOOKSHELVES = TagKey.create(Registries.BLOCK, DarkEnchanting.id("bookshelves"));
    // Loaded from data/dark_enchanting/tags/enchantment/disabled.json
    public static final TagKey<Enchantment> DISABLED = TagKey.create(Registries.ENCHANTMENT, DarkEnchanting.id("disabled"));
    public static final TagKey<Block> CRYING_OBSIDIAN = TagKey.create(Registries.BLOCK, DarkEnchanting.id("crying_obsidian"));
    // Enchanting tables that TableUpgradeItem can upgrade and the Dark Enchanter recipe accepts (vanilla + optional Apothic cosmetic table).
    public static final TagKey<Block> UPGRADEABLE_TABLES = TagKey.create(Registries.BLOCK, DarkEnchanting.id("upgradeable_tables"));
    public static final TagKey<Item> UPGRADEABLE_TABLE_ITEMS = TagKey.create(Registries.ITEM, DarkEnchanting.id("upgradeable_tables"));
    // Raven enchanting tables that TableUpgradeItem upgrades directly into the Raven Dark Enchanter.
    public static final TagKey<Block> UPGRADEABLE_RAVEN_TABLES = TagKey.create(Registries.BLOCK, DarkEnchanting.id("upgradeable_raven_tables"));
}
