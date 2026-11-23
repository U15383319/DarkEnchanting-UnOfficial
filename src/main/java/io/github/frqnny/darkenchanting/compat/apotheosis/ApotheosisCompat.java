package io.github.frqnny.darkenchanting.compat.apotheosis;

import dev.shadowsoffire.apotheosis.Apotheosis;
import io.github.frqnny.darkenchanting.rules.EnchantingRules;
import org.jetbrains.annotations.Nullable;

/**
 * Entry point of the optional Apotheosis integration. Only loaded when Apotheosis is installed: nothing outside this
 * package references Apotheosis classes, and {@link EnchantingRules#get()} checks the mod list before calling in here.
 */
public final class ApotheosisCompat {
    public static final String MODID = "apotheosis";

    private ApotheosisCompat() {
    }

    /**
     * @return the Apotheosis rules, or null when Apotheosis' enchantment module is disabled in its config (the
     * Dark Enchanter then keeps its own rules)
     */
    @Nullable
    public static EnchantingRules createRules() {
        return Apotheosis.enableEnch ? new ApotheosisRules() : null;
    }
}
