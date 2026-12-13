package io.github.frqnny.darkenchanting.screenshots;

import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.blockentity.RavenDarkEnchanterBlockEntity;
import io.github.frqnny.darkenchanting.client.gui.DarkEnchanterScreen;
import io.github.frqnny.darkenchanting.client.gui.EnchantmentSlider;
import io.github.frqnny.darkenchanting.init.ModBlocks;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

/**
 * Dev-only: takes the gallery screenshots (`./gradlew runClient -Pscreenshots` or with `-Papotheosis`).
 */
@EventBusSubscriber(modid = DarkEnchanting.MODID, value = Dist.CLIENT)
public final class ScreenshotDirector {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dark_enchanting.screenshots");
    private static final String APOTH = "apothic_enchanting";

    private enum Step { CREATE_WORLD, WAIT_FOR_WORLD, SHRINE, CLOSE_UP, OPEN_SCREEN, PREPARE_SCREEN, SCREEN, HINT_SCROLL, HINT_HOVER, HINT, INFUSE_HOVER, INFUSE, RAVEN_CLOSE_UP, RAVEN_OPEN_SCREEN, RAVEN_SCREEN, QUIT, DONE }

    private static Step step = Step.CREATE_WORLD;
    private static int waitTicks;
    private static volatile BlockPos enchanterPos;

    private ScreenshotDirector() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || step == Step.DONE) {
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
                    waitTicks = 160;
                    step = Step.SHRINE;
                }
            }
            case SHRINE -> {
                grab(mc, isApotheosis() ? "7-apothic-enchanting-shrine.png" : "1-shrine.png");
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
                    GLFW.glfwSetCursorPos(mc.getWindow().handle(), 4, 4);
                    waitTicks = 10;
                    step = isApotheosis() ? Step.HINT_SCROLL : Step.PREPARE_SCREEN;
                }
            }
            case PREPARE_SCREEN -> {
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                scrollToSlider(screen, Enchantments.SHARPNESS.identifier());
                raiseEnchantmentSlider(screen, Enchantments.SHARPNESS);
                waitTicks = 20;
                step = Step.SCREEN;
            }
            case SCREEN -> {
                grab(mc, "3-enchanting-screen.png");
                waitTicks = 20;
                step = Step.QUIT;
            }
            case HINT_SCROLL -> {
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                scrollToSlider(screen, Enchantments.SHARPNESS.identifier());
                waitTicks = 5;
                step = Step.HINT_HOVER;
            }
            case HINT_HOVER -> {
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                raiseEnchantmentSlider(screen, Enchantments.SHARPNESS);
                hoverEnchantmentSlider(mc, screen, Enchantments.SHARPNESS.identifier());
                waitTicks = 20;
                step = Step.HINT;
            }
            case HINT -> {
                grab(mc, "8-apothic-enchanting-screen.png");
                server.execute(() -> putInSlot(server, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(APOTH, "hellshelf")))));
                waitTicks = 10;
                step = Step.INFUSE_HOVER;
            }
            case INFUSE_HOVER -> {
                DarkEnchanterScreen screen = (DarkEnchanterScreen) mc.screen;
                hover(mc, intField(screen, "leftPos") + 45, intField(screen, "topPos") + 120);
                waitTicks = 20;
                step = Step.INFUSE;
            }
            case INFUSE -> {
                grab(mc, "9-apothic-enchanting-infusion.png");
                mc.setScreen(null);
                server.execute(() -> {
                    ServerLevel level = server.overworld();
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.getInventory().clearContent();
                    set(level, enchanterPos, ModBlocks.RAVEN_DARK_ENCHANTER.get());
                    if (level.getBlockEntity(enchanterPos) instanceof RavenDarkEnchanterBlockEntity raven) {
                        raven.setStats(80, 45, 75, true, true);
                    }
                    moveCamera(server, new Vec3(1.75, 2.1, 1.85), new Vec3(0.5, 1.05, 0.5));
                });
                waitTicks = 60;
                step = Step.RAVEN_CLOSE_UP;
            }
            case RAVEN_CLOSE_UP -> {
                grab(mc, "10-raven-dark-enchanter.png");
                server.execute(() -> openEnchanter(server));
                waitTicks = 20;
                step = Step.RAVEN_OPEN_SCREEN;
            }
            case RAVEN_OPEN_SCREEN -> {
                if (mc.screen instanceof DarkEnchanterScreen screen) {
                    GLFW.glfwSetCursorPos(mc.getWindow().handle(), 4, 4);
                    scrollToSlider(screen, Enchantments.FIRE_ASPECT.identifier());
                    raiseEnchantmentSlider(screen, Enchantments.FIRE_ASPECT);
                    hoverEnchantmentSlider(mc, screen, Identifier.fromNamespaceAndPath(APOTH, "knowledge_of_the_ages"));
                    waitTicks = 20;
                    step = Step.RAVEN_SCREEN;
                }
            }
            case RAVEN_SCREEN -> {
                grab(mc, "11-raven-dark-enchanter-screen.png");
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
        mc.options.hideGui = true;
        mc.options.gamma().set(1.0D);
        mc.options.renderDistance().set(8);
    }

    private static void createWorld(Minecraft mc) {
        LevelSettings settings = new LevelSettings("Dark Enchanting Umbra Showcase", GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false),
                true, WorldDataConfiguration.DEFAULT);
        WorldOptions options = new WorldOptions(20261109L, false, false);
        LOGGER.info("[screenshots] creating showcase world");
        mc.createWorldOpenFlows().createFreshLevel("showcase", settings, options,
                access -> access.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                mc.screen);
    }

    private static boolean isApotheosis() {
        return ModList.get().isLoaded(APOTH);
    }

    private static Block apothBlock(String path) {
        Block block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(APOTH, path));
        return block != Blocks.AIR ? block : Blocks.BOOKSHELF;
    }

    private static Block apotheosisInnerShelf(int x, int z) {
        if (Math.abs(x) == 2 && Math.abs(z) == 2) {
            return apothBlock("draconic_endshelf");
        }
        if (x == 0 || z == 0) {
            return apothBlock("pearl_endshelf");
        }
        if (x == 1 && z == -2) {
            return apothBlock("treasure_shelf");
        }
        return apothBlock("echoing_sculkshelf");
    }

    private static void buildScene(IntegratedServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
        level.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
        level.getGameRules().set(GameRules.ADVANCE_WEATHER, false, server);
        BlockPos spawn = level.getRespawnData().pos();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ());
        BlockPos e = new BlockPos(spawn.getX(), y, spawn.getZ());
        enchanterPos = e;

        boolean apotheosis = isApotheosis();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                boolean corner = Math.abs(x) == 4 && Math.abs(z) == 4;
                if (ring == 2 || ring == 4) {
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
                    for (int i = 0; i < 5; i++) {
                        set(level, e.offset(x, i, z), Blocks.OBSIDIAN);
                    }
                    set(level, e.offset(x, 5, z), ModBlocks.DARK_TORCH.get());
                }
            }
        }
        set(level, e, ModBlocks.DARK_ENCHANTER.get());

        level.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).get(WorldClocks.OVERWORLD)
                .ifPresent(clock -> server.clockManager().setTotalTicks(clock, 13200L));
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
        player.teleportTo(server.overworld(), eyePos.x, eyePos.y - player.getEyeHeight(), eyePos.z, Set.of(), yaw, pitch, true);
    }

    private static void openEnchanter(IntegratedServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        BlockEntity blockEntity = server.overworld().getBlockEntity(enchanterPos);
        if (!(blockEntity instanceof MenuProvider provider)) {
            LOGGER.error("[screenshots] no Dark Enchanter at {}", enchanterPos);
            return;
        }

        var enchantments = server.overworld().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 4);
        sword.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 3);

        player.openMenu(provider, enchanterPos);
        if (player.containerMenu instanceof DarkEnchanterMenu menu) {
            menu.getSlot(0).set(sword);
        }
    }

    @SuppressWarnings("unchecked")
    private static void scrollToSlider(DarkEnchanterScreen screen, Identifier targetId) {
        try {
            Field slidersField = DarkEnchanterScreen.class.getDeclaredField("enchantmentSliders");
            slidersField.setAccessible(true);
            List<EnchantmentSlider> sliders = (List<EnchantmentSlider>) slidersField.get(screen);
            for (int i = 0; i < sliders.size(); i++) {
                boolean matches = sliders.get(i).enchantment.unwrapKey().map(k -> k.identifier().equals(targetId)).orElse(false);
                if (matches) {
                    Field scrollField = DarkEnchanterScreen.class.getDeclaredField("scrollAmount");
                    scrollField.setAccessible(true);
                    scrollField.setDouble(screen, i * 20.0D);
                    var clamp = DarkEnchanterScreen.class.getDeclaredMethod("clampScroll");
                    clamp.setAccessible(true);
                    clamp.invoke(screen);
                    var layout = DarkEnchanterScreen.class.getDeclaredMethod("layoutSliders");
                    layout.setAccessible(true);
                    layout.invoke(screen);
                    return;
                }
            }
            LOGGER.warn("[screenshots] target slider {} not found for scrolling", targetId);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[screenshots] could not scroll to slider", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void raiseEnchantmentSlider(DarkEnchanterScreen screen, ResourceKey<Enchantment> target) {
        try {
            Field slidersField = DarkEnchanterScreen.class.getDeclaredField("enchantmentSliders");
            slidersField.setAccessible(true);
            List<EnchantmentSlider> sliders = (List<EnchantmentSlider>) slidersField.get(screen);
            int top = intField(screen, "topPos");
            int listTop = top + 17;
            int listBottom = listTop + 123;
            for (EnchantmentSlider slider : sliders) {
                boolean visible = slider.getY() >= listTop && slider.getY() + slider.getHeight() <= listBottom;
                if (visible && slider.enchantment.is(target)) {
                    double x = slider.getX() + slider.getWidth() - 3;
                    double y = slider.getY() + slider.getHeight() / 2.0D;
                    MouseButtonEvent click = new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0));
                    screen.mouseClicked(click, false);
                    screen.mouseReleased(click);
                    LOGGER.info("[screenshots] raised {} to {}", target.identifier(), slider.getLevel());
                    return;
                }
            }
            LOGGER.warn("[screenshots] target slider {} not visible", target.identifier());
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[screenshots] could not raise slider", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void hoverEnchantmentSlider(Minecraft mc, DarkEnchanterScreen screen, Identifier targetId) {
        try {
            Field slidersField = DarkEnchanterScreen.class.getDeclaredField("enchantmentSliders");
            slidersField.setAccessible(true);
            List<EnchantmentSlider> sliders = (List<EnchantmentSlider>) slidersField.get(screen);
            int listTop = intField(screen, "topPos") + 17;
            for (EnchantmentSlider slider : sliders) {
                boolean matches = slider.enchantment.unwrapKey().map(k -> k.identifier().equals(targetId)).orElse(false);
                if (matches && slider.getY() >= listTop) {
                    hover(mc, slider.getX() + 40, slider.getY() + slider.getHeight() / 2.0D);
                    LOGGER.info("[screenshots] hovering description slider {}", targetId);
                    return;
                }
            }
            LOGGER.warn("[screenshots] target slider {} not visible for hover", targetId);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[screenshots] could not hover slider", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void hoverHintedSlider(Minecraft mc, DarkEnchanterScreen screen) {
        try {
            Field slidersField = DarkEnchanterScreen.class.getDeclaredField("enchantmentSliders");
            slidersField.setAccessible(true);
            Field tooltipField = AbstractWidget.class.getDeclaredField("tooltip");
            tooltipField.setAccessible(true);
            List<EnchantmentSlider> sliders = (List<EnchantmentSlider>) slidersField.get(screen);
            int listTop = intField(screen, "topPos") + 17;
            for (EnchantmentSlider slider : sliders) {
                WidgetTooltipHolder holder = (WidgetTooltipHolder) tooltipField.get(slider);
                if (holder != null && holder.get() != null && slider.getY() >= listTop) {
                    hover(mc, slider.getX() + 20, slider.getY() + slider.getHeight() / 2.0D);
                    LOGGER.info("[screenshots] hovering {}", slider.enchantment.unwrapKey().map(ResourceKey::identifier).orElse(null));
                    return;
                }
            }
            LOGGER.warn("[screenshots] no visible slider with a hint");
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[screenshots] could not hover a slider", e);
        }
    }

    private static void hover(Minecraft mc, double guiX, double guiY) {
        double x = guiX * mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
        double y = guiY * mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight();
        GLFW.glfwSetCursorPos(mc.getWindow().handle(), x, y);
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
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), 1, message -> LOGGER.info("[screenshots] {}", message.getString()));
    }
}
