# Dark Enchanting Umbra

An unofficial NeoForge/Forge port of [Dark Enchanting](https://github.com/frqnny/dark-enchanting) by **Frqnny**, originally a Fabric mod. Ported and maintained by **Gvxwsur**, and not affiliated with or endorsed by the original author.

## Supported versions

| Minecraft | Loader   | Java | Branch            |
|-----------|----------|------|-------------------|
| 26.1.2    | NeoForge | 25   | `main`            |
| 1.21.1    | NeoForge | 21   | `1.21.1-neoforge` |
| 1.20.1    | Forge    | 17   | `1.20.1-forge`    |
| 1.19.2    | Forge    | 17   | `1.19.2-forge`    |
| 1.18.2    | Forge    | 17   | `1.18.2-forge`    |
| 1.16.5    | Forge    | 11+  | `1.16.5-forge`    |

The mod must be installed on both the client and the server. It has no required dependencies besides NeoForge/Forge; Apothic Enchanting (26.1.2 / 1.21.1) / Apotheosis (1.20.1) is optional. The 1.16.5 build needs Java 11 or newer; the Java 8 runtime bundled with the old launcher cannot load it.

## Features

- **Dark Enchanter**: put an item in and pick its enchantments directly with one slider per enchantment, paying with experience. Lowering a slider removes an enchantment and refunds part of its cost (configurable; removing curses costs XP by default). The same table repairs items with experience.
- **Shrine discount**: rings of crying obsidian, bookshelves and Dark Conduits on obsidian pillars around the table make enchanting and repairing cheaper (up to 50% with the default config).
- **Table Upgrade**: shift-right-click a vanilla enchanting table (or any table in `#dark_enchanting:upgradeable_tables` on 1.21.1+) to turn it into a Dark Enchanter in place.
- **Modded & data-driven enchantments**: works with enchantments added by other mods or datapacks, preserves existing levels above the normal maximum when changing other enchantments, and displays localized description tooltips when hovering sliders whenever standard `.desc` / `.description` language keys exist (zero-dependency compatibility with [Enchantment Descriptions](https://www.curseforge.com/minecraft/mc-mods/enchantment-descriptions) and description resource packs; toggleable via `showEnchantmentDescriptions` in the client config).
- Optional [Apothic Enchanting](https://www.curseforge.com/minecraft/mc-mods/apothic-enchanting) integration (26.1.2 / 1.21.1) / [Apotheosis](https://www.curseforge.com/minecraft/mc-mods/apotheosis) integration (1.20.1): shelves in the shrine's inner ring (bottom two layers) unlock the higher levels added by the mod, Arcana makes rare enchantments cheaper, and Filtering and Treasure Shelves work as at its own table. The screen shows the table's stats, and hovering a capped slider tells what the next level needs. Items used in enchanting infusion recipes can be infused at the Dark Enchanter too. The shrine discount is unchanged and counts its shelves as bookshelves. Settings are in the `[apotheosis]` section of the server config.
- **Dark Enchanter of the Raven** (26.1.2 / 1.21.1 with Apothic Enchanting): crafted from or upgraded from Apothic Enchanting's Enchanting Table of the Raven; lets you directly set Eterna, Quanta, Arcana and Rectification with numeric inputs right inside the screen (positioned cleanly below the cost panel without overlapping JEI/EMI). Also respects per-player `max_eterna` caps.

## Differences from the original

- Pure NeoForge (26.1.2 / 1.21.1) / Forge (1.16.5–1.20.1) with **no required library dependencies** (no Architectury API, LibGui, or OmegaConfig). The mod id is `dark_enchanting`.
- Adds optional Apothic Enchanting (26.1.2 / 1.21.1, including the Dark Enchanter of the Raven) / Apotheosis (1.20.1) integration, plus zero-dependency enchantment description tooltips when `.desc` / `.description` language keys are present.
- The enchanting screen is rebuilt with vanilla widgets. It fits the smallest "Auto" GUI scale (320x240), avoids overlapping JEI/EMI, works smoothly with ModernUI, and stays open after enchanting or repairing, like the vanilla enchanting table.
- Settings are NeoForge/Forge config files: `config/dark_enchanting-client.toml` (particles and enchantment descriptions) and `<world>/serverconfig/dark_enchanting-server.toml` (costs and rules, synced to players). On NeoForge, the built-in in-game config screen is registered directly with translated labels and tooltips. Per-enchantment overrides use the format `"enchantmentId,activated,personalFactor,personalReceiveFactor"`.
- Screen, tag, and config option text (including tooltips) is translatable (English, Simplified Chinese, Russian).
- Fixes for problems in the original 1.20.1 Fabric version:
  - `shouldRejectEnchantmentAttemptsAboveMaxValue` was inverted and allowed levels above the maximum.
  - The `disabled` enchantment tag never matched.
  - The server trusted the block position sent by the client, did not check that the player was in reach, did not validate offered enchantments, and could modify an empty item stack.
  - Existing enchantments above the normal maximum were silently stripped when editing other enchantments.
  - The enchanting sound always played in the Overworld.
  - The enchanting slot accepted whole stacks.

See [CHANGELOG.md](CHANGELOG.md) for the release history.

## Building

```bash
./gradlew build
```

The jar is written to `build/libs/`. Each Minecraft version lives on its own branch (see the table above).

Automated GameTests run on a throwaway world:

- 26.1.2 standalone: `./gradlew runGameTestServer`
- 26.1.2 with Apothic Enchanting: `./gradlew runGameTestServer -Papotheosis`

## License

Licensed under the GNU Lesser General Public License v3.0, like the original mod: see [LICENSE](LICENSE) (LGPL-3.0) and [COPYING](COPYING) (GPL-3.0, which the LGPL builds on).

Based on Dark Enchanting by Frqnny (<https://github.com/frqnny/dark-enchanting>). Ported and maintained by Gvxwsur for NeoForge 26.1.2 & 1.21.1 and Forge 1.20.1, 1.19.2, 1.18.2 and 1.16.5.
