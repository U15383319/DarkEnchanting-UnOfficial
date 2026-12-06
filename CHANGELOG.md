# Changelog

## 1.0.1 - 2026-12-06

- Hovering an enchantment slider now shows its localized description tooltip when standard `enchantment.<namespace>.<path>.desc` or `.description` language keys exist (compatible with Enchantment Descriptions and resource packs); configurable via `showEnchantmentDescriptions` in the client config.
- Config options now have translation keys and tooltips in English, Simplified Chinese and Russian (for in-game config screen mods).
- Levels above X are shown as numbers when no translation exists.
- Fixed: enchantment levels above the normal max (e.g. from loot or other mods) were silently removed when other enchantments on the item were changed. They are now kept and can be lowered.
- Fixed: the server applied enchant requests for enchantments the screen does not offer (not applicable, incompatible or deactivated in the config). Such requests are now ignored.
- Fixed: worked around ModernUI adding sub-pixel cursor offsets to fixed-position tooltips, preventing the left cost panel from jittering when moving the mouse.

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
