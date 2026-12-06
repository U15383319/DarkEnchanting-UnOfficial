package io.github.frqnny.darkenchanting.rules;

import io.github.frqnny.darkenchanting.compat.apotheosis.ApotheosisCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Decides what the Dark Enchanter offers. {@link VanillaRules} is the original behaviour; when Apothic Enchanting is
 * installed, its rules take over (see {@link ApotheosisCompat}).
 */
public interface EnchantingRules {

    /**
     * @param level null (with {@code pos}) when there is no table, e.g. in tests: then no surrounding blocks count
     */
    EnchantingContext createContext(@Nullable Level level, @Nullable BlockPos pos, ItemStack stack);

    /**
     * Player-aware overload: lets integrations respect per-player limits such as Apothic Enchanting's
     * {@code apothic_enchanting:max_eterna} attribute.
     */
    default EnchantingContext createContext(@Nullable Level level, @Nullable BlockPos pos, ItemStack stack, @Nullable Player player) {
        return createContext(level, pos, stack);
    }

    /**
     * Whether a block that is not in the {@code dark_enchanting:bookshelves} tag still counts as a bookshelf for the
     * shrine discount.
     */
    boolean isExtraShrineBookshelf(BlockState state, Level level, BlockPos pos);

    /** Whether the enchanter slot should accept {@code stack} because it can be infused (at some table). */
    default boolean isInfusionInput(Level level, ItemStack stack) {
        return false;
    }

    /** Whether the active rules support customizable table stats (e.g. Apothic Enchanting with Raven Dark Enchanter). */
    default boolean supportsTableStats() {
        return false;
    }

    /** Maximum Eterna value {@code player} may configure on a Raven Dark Enchanter (respecting player attributes). */
    default int maxPlayerEterna(@Nullable Player player) {
        return 100;
    }

    static EnchantingRules get() {
        return RulesHolder.get();
    }

    final class RulesHolder {
        private static volatile EnchantingRules rules;

        private RulesHolder() {
        }

        static EnchantingRules get() {
            EnchantingRules current = rules;
            if (current == null) {
                // Resolved on first use (in game, after every mod has read its config), not while mods are loading.
                current = ModList.get().isLoaded(ApotheosisCompat.MODID) ? ApotheosisCompat.createRules() : null;
                if (current == null) {
                    current = VanillaRules.INSTANCE;
                }
                rules = current;
            }
            return current;
        }
    }
}
