package io.github.frqnny.darkenchanting.compat.apotheosis;

import io.github.frqnny.darkenchanting.rules.EnchantingRules;

/**
 * Entry point of the optional Apothic Enchanting integration. Only loaded when Apothic Enchanting is installed:
 * nothing outside this package references Apothic Enchanting classes, and {@link EnchantingRules#get()} checks the
 * mod list before calling in here.
 */
public final class ApotheosisCompat {
    public static final String MODID = "apothic_enchanting";

    private ApotheosisCompat() {
    }

    public static EnchantingRules createRules() {
        return new ApotheosisRules();
    }
}
