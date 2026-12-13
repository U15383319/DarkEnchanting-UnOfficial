An unofficial NeoForge/Forge port of [Dark Enchanting](https://github.com/frqnny/dark-enchanting) by **Frqnny**, originally a Fabric mod. Ported and maintained by **Gvxwsur**, and not affiliated with or endorsed by the original author.

## Features

- **Dark Enchanter**: put an item in and pick its enchantments directly with one slider per enchantment, paying with experience. Lowering a slider removes an enchantment and refunds part of its cost (configurable; removing curses costs XP by default). The same table repairs items with experience.
- **Shrine discount**: rings of crying obsidian, bookshelves and Dark Conduits on obsidian pillars around the table make enchanting and repairing cheaper (up to 50% with the default config).
- **Table Upgrade**: shift-right-click a vanilla enchanting table (or any table in `#dark_enchanting:upgradeable_tables` on 1.21.1+) to turn it into a Dark Enchanter in place.
- **Modded & data-driven enchantments**: works with enchantments added by other mods or datapacks, preserves existing levels above the normal maximum when changing other enchantments, and supports hovering sliders to show localized enchantment descriptions whenever standard `.desc` / `.description` language keys are loaded (zero-dependency compatibility with [Enchantment Descriptions](https://www.curseforge.com/minecraft/mc-mods/enchantment-descriptions), Apothic Enchanting, and description resource packs; toggleable in the client config).
- **Optional [Apothic Enchanting](https://www.curseforge.com/minecraft/mc-mods/apothic-enchanting) (26.1.2 / 1.21.1) / [Apotheosis](https://www.curseforge.com/minecraft/mc-mods/apotheosis) (1.20.1) integration**:
  - Shelves in the shrine's inner ring (bottom two layers) unlock the higher enchantment levels added by the mod, Arcana makes rare enchantments cheaper, and Filtering and Treasure Shelves work as at its own table.
  - The screen displays the table's Eterna, Quanta, Arcana and Quantic Stability (Rectification on 1.20.1), and hovering a capped slider shows what stats the next level requires.
  - Items used in enchanting infusion recipes can be infused at the Dark Enchanter too. The shrine discount is unchanged and counts modded shelves as bookshelves.
  - On 26.1.2 and 1.21.1, respects per-player `max_eterna` caps and adds the **Dark Enchanter of the Raven** (crafted from or upgraded from Apothic Enchanting's Enchanting Table of the Raven), allowing direct adjustment of Eterna, Quanta, Arcana, Quantic Stability and Treasure right inside the screen.

## Requirements

- **NeoForge** for Minecraft 26.1.2 (Java 25) or 1.21.1 (Java 21), or **Forge** for Minecraft 1.20.1, 1.19.2, 1.18.2 (Java 17) or 1.16.5 (Java 11+).
- No required library dependencies (no Architectury API, LibGui or OmegaConfig). Apothic Enchanting (2.0+ on 26.1.2, 1.6+ on 1.21.1) / Apotheosis (7.4+ on 1.20.1) and Enchantment Descriptions are optional.
- Install on both the client and the server.

## Differences from the original

- Pure NeoForge (26.1.2 / 1.21.1) / Forge (1.16.5–1.20.1) with no required dependencies; mod id is `dark_enchanting`.
- Adds optional Apothic Enchanting (26.1.2 / 1.21.1, including the Dark Enchanter of the Raven) / Apotheosis (1.20.1) integration, plus zero-dependency enchantment description tooltips when `.desc` / `.description` language keys are present.
- The enchanting screen is rebuilt with vanilla widgets. It fits the smallest "Auto" GUI scale (320x240), avoids overlapping JEI/EMI panels, works smoothly with ModernUI, and stays open after enchanting or repairing like the vanilla enchanting table.
- Settings use NeoForge/Forge config files: a client config (shrine particles, enchantment descriptions) and a per-world server config (costs, rules and `[apotheosis]` integration settings, synced to players). On NeoForge, the built-in in-game config screen is registered directly.
- Screen, tag and config option text (including tooltips) is translatable (English, Simplified Chinese, Russian).
- Fixes for problems in the original 1.20.1 Fabric version: an inverted max-level check, a "disabled enchantments" tag that never matched, missing server-side validation on enchant requests, above-max enchantments being silently stripped when editing other enchantments, the enchanting sound always playing in the Overworld, and the enchanting slot accepting whole stacks.

## Source, issues and license

- Source code: <https://github.com/U15383319/DarkEnchanting-UnOfficial>
- Report issues on GitHub: <https://github.com/U15383319/DarkEnchanting-UnOfficial/issues>
- Licensed under LGPL-3.0, like the original mod. Based on Dark Enchanting 1.0.4 (Fabric) by Frqnny.
