# Changelog

## 1.2.0 - 2026-12-13 (26.1.2 NeoForge)

- Ported Dark Enchanting Umbra 1.2.0 to Minecraft 26.1.2 on NeoForge (Java 25, Gradle 9.2.1, zero required library dependencies):
  - Migrated to unobfuscated 26.1 APIs (`Identifier`, `GuiGraphicsExtractor`, `MouseButtonEvent`, `RenderPipelines`, `BlockEntityRenderer` render states + `SubmitNodeCollector`, `ValueInput`/`ValueOutput`, `ClientPacketDistributor`, `DeferredRegister` ID-setting helpers, `DataComponents.TOOL`).
  - Added 1.21.4+ client item definitions (`assets/dark_enchanting/items/*.json`) and updated crafting recipes to string ingredient format.
  - Updated optional Apothic Enchanting integration to `apothic_enchanting` 2.0+ (`26.1.2-2.1.0`, `EnchantmentInfo` holder parameters and `ItemStackTemplate` infusion outputs).
  - Updated dev-only GameTests (`RegisterGameTestsEvent` / `FunctionGameTestInstance`) and screenshot automation.

## 1.2.0 - 2026-12-06 (1.21.1 NeoForge)

- Added optional enchantment description tooltips when hovering sliders in the Dark Enchanter: automatically reads standard `enchantment.<ns>.<path>.desc` / `.description` translation keys (compatible with Enchantment Descriptions, Apothic Enchanting, and resource packs; toggleable via client config `showEnchantmentDescriptions`).
- Added the **Dark Enchanter of the Raven** (`dark_enchanting:raven_dark_enchanter`) with a compact vanilla-styled Raven Stats panel below the left cost tooltip (leaving the right side free for JEI/EMI/REI) to manually customize Eterna, Quanta, Arcana, Quantic Stability, and Treasure without surrounding shelves (craftable from `apothic_enchanting:raven_enchanting_table` or upgraded via `TableUpgradeItem` when Apothic Enchanting is installed; safely behaves like a normal Dark Enchanter without it).
- Respected players' `apothic_enchanting:max_eterna` attribute cap when calculating enchanting power, displaying table stats, and checking infusions.
- `TableUpgradeItem` and the Dark Enchanter recipe now also accept the cosmetic `apothic_enchanting:apothic_enchanting_table` via `#dark_enchanting:upgradeable_tables`, while `apothic_enchanting:raven_enchanting_table` upgrades directly into the Raven Dark Enchanter via `#dark_enchanting:upgradeable_raven_tables`.
- Fixed: singleplayer multi-threading crash (`Accessing LegacyRandomSource from multiple threads`) caused by ticking the floating book animation with a shared `RandomSource` on both server and client threads.
- The network protocol version changed to `4` (`SetRavenStatsPacket`): 1.2.0 clients and servers only connect to 1.2.0.

## 1.1.0 - 2026-11-30 (1.21.1 NeoForge)

- Ported Dark Enchanting Umbra to Minecraft 1.21.1 on NeoForge (Java 21, zero required library dependencies):
  - Data-driven enchantments (`Holder<Enchantment>`, `ItemEnchantments` data components, `#minecraft:curse` / `#minecraft:treasure` / `#dark_enchanting:disabled` tags) and 1.21 singular datapack paths.
  - NeoForge `CustomPacketPayload` networking (protocol version 3).
  - Registered NeoForge's built-in in-game `ConfigurationScreen` with translated option labels and tooltips (English, Simplified Chinese, Russian), plus block/enchantment tag translations.
- Optional Apothic Enchanting (`apothic_enchanting` 1.6+) integration:
  - Adapted to 1.21.1's 1:1 Eterna scale (0–100), Quanta with boolean Quantic Stability (`stable`), Arcana weight adjustment, Treasure/Filtering shelves, and `InfusionRecipe` infusion at the Dark Enchanter.
- XP cost improvements:
  - Removing curse enchantments now costs XP by default (`curseRemovalCostsXP`, configurable).
  - Added `takingOffLevelsCostsXP` (default `false`) to optionally make removing ordinary enchantments cost XP instead of refunding it.
  - Experience costs are now calculated in floating-point and rounded only at the end for better precision.

## 1.1.0 - 2026-11-30 (1.20.1 Forge)

- Optional Apotheosis integration (with its enchantment module enabled):
  - Apotheosis' shelves around the Dark Enchanter (2 blocks away, bottom two layers, like its own table) decide which levels can be added. By default only the levels above an enchantment's normal max need Eterna; Quanta adds to it in proportion to Rectification. See `levelGating` in the `[apotheosis]` section of the server config.
  - Arcana makes rarer enchantments cheaper (at most `maxArcanaDiscount`, 50% by default). Refunds for removing them are priced at that best discount, so they never exceed what buying cost.
  - Filtering Shelves hide enchantments, treasure enchantments need a Treasure Shelf, and enchantments Apotheosis marks as not discoverable are not offered.
  - Levels above the normal max cost more per level (`overLevelCostFactor`).
  - Apotheosis' shelves count as bookshelves for the shrine discount.
  - The cost panel shows the table's Eterna, Quanta, Arcana and Rectification. Hovering a slider that stops below the enchantment's max level says why: the Eterna the next level needs, a missing Treasure Shelf, or a Filtering Shelf.
  - Infusion: items used in Apotheosis' enchanting recipes (e.g. a Hellshelf) go into the Dark Enchanter, and an Infuse button turns them into the result once the table's Eterna, Quanta and Arcana meet the recipe. Its tooltip lists the requirements. It costs the XP of the three levels below the recipe's Eterna level, like at Apotheosis' table, with the shrine discount and no lapis (`infusionCostFactor`).
  - The network protocol version changed: 1.1.0 clients and servers only connect to 1.1.0.
- Config options now have translation keys and tooltips in English, Simplified Chinese and Russian (for in-game config screen mods).
- Levels above X are shown as numbers when no translation exists.
- Fixed: enchantment levels above the normal max (e.g. from loot or other mods) were silently removed when other enchantments on the item were changed. They are now kept and can be lowered.
- Fixed: the server applied enchant requests for enchantments the screen does not offer (not applicable, incompatible or deactivated in the config). Such requests are now ignored.

## 1.0.0 - 2026-11-09

First release of Dark Enchanting Umbra, a Forge port of Dark Enchanting 1.0.4 (Fabric 1.20.1) by Frqnny, for Minecraft 1.20.1, 1.19.2, 1.18.2 and 1.16.5.

Changes compared to the original:

- Ported from Fabric to Forge; mod id `dark_enchanting`.
- Enchanting screen rebuilt with vanilla widgets; fits the smallest "Auto" GUI scale (320x240).
- The screen stays open after enchanting or repairing, and refreshes for the updated item.
- Forge config files (client particles; server costs synced to players) replace OmegaConfig.
- Screen text is translatable (English, Simplified Chinese, Russian).
- Fixed: the above-max-level check was inverted and allowed levels above the maximum.
- Fixed: the `disabled` enchantment tag never matched.
- Fixed: the server trusted the client's block position, did not check reach, and could modify an empty stack.
- Fixed: the enchanting sound always played in the Overworld.
- Fixed: the enchanting slot accepted whole stacks; it now holds one item.
- Ships the GPL-3.0 text (COPYING) next to the LGPL-3.0 license.
