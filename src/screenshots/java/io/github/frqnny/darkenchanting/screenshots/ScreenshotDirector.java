package io.github.frqnny.darkenchanting.screenshots;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.client.gui.DarkEnchanterScreen;
import io.github.frqnny.darkenchanting.client.gui.EnchantmentSlider;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Dev-only: takes the gallery screenshots (`./gradlew runClient -Pscreenshots`).
 * <p>
 * Creates a superflat showcase world, builds a complete Dark Enchanter shrine, takes an overview and a close-up,
 * then opens the enchanting screen with a sword that has vanilla and Majrusz's Enchantments enchantments and raises
 * one Majrusz slider, so the list and cost panel show the compatibility. Screenshots land in
 * run-screenshots/screenshots/; the game quits afterwards.
 */
@Mod.EventBusSubscriber(modid = DarkEnchanting.MODID, value = Dist.CLIENT)
public final class ScreenshotDirector {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dark_enchanting.screenshots");
    private static final String MAJRUSZ = "majruszsenchantments";

    private static final String APOTHEOSIS = "apotheosis";

    private enum Step { CREATE_WORLD, WAIT_FOR_WORLD, SHRINE, CLOSE_UP, OPEN_SCREEN, PREPARE_SCREEN, RAISE_SLIDER, SCREEN, HINT_SCROLL, HINT_HOVER, HINT, INFUSE_HOVER, INFUSE, QUIT, DONE }

    private static Step step = Step.CREATE_WORLD;
    private static int waitTicks;
    private static volatile BlockPos enchanterPos;

    private ScreenshotDirector() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END || step == Step.DONE) {
            return;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        IntegratedServer server = mc.getSingleplayerServer();
        switch (step) {
            case CREATE_WORLD -> {
                if (mc.getOverlay() == null && mc.level == null && mc.screen != null) {
                    configureOptions(mc);
                    createWorld(mc);
                    step = Step.WAIT_FOR_WORLD;
                }
            }
            case WAIT_FOR_WORLD -> {
                if (server != null && mc.player != null && mc.level != null && mc.screen == null) {
                    server.execute(() -> buildScene(server));
                    waitTicks = 160; // chunk rendering, particles, book animation
                    step = Step.SHRINE;
                }
            }
            case SHRINE -> {
                grab(mc, isApotheosis() ? "4-apotheosis-shrine.png" : "1-shrine.png");
                server.execute(() -> moveCamera(server, new Vec3(1.75, 2.1, 1.85), new Vec3(0.5, 1.05, 0.5)));
                waitTicks = isApotheosis() ? 40 : 80;
                step = Step.CLOSE_UP;
            }
            case CLOSE_UP -> {
                if (!isApotheosis()) {
                    grab(mc, "2-dark-enchanter.png");
                }
                server.execute(() -> openEnchanter(server));
                waitTicks = 20;
                step = Step.OPEN_SCREEN;
            }
            case OPEN_SCREEN -> {
                if (mc.screen instanceof DarkEnchanterScreen) {
                    // keep the cursor away from the widgets so nothing is shown as hovered
                    GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 4, 4);
                    waitTicks = 10;
                    step = isApotheosis() ? Step.HINT_SCROLL : Step.PREPARE_SCREEN;
                }
            }
            case PREPARE_SCREEN -> {
                // scroll the enchantment list to the end, where the Majrusz's Enchantments entries are
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                int left = intField(screen, "leftPos");
                int top = intField(screen, "topPos");
                screen.mouseScrolled(left + 130, top + 70, -100);
                waitTicks = 5;
                step = Step.RAISE_SLIDER;
            }
            case RAISE_SLIDER -> {
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                raiseMajruszSlider(screen);
                // scroll back up two rows so vanilla entries (Unbreaking III, Mending) show next to the Majrusz ones
                int left = intField(screen, "leftPos");
                int top = intField(screen, "topPos");
                screen.mouseScrolled(left + 130, top + 70, 2);
                waitTicks = 20;
                step = Step.SCREEN;
            }
            case SCREEN -> {
                grab(mc, "3-enchanting-screen.png");
                waitTicks = 20;
                step = Step.QUIT;
            }
            case HINT_SCROLL -> {
                // With Apotheosis (`-Papotheosis`): raise Sharpness above V and hover a slider that shows a level hint.
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                screen.mouseScrolled(intField(screen, "leftPos") + 130, intField(screen, "topPos") + 70, 100);
                waitTicks = 5;
                step = Step.HINT_HOVER;
            }
            case HINT_HOVER -> {
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                raiseEnchantmentSlider(screen, Enchantments.SHARPNESS);
                hoverHintedSlider(mc, screen);
                waitTicks = 20;
                step = Step.HINT;
            }
            case HINT -> {
                grab(mc, "5-apotheosis-enchanting.png");
                server.execute(() -> putInSlot(server, new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(APOTHEOSIS, "hellshelf")))));
                waitTicks = 10;
                step = Step.INFUSE_HOVER;
            }
            case INFUSE_HOVER -> {
                // the Infuse button appears for the Hellshelf; hover it to show the recipe's requirements and cost
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                hover(mc, intField(screen, "leftPos") + 45, intField(screen, "topPos") + 120);
                waitTicks = 20;
                step = Step.INFUSE;
            }
            case INFUSE -> {
                grab(mc, "6-apotheosis-infusion.png");
                waitTicks = 20;
                step = Step.QUIT;
            }
            case QUIT -> {
                LOGGER.info("[screenshots] done, quitting");
                step = Step.DONE;
                mc.stop();
            }
            default -> {
            }
        }
    }

    private static void configureOptions(Minecraft mc) {
        mc.options.hideGui = true;          // no hotbar or hand in the scene shots
        mc.options.gamma().set(1.0D);       // "Bright"
        mc.options.renderDistance().set(8);
    }

    private static void createWorld(Minecraft mc) {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        LevelSettings settings = new LevelSettings("Dark Enchanting Umbra Showcase", GameType.CREATIVE, false,
                Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        WorldOptions options = new WorldOptions(20261109L, false, false);
        LOGGER.info("[screenshots] creating showcase world");
        mc.createWorldOpenFlows().createFreshLevel("showcase", settings, options,
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    private static boolean isApotheosis() {
        return ModList.get().isLoaded(APOTHEOSIS);
    }

    private static Block apotheosisBlock(String path) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(APOTHEOSIS, path));
        return block != null && block != Blocks.AIR ? block : Blocks.BOOKSHELF;
    }

    /**
     * Inner-ring shelf layout for the Apotheosis showcase: 15 Eterna-giving shelves (for the full 50% shrine discount,
     * 50/50 Eterna, 70% Quanta and 100% Arcana) plus one Treasure Shelf so Mending is offered.
     */
    private static Block apotheosisInnerShelf(int x, int z) {
        if (Math.abs(x) == 2 && Math.abs(z) == 2) {
            return apotheosisBlock("draconic_endshelf");
        }
        if (x == 0 || z == 0) {
            return apotheosisBlock("pearl_endshelf");
        }
        if (x == 1 && z == -2) {
            return apotheosisBlock("treasure_shelf");
        }
        return apotheosisBlock("echoing_sculkshelf");
    }

    /** Server thread: build a complete shrine around spawn and place the camera for the overview. */
    private static void buildScene(IntegratedServer server) {
        ServerLevel level = server.overworld();
        BlockPos spawn = level.getSharedSpawnPos();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ());
        BlockPos e = new BlockPos(spawn.getX(), y, spawn.getZ());
        enchanterPos = e;

        boolean apotheosis = isApotheosis();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                boolean corner = Math.abs(x) == 4 && Math.abs(z) == 4;
                if (ring == 2 || ring == 4) {
                    // crying obsidian under both rings; bookshelves on top: one high on the inner ring (16 >= 15
                    // needed) so the table stays visible, two high on the outer ring (48 >= 29 needed)
                    set(level, e.offset(x, -1, z), Blocks.CRYING_OBSIDIAN);
                    if (!corner) {
                        Block shelf = (apotheosis && ring == 2) ? apotheosisInnerShelf(x, z) : Blocks.BOOKSHELF;
                        set(level, e.offset(x, 0, z), shelf);
                        if (ring == 4) {
                            set(level, e.offset(x, 1, z), Blocks.BOOKSHELF);
                        }
                    }
                }
                if (corner) {
                    // obsidian pillars with a Dark Conduit on top
                    for (int i = 0; i < 5; i++) {
                        set(level, e.offset(x, i, z), Blocks.OBSIDIAN);
                    }
                    set(level, e.offset(x, 5, z), ModBlocks.DARK_TORCH.get());
                }
            }
        }
        set(level, e, ModBlocks.DARK_ENCHANTER.get());

        level.setDayTime(13200); // dusk: the sky still has colour, the conduits already glow
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        player.setExperienceLevels(apotheosis ? 100 : 50);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        moveCamera(server, new Vec3(2.5, 8.0, 10.5), new Vec3(0.5, 0.5, 0.5));
        LOGGER.info("[screenshots] shrine built at {}", e);
    }

    private static void set(ServerLevel level, BlockPos pos, Block block) {
        level.setBlockAndUpdate(pos, block.defaultBlockState());
    }

    /** Server thread: put the player's eyes at {@code eye} (relative to the enchanter) looking at {@code target}. */
    private static void moveCamera(IntegratedServer server, Vec3 eye, Vec3 target) {
        BlockPos e = enchanterPos;
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        Vec3 eyePos = Vec3.atLowerCornerOf(e).add(eye);
        Vec3 targetPos = Vec3.atLowerCornerOf(e).add(target);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0D / Math.PI)));
        player.teleportTo(server.overworld(), eyePos.x, eyePos.y - player.getEyeHeight(), eyePos.z, yaw, pitch);
    }

    /** Server thread: open the Dark Enchanter with a sword that has vanilla and Majrusz enchantments. */
    private static void openEnchanter(IntegratedServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        BlockEntity blockEntity = server.overworld().getBlockEntity(enchanterPos);
        if (!(blockEntity instanceof MenuProvider provider)) {
            LOGGER.error("[screenshots] no Dark Enchanter at {}", enchanterPos);
            return;
        }

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(Enchantments.SHARPNESS, 4);
        sword.enchant(Enchantments.UNBREAKING, 3);
        Enchantment leech = ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation(MAJRUSZ, "leech"));
        if (leech != null) {
            sword.enchant(leech, 1);
        }

        NetworkHooks.openScreen(player, provider, enchanterPos);
        if (player.containerMenu instanceof DarkEnchanterMenu menu) {
            menu.getSlot(0).set(sword);
        }
    }

    /** Client: raise the first visible Majrusz (non-curse) slider at level 0 to its maximum, like a player would. */
    @SuppressWarnings("unchecked")
    private static void raiseMajruszSlider(DarkEnchanterScreen screen) {
        try {
            Field slidersField = DarkEnchanterScreen.class.getDeclaredField("enchantmentSliders");
            slidersField.setAccessible(true);
            List<EnchantmentSlider> sliders = (List<EnchantmentSlider>) slidersField.get(screen);
            int top = intField(screen, "topPos");
            int listTop = top + 17;
            int listBottom = listTop + 123;
            for (EnchantmentSlider slider : sliders) {
                ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey(slider.enchantment);
                boolean visible = slider.getY() >= listTop && slider.getY() + slider.getHeight() <= listBottom;
                if (visible && id != null && MAJRUSZ.equals(id.getNamespace()) && !slider.enchantment.isCurse() && slider.getLevel() == 0) {
                    double x = slider.getX() + slider.getWidth() - 3;
                    double y = slider.getY() + slider.getHeight() / 2.0D;
                    screen.mouseClicked(x, y, 0);
                    screen.mouseReleased(x, y, 0);
                    LOGGER.info("[screenshots] raised {} to {}", id, slider.getLevel());
                    return;
                }
            }
            LOGGER.warn("[screenshots] no visible Majrusz slider to raise");
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[screenshots] could not raise a slider", e);
        }
    }

    /** Client: raise a specific visible enchantment slider to its maximum selectable level. */
    @SuppressWarnings("unchecked")
    private static void raiseEnchantmentSlider(DarkEnchanterScreen screen, Enchantment target) {
        try {
            Field slidersField = DarkEnchanterScreen.class.getDeclaredField("enchantmentSliders");
            slidersField.setAccessible(true);
            List<EnchantmentSlider> sliders = (List<EnchantmentSlider>) slidersField.get(screen);
            int top = intField(screen, "topPos");
            int listTop = top + 17;
            int listBottom = listTop + 123;
            for (EnchantmentSlider slider : sliders) {
                boolean visible = slider.getY() >= listTop && slider.getY() + slider.getHeight() <= listBottom;
                if (visible && slider.enchantment == target) {
                    double x = slider.getX() + slider.getWidth() - 3;
                    double y = slider.getY() + slider.getHeight() / 2.0D;
                    screen.mouseClicked(x, y, 0);
                    screen.mouseReleased(x, y, 0);
                    LOGGER.info("[screenshots] raised {} to {}", ForgeRegistries.ENCHANTMENTS.getKey(target), slider.getLevel());
                    return;
                }
            }
            LOGGER.warn("[screenshots] target slider {} not visible", ForgeRegistries.ENCHANTMENTS.getKey(target));
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[screenshots] could not raise slider", e);
        }
    }

    /** Client: put the cursor on the first visible slider that has a hint tooltip (e.g. Sharpness capped at V). */
    @SuppressWarnings("unchecked")
    private static void hoverHintedSlider(Minecraft mc, DarkEnchanterScreen screen) {
        try {
            Field slidersField = DarkEnchanterScreen.class.getDeclaredField("enchantmentSliders");
            slidersField.setAccessible(true);
            List<EnchantmentSlider> sliders = (List<EnchantmentSlider>) slidersField.get(screen);
            int listTop = intField(screen, "topPos") + 17;
            for (EnchantmentSlider slider : sliders) {
                if (slider.getTooltip() != null && slider.getY() >= listTop) {
                    hover(mc, slider.getX() + 20, slider.getY() + slider.getHeight() / 2.0D);
                    LOGGER.info("[screenshots] hovering {}", ForgeRegistries.ENCHANTMENTS.getKey(slider.enchantment));
                    return;
                }
            }
            LOGGER.warn("[screenshots] no visible slider with a hint");
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[screenshots] could not hover a slider", e);
        }
    }

    /**
     * Client: put the mouse at GUI coordinates. Sets the game's own cursor position (in window coordinates, which can
     * differ from framebuffer pixels with display scaling) as well as the OS cursor.
     */
    private static void hover(Minecraft mc, double guiX, double guiY) {
        double x = guiX * mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
        double y = guiY * mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight();
        GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), x, y);
        try {
            Field xpos = MouseHandler.class.getDeclaredField("xpos");
            Field ypos = MouseHandler.class.getDeclaredField("ypos");
            xpos.setAccessible(true);
            ypos.setAccessible(true);
            xpos.setDouble(mc.mouseHandler, x);
            ypos.setDouble(mc.mouseHandler, y);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[screenshots] could not move the mouse", e);
        }
    }

    /** Server thread: replace the item in the open Dark Enchanter. */
    private static void putInSlot(IntegratedServer server, ItemStack stack) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        if (player.containerMenu instanceof DarkEnchanterMenu menu) {
            menu.setEnchantStack(stack);
        }
    }

    private static int intField(Object screen, String name) {
        try {
            Field field = AbstractContainerScreen.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.getInt(screen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), message -> LOGGER.info("[screenshots] {}", message.getString()));
    }
}
