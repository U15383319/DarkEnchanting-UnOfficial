package io.github.frqnny.darkenchanting.gametest;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;
import java.util.function.Consumer;

/**
 * Registers the mod's dev-only GameTests with Minecraft 26.1's data-driven test registry.
 */
@EventBusSubscriber(modid = DarkEnchanting.MODID)
public final class GameTestRegistrar {
    private static final Identifier EMPTY_STRUCTURE = DarkEnchanting.id("empty");
    private static final Identifier SHRINE_STRUCTURE = DarkEnchanting.id("shrine");

    private record Entry(String name, Identifier structure, Consumer<GameTestHelper> function) {
    }

    private static final List<Entry> TESTS = List.of(
            new Entry("level_above_max_is_kept_when_other_enchantments_change", EMPTY_STRUCTURE, EnchantRequestTests::levelAboveMaxIsKeptWhenOtherEnchantmentsChange),
            new Entry("requests_beyond_what_is_offered_are_rejected", EMPTY_STRUCTURE, EnchantRequestTests::requestsBeyondWhatIsOfferedAreRejected),
            new Entry("curse_removal_costs_xp_by_default", EMPTY_STRUCTURE, EnchantRequestTests::curseRemovalCostsXpByDefault),
            new Entry("repair_keeps_menu_open_and_out_of_reach_is_ignored", EMPTY_STRUCTURE, EnchantRequestTests::repairKeepsMenuOpenAndOutOfReachIsIgnored),
            new Entry("raven_dark_enchanter_works_with_or_without_apothic", EMPTY_STRUCTURE, EnchantRequestTests::ravenDarkEnchanterWorksWithOrWithoutApothic),

            new Entry("apotheosis_rules_are_active", SHRINE_STRUCTURE, ApotheosisCompatTests::apotheosisRulesAreActive),
            new Entry("eterna_unlocks_levels_beyond_vanilla", SHRINE_STRUCTURE, ApotheosisCompatTests::eternaUnlocksLevelsBeyondVanilla),
            new Entry("screen_hints_explain_limits", SHRINE_STRUCTURE, ApotheosisCompatTests::screenHintsExplainLimits),
            new Entry("infusion_turns_hellshelf_into_infused_hellshelf", SHRINE_STRUCTURE, ApotheosisCompatTests::infusionTurnsHellshelfIntoInfusedHellshelf),
            new Entry("treasure_enchantments_need_treasure_shelf", SHRINE_STRUCTURE, ApotheosisCompatTests::treasureEnchantmentsNeedTreasureShelf),
            new Entry("filtering_shelf_hides_its_enchantments", SHRINE_STRUCTURE, ApotheosisCompatTests::filteringShelfHidesItsEnchantments),
            new Entry("apotheosis_shelves_count_for_shrine_discount", SHRINE_STRUCTURE, ApotheosisCompatTests::apotheosisShelvesCountForShrineDiscount),
            new Entry("arcana_discount_cannot_be_turned_into_xp", SHRINE_STRUCTURE, ApotheosisCompatTests::arcanaDiscountCannotBeTurnedIntoXp),
            new Entry("apothic_tables_upgrade_to_matching_dark_enchanters", SHRINE_STRUCTURE, ApotheosisCompatTests::apothicTablesUpgradeToMatchingDarkEnchanters),
            new Entry("player_max_eterna_caps_table_eterna", SHRINE_STRUCTURE, ApotheosisCompatTests::playerMaxEternaCapsTableEterna),
            new Entry("raven_dark_enchanter_controls_all_apothic_stats", SHRINE_STRUCTURE, ApotheosisCompatTests::ravenDarkEnchanterControlsAllApothicStats)
    );

    private GameTestRegistrar() {
    }

    @SubscribeEvent
    public static void registerTestFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (Entry entry : TESTS) {
                helper.register(DarkEnchanting.id(entry.name()), entry.function());
            }
        });
    }

    @SubscribeEvent
    public static void registerGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(
                DarkEnchanting.id("default"),
                new TestEnvironmentDefinition.AllOf(List.of()));
        for (Entry entry : TESTS) {
            Identifier id = DarkEnchanting.id(entry.name());
            ResourceKey<Consumer<GameTestHelper>> fnKey = ResourceKey.create(Registries.TEST_FUNCTION, id);
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(env, entry.structure(), 100, 0, true);
            event.registerTest(id, new FunctionGameTestInstance(fnKey, data));
        }
    }
}
