package io.github.frqnny.darkenchanting.config;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * NeoForge config files:
 * <ul>
 *     <li>Client config ({@code config/dark_enchanting-client.toml}): visual-only options.</li>
 *     <li>Server config ({@code <world>/serverconfig/dark_enchanting-server.toml}): cost and rule options, synced to
 *     connecting clients by NeoForge.</li>
 * </ul>
 */
public final class DarkEnchantingConfig {
    public static final ModConfigSpec CLIENT_SPEC;
    public static final ModConfigSpec SERVER_SPEC;

    private static final ModConfigSpec.BooleanValue HAS_FANCY_SHRINE_PARTICLE;
    private static final ModConfigSpec.BooleanValue SHOW_ENCHANTMENT_DESCRIPTIONS;

    private static final ModConfigSpec.IntValue BASE_EXPERIENCE_COST;
    private static final ModConfigSpec.DoubleValue COST_FACTOR;
    private static final ModConfigSpec.DoubleValue RECEIVE_FACTOR;
    private static final ModConfigSpec.BooleanValue TAKING_OFF_LEVELS_COSTS_XP;
    private static final ModConfigSpec.DoubleValue CURSE_FACTOR;
    private static final ModConfigSpec.BooleanValue CURSE_REMOVAL_COSTS_XP;
    private static final ModConfigSpec.DoubleValue TREASURE_FACTOR;
    private static final ModConfigSpec.DoubleValue WEIGHT_FACTOR;
    private static final ModConfigSpec.DoubleValue REPAIR_FACTOR;
    private static final ModConfigSpec.DoubleValue BOOKSHELVES_DISCOUNT;
    private static final ModConfigSpec.DoubleValue CONDUIT_DISCOUNT;
    private static final ModConfigSpec.BooleanValue REJECT_ABOVE_MAX_LEVEL;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> CONFIG_ENCHANTMENTS;
    private static final ModConfigSpec.EnumValue<LevelGating> APOTHEOSIS_LEVEL_GATING;
    private static final ModConfigSpec.BooleanValue APOTHEOSIS_REQUIRE_TREASURE_SHELF;
    private static final ModConfigSpec.DoubleValue APOTHEOSIS_MAX_ARCANA_DISCOUNT;
    private static final ModConfigSpec.DoubleValue APOTHEOSIS_OVER_LEVEL_COST_FACTOR;
    private static final ModConfigSpec.DoubleValue APOTHEOSIS_INFUSION_COST_FACTOR;

    /** See the {@code apotheosis.levelGating} config comment. */
    public enum LevelGating {
        BEYOND_VANILLA,
        ALL,
        NONE
    }

    private static volatile List<ConfigEnchantment> parsedEnchantments;

    static {
        ModConfigSpec.Builder client = new ModConfigSpec.Builder();
        HAS_FANCY_SHRINE_PARTICLE = client
                .comment("Performance: Decide whether Dark Conduits emit particles.", "True means they do emit particles.")
                .translation("config.dark_enchanting.has_fancy_shrine_particle")
                .define("hasFancyShrineParticle", true);
        SHOW_ENCHANTMENT_DESCRIPTIONS = client
                .comment("Show enchantment descriptions when hovering enchantment sliders in the Dark Enchanter,",
                        "using standard enchantment.<namespace>.<path>.desc / .description translation keys (e.g. from Enchantment Descriptions or modded enchantments).")
                .translation("config.dark_enchanting.show_enchantment_descriptions")
                .define("showEnchantmentDescriptions", true);
        CLIENT_SPEC = client.build();

        ModConfigSpec.Builder server = new ModConfigSpec.Builder();
        BASE_EXPERIENCE_COST = server
                .comment("Base experience cost for each enchantment.", "All enchantments will be worth at least this much.")
                .translation("config.dark_enchanting.base_experience_cost")
                .defineInRange("baseExperienceCost", 30, 0, Integer.MAX_VALUE);
        COST_FACTOR = server
                .comment("Each enchantment's cost is multiplied by this value.")
                .translation("config.dark_enchanting.cost_factor")
                .defineInRange("costFactor", 1.0D, 0.0D, Double.MAX_VALUE);
        RECEIVE_FACTOR = server
                .comment("Removing an enchantment from gear refunds (or charges, if takingOffLevelsCostsXP is enabled) XP.",
                        "The amount is multiplied by this value.")
                .translation("config.dark_enchanting.receive_factor")
                .defineInRange("receiveFactor", 0.49D, 0.0D, Double.MAX_VALUE);
        TAKING_OFF_LEVELS_COSTS_XP = server
                .comment("If true, removing ordinary enchantments costs XP instead of refunding it (default: false).")
                .translation("config.dark_enchanting.taking_off_levels_costs_xp")
                .define("takingOffLevelsCostsXP", false);
        CURSE_FACTOR = server
                .comment("Each curse enchantment's cost is multiplied by this value.", "Curse Enchantments will show up as red on the Dark Enchanter.")
                .translation("config.dark_enchanting.curse_factor")
                .defineInRange("curseFactor", 3.0D, 0.0D, Double.MAX_VALUE);
        CURSE_REMOVAL_COSTS_XP = server
                .comment("If true, removing curse enchantments costs XP (scaled by curseFactor) instead of giving XP back.")
                .translation("config.dark_enchanting.curse_removal_costs_xp")
                .define("curseRemovalCostsXP", true);
        TREASURE_FACTOR = server
                .comment("Each TREASURE enchantment's cost is multiplied by this value.", "TREASURE Enchantments will show up as blue on the Dark Enchanter.")
                .translation("config.dark_enchanting.treasure_factor")
                .defineInRange("treasureFactor", 4.0D, 0.0D, Double.MAX_VALUE);
        WEIGHT_FACTOR = server
                .comment("How much an enchantment's inverted weight should be multiplied with.",
                        "Each enchantment has a weight (1 to 10 in vanilla).",
                        "Inverted weight is calculated through (11.0 - Weight),",
                        "and we multiply the inverted weight with the cost,",
                        "so that cost is affected by the rarity of the Enchantment.",
                        "This weightFactor allows you to modify the inverted weight.")
                .translation("config.dark_enchanting.weight_factor")
                .defineInRange("weightFactor", 3.0D, 0.0D, Double.MAX_VALUE);
        REPAIR_FACTOR = server
                .comment("Repairing any item will have its cost multiplied by this value.")
                .translation("config.dark_enchanting.repair_factor")
                .defineInRange("repairFactor", 1.0D, 0.0D, Double.MAX_VALUE);
        BOOKSHELVES_DISCOUNT = server
                .comment("This number represents the discount from bookshelves.", "Default: 0.4 (40%)")
                .translation("config.dark_enchanting.bookshelves_discount")
                .defineInRange("bookshelvesDiscount", 0.4D, 0.0D, 1.0D);
        CONDUIT_DISCOUNT = server
                .comment("This number represents the discount from Dark Conduits.", "Default: 0.1 (10%)")
                .translation("config.dark_enchanting.conduit_discount")
                .defineInRange("conduitDiscount", 0.1D, 0.0D, 1.0D);
        REJECT_ABOVE_MAX_LEVEL = server
                .comment("As a security feature, the client can no longer send packets to the server requesting above",
                        "maximum enchantment levels.",
                        "However, improper implementation from other mods can result in this check leading to undesirable effects.",
                        "For example, mods that remove the limit will likely want this config option off to ensure compatibility.")
                .translation("config.dark_enchanting.reject_above_max_level")
                .define("shouldRejectEnchantmentAttemptsAboveMaxValue", true);
        CONFIG_ENCHANTMENTS = server
                .comment("This list can be used to configure specific enchantments.",
                        "Each entry has the format \"enchantmentId,activated,personalFactor,personalReceiveFactor\":",
                        "    enchantmentId: The In-Game identification of the Enchantment. No Default.",
                        "    activated: Determines whether the enchantment will be available in the Dark Enchanter. Default: true",
                        "    personalFactor: During transactions, the cost of the specific enchantment is multiplied by this value. Default: 1.0",
                        "    personalReceiveFactor: Removing enchantments allows you to receive back some XP. The amount received is multiplied by this value. Default: 1.0",
                        "The default list contains an example entry for Sharpness with its defaults,",
                        "and a Mending entry that gives back less XP when disenchanting, to avoid Mending XP farming.")
                .translation("config.dark_enchanting.config_enchantments")
                .defineListAllowEmpty("configEnchantments",
                        () -> List.of("minecraft:sharpness,true,1.0,1.0", "minecraft:mending,true,1.0,0.5"),
                        () -> "minecraft:unbreaking,true,1.0,1.0",
                        o -> o instanceof String s && ConfigEnchantment.parse(s) != null);

        server.comment("Only used when Apothic Enchanting is installed.",
                        "Apothic Enchanting's shelves around the Dark Enchanter then decide which enchantment levels can be added,",
                        "while the shrine discount works as before.")
                .push("apotheosis");
        APOTHEOSIS_LEVEL_GATING = server
                .comment("Which enchantment levels need enough Eterna (enchanting power) from Apothic Enchanting shelves:",
                        "    BEYOND_VANILLA: only the levels above an enchantment's normal max level (e.g. Sharpness VI and up).",
                        "    ALL: every level, using Apothic Enchanting's power requirement for each level.",
                        "    NONE: no requirement; every level up to Apothic Enchanting's max level is available.",
                        "Quanta adds Eterna in proportion to Rectification (100% Rectification gives the full Quanta bonus).")
                .translation("config.dark_enchanting.apotheosis.level_gating")
                .defineEnum("levelGating", LevelGating.BEYOND_VANILLA);
        APOTHEOSIS_REQUIRE_TREASURE_SHELF = server
                .comment("If true, treasure enchantments are only offered when a Treasure Shelf",
                        "is around the Dark Enchanter, like at Apothic Enchanting's enchanting table.")
                .translation("config.dark_enchanting.apotheosis.require_treasure_shelf")
                .define("requireTreasureShelf", true);
        APOTHEOSIS_MAX_ARCANA_DISCOUNT = server
                .comment("Arcana makes rarer enchantments cheaper, using Apothic Enchanting's Arcana rarity weights (it never makes",
                        "an enchantment more expensive). This is the largest share of an enchantment's cost Arcana can remove.",
                        "Removing an enchantment always refunds as if this full discount applied, so buying at a table with",
                        "high Arcana and removing at another table cannot give back more XP than was paid. 0 disables it.")
                .translation("config.dark_enchanting.apotheosis.max_arcana_discount")
                .defineInRange("maxArcanaDiscount", 0.5D, 0.0D, 0.9D);
        APOTHEOSIS_OVER_LEVEL_COST_FACTOR = server
                .comment("Levels above an enchantment's normal max level cost more: level (max + n) costs",
                        "(1 + n * overLevelCostFactor) times as much as an ordinary level.")
                .translation("config.dark_enchanting.apotheosis.over_level_cost_factor")
                .defineInRange("overLevelCostFactor", 1.0D, 0.0D, 100.0D);
        APOTHEOSIS_INFUSION_COST_FACTOR = server
                .comment("Infusing (Apothic Enchanting's enchanting recipes, e.g. Hellshelf into Infused Hellshelf) costs the XP of the",
                        "three levels below the level the recipe's Eterna stands for, like at Apothic Enchanting's table (where",
                        "Eterna 22.5 means level 45), times this value. The shrine discount applies; no lapis is needed.")
                .translation("config.dark_enchanting.apotheosis.infusion_cost_factor")
                .defineInRange("infusionCostFactor", 1.0D, 0.0D, 100.0D);
        server.pop();

        SERVER_SPEC = server.build();
    }

    private DarkEnchantingConfig() {
    }

    public static void register(ModContainer modContainer, IEventBus modBus) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, SERVER_SPEC);
        modBus.addListener(DarkEnchantingConfig::onConfigLoad);
        modBus.addListener(DarkEnchantingConfig::onConfigReload);
    }

    private static void onConfigLoad(ModConfigEvent.Loading event) {
        invalidate(event.getConfig());
    }

    private static void onConfigReload(ModConfigEvent.Reloading event) {
        invalidate(event.getConfig());
    }

    private static void invalidate(ModConfig config) {
        if (DarkEnchanting.MODID.equals(config.getModId()) && config.getSpec() == SERVER_SPEC) {
            parsedEnchantments = null;
        }
    }

    private static <T> T get(ModConfigSpec spec, ModConfigSpec.ConfigValue<T> value) {
        // Server config is only loaded while a world is open; fall back to defaults otherwise.
        return spec.isLoaded() ? value.get() : value.getDefault();
    }

    public static boolean hasFancyShrineParticle() {
        return get(CLIENT_SPEC, HAS_FANCY_SHRINE_PARTICLE);
    }

    public static boolean showEnchantmentDescriptions() {
        return get(CLIENT_SPEC, SHOW_ENCHANTMENT_DESCRIPTIONS);
    }

    public static int baseExperienceCost() {
        return get(SERVER_SPEC, BASE_EXPERIENCE_COST);
    }

    public static float costFactor() {
        return get(SERVER_SPEC, COST_FACTOR).floatValue();
    }

    public static float receiveFactor() {
        return get(SERVER_SPEC, RECEIVE_FACTOR).floatValue();
    }

    public static boolean takingOffLevelsCostsXP() {
        return get(SERVER_SPEC, TAKING_OFF_LEVELS_COSTS_XP);
    }

    public static float curseFactor() {
        return get(SERVER_SPEC, CURSE_FACTOR).floatValue();
    }

    public static boolean curseRemovalCostsXP() {
        return get(SERVER_SPEC, CURSE_REMOVAL_COSTS_XP);
    }

    public static float treasureFactor() {
        return get(SERVER_SPEC, TREASURE_FACTOR).floatValue();
    }

    public static float weightFactor() {
        return get(SERVER_SPEC, WEIGHT_FACTOR).floatValue();
    }

    public static float repairFactor() {
        return get(SERVER_SPEC, REPAIR_FACTOR).floatValue();
    }

    public static float bookshelvesDiscount() {
        return get(SERVER_SPEC, BOOKSHELVES_DISCOUNT).floatValue();
    }

    public static float conduitDiscount() {
        return get(SERVER_SPEC, CONDUIT_DISCOUNT).floatValue();
    }

    public static boolean shouldRejectEnchantmentAttemptsAboveMaxValue() {
        return get(SERVER_SPEC, REJECT_ABOVE_MAX_LEVEL);
    }

    public static LevelGating apotheosisLevelGating() {
        return get(SERVER_SPEC, APOTHEOSIS_LEVEL_GATING);
    }

    public static boolean apotheosisRequireTreasureShelf() {
        return get(SERVER_SPEC, APOTHEOSIS_REQUIRE_TREASURE_SHELF);
    }

    public static float apotheosisMaxArcanaDiscount() {
        return get(SERVER_SPEC, APOTHEOSIS_MAX_ARCANA_DISCOUNT).floatValue();
    }

    public static float apotheosisOverLevelCostFactor() {
        return get(SERVER_SPEC, APOTHEOSIS_OVER_LEVEL_COST_FACTOR).floatValue();
    }

    public static float apotheosisInfusionCostFactor() {
        return get(SERVER_SPEC, APOTHEOSIS_INFUSION_COST_FACTOR).floatValue();
    }

    public static List<ConfigEnchantment> configEnchantments() {
        List<ConfigEnchantment> cached = parsedEnchantments;
        if (cached == null) {
            List<ConfigEnchantment> list = new ArrayList<>();
            for (String entry : get(SERVER_SPEC, CONFIG_ENCHANTMENTS)) {
                ConfigEnchantment parsed = ConfigEnchantment.parse(entry);
                if (parsed != null) {
                    list.add(parsed);
                }
            }
            cached = Collections.unmodifiableList(list);
            if (SERVER_SPEC.isLoaded()) {
                parsedEnchantments = cached;
            }
        }
        return cached;
    }
}
