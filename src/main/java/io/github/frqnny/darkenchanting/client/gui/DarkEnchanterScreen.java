package io.github.frqnny.darkenchanting.client.gui;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.config.DarkEnchantingConfig;
import io.github.frqnny.darkenchanting.menu.DarkEnchanterMenu;
import io.github.frqnny.darkenchanting.network.ApplyEnchantmentsPacket;
import io.github.frqnny.darkenchanting.network.ApplyRepairPacket;
import io.github.frqnny.darkenchanting.network.ModPackets;
import io.github.frqnny.darkenchanting.util.BookcaseUtils;
import io.github.frqnny.darkenchanting.util.CostUtils;
import io.github.frqnny.darkenchanting.util.EnchantingUtils;
import io.github.frqnny.darkenchanting.util.PlayerUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.client.MainWindow;
import net.minecraft.client.MouseHelper;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client UI of the Dark Enchanter. Ports the LibGui DarkEnchanterGUI to vanilla widgets:
 * an item slot, a scrollable list of enchantment sliders, Enchant (E) / Repair (R) buttons and a cost summary
 * drawn as a tooltip to the left of the window.
 */
public class DarkEnchanterScreen extends ContainerScreen<DarkEnchanterMenu> {
    private static final ResourceLocation TABLE_BACKGROUND = DarkEnchanting.id("textures/gui/background_table.png");
    private static final int TABLE_BG_WIDTH = 143;
    private static final int TABLE_BG_HEIGHT = 138;
    private static final int TABLE_BG_TOP_ROWS = 114;
    private static final int TABLE_BG_SKIPPED_ROWS = 12;

    // The cost summary is drawn as a tooltip panel left of the window, with this gap to the window edge.
    private static final int COST_PANEL_GAP = 4;
    private static final int COST_PANEL_Y = 43;
    // Tooltips are drawn 12 px right of the given x and get a 3 px frame on each side.
    private static final int TOOLTIP_OFFSET = 12;
    private static final int TOOLTIP_FRAME = 3;
    // Room reserved for growing numbers (XP amounts) in the summary.
    private static final int COST_PANEL_SLACK = 24;

    // ModernUI 2.x adds the fractional mouse cursor offset to every RenderTooltipEvent tooltip,
    // even fixed-position panels. Cache its toggle reflectively so we can counter-translate PoseStack.
    private static final Field MODERN_UI_TOOLTIP_ENABLED;

    static {
        Field tooltipField = null;
        try {
            Class<?> renderer = Class.forName("icyllis.modernui.forge.TooltipRenderer");
            tooltipField = renderer.getDeclaredField("sTooltip");
            tooltipField.setAccessible(true);
        } catch (Throwable ignored) {
            tooltipField = null;
        }
        MODERN_UI_TOOLTIP_ENABLED = tooltipField;
    }

    // Layout (relative to leftPos/topPos), taken from the LibGui version
    private static final int LIST_X = 65;
    private static final int LIST_Y = 17;
    private static final int LIST_WIDTH = 142;
    private static final int LIST_HEIGHT = 123;
    private static final int SCROLLBAR_X = LIST_X + LIST_WIDTH;
    private static final int SCROLLBAR_WIDTH = 8;
    private static final int SLIDER_X = LIST_X + 1;
    private static final int SLIDER_WIDTH = 140;
    private static final int SLIDER_HEIGHT = 18;
    private static final int SLIDER_SPACING = 2;
    private static final int ROW_HEIGHT = SLIDER_HEIGHT + SLIDER_SPACING;

    private final PlayerEntity player;
    private final Object2IntMap<Enchantment> enchantmentsToApply = new Object2IntOpenHashMap<>(15);
    private final Object2IntMap<Enchantment> enchantmentsOnStack = new Object2IntOpenHashMap<>(15);
    private final Map<Enchantment, EnchantmentSlider> sliderCache = new HashMap<>();
    private final List<EnchantmentSlider> enchantmentSliders = new ArrayList<>();

    private Button enchantButton;
    private Button repairButton;
    private boolean enchantEnabled;
    private boolean repairEnabled;

    private ItemStack lastStack = ItemStack.EMPTY;
    private int enchantCost = 0;
    private int repairCost = 0;
    private int bookshelfDiscount = 0;
    private String bookcaseStats1 = "";
    private String bookcaseStats2 = "";
    private String bookcaseStats3 = "";

    private double scrollAmount;
    private EnchantmentSlider draggingSlider;
    private boolean draggingScrollbar;

    public DarkEnchanterScreen(DarkEnchanterMenu menu, PlayerInventory playerInventory, ITextComponent title) {
        super(menu, playerInventory, title);
        this.player = playerInventory.player;
        this.imageWidth = DarkEnchanterMenu.WIDTH;
        this.imageHeight = DarkEnchanterMenu.HEIGHT;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = DarkEnchanterMenu.INVENTORY_X - 1;
        this.inventoryLabelY = DarkEnchanterMenu.INVENTORY_LABEL_Y;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = this.computeLeftPos();

        this.enchantButton = this.addButton(new Button(this.leftPos + 35, this.topPos + 60, 20, 20,
                new StringTextComponent("E"), b -> this.enchant(), this.tooltip(new TranslationTextComponent("gui.dark_enchanting.enchant"))));
        this.repairButton = this.addButton(new Button(this.leftPos + 35, this.topPos + 85, 20, 20,
                new StringTextComponent("R"), b -> this.repair(), this.tooltip(new TranslationTextComponent("gui.dark_enchanting.repair"))));
        this.enchantButton.active = this.enchantEnabled;
        this.repairButton.active = this.repairEnabled;

        for (EnchantmentSlider slider : this.sliderCache.values()) {
            slider.x = this.leftPos + SLIDER_X;
        }

        ItemStack current = this.menu.getEnchantStack();
        if (!ItemStack.matches(this.lastStack, current) || this.lastStack.isEmpty()) {
            this.onStackUpdate(current);
        }
    }

    private Button.ITooltip tooltip(ITextComponent text) {
        return (button, poseStack, mouseX, mouseY) -> this.renderTooltip(poseStack, text, mouseX, mouseY);
    }

    @Override
    public void tick() {
        super.tick();
        ItemStack current = this.menu.getEnchantStack();
        if (!ItemStack.matches(this.lastStack, current)) {
            this.onStackUpdate(current);
        }
    }

    // ---------------------------------------------------------------- logic (ported from DarkEnchanterGUI)

    private void onStackUpdate(ItemStack stack) {
        this.lastStack = stack.copy();
        this.enchantmentsOnStack.clear();
        this.enchantmentsToApply.clear();
        this.sliderCache.clear();
        this.draggingSlider = null;
        this.scrollAmount = 0;

        for (Map.Entry<Enchantment, Integer> entry : EnchantmentHelper.getEnchantments(stack).entrySet()) {
            this.enchantmentsToApply.putIfAbsent(entry.getKey(), entry.getValue().intValue());
            this.enchantmentsOnStack.put(entry.getKey(), entry.getValue().intValue());
        }

        this.fillBox();
        this.recalculateEnchantmentCost();
        this.recalculateRepairCost();
    }

    private void fillBox() {
        this.populateList();
        this.clampScroll();
    }

    private void populateList() {
        this.enchantmentSliders.clear();
        ItemStack stack = this.menu.getEnchantStack();
        for (Enchantment enchantment : EnchantingUtils.getAvailableEnchantments(stack, this.enchantmentsToApply, this.enchantmentsOnStack)) {
            this.enchantmentSliders.add(this.sliderCache.computeIfAbsent(enchantment, this::createSlider));
        }
    }

    private EnchantmentSlider createSlider(Enchantment enchantment) {
        int value = this.enchantmentsToApply.containsKey(enchantment) ? this.enchantmentsToApply.getInt(enchantment) : 0;
        int maxLevel = EnchantingUtils.getSelectableMaxLevel(enchantment, this.enchantmentsOnStack);
        return new EnchantmentSlider(this.leftPos + SLIDER_X, 0, SLIDER_WIDTH, SLIDER_HEIGHT, enchantment, Math.max(0, value),
                maxLevel, level -> this.onSliderValueChange(enchantment, level));
    }

    private void onSliderValueChange(Enchantment enchantment, int level) {
        this.enchantmentsToApply.put(enchantment, level);
        this.fillBox();
        this.recalculateEnchantmentCost();
    }

    private void recalculateEnchantmentCost() {
        this.menu.access.execute((level, pos) -> {
            int totalExperience = PlayerUtils.syncAndGetTotalExperience(this.player);
            this.enchantCost = BookcaseUtils.applyDiscount(CostUtils.getExperienceCost(this.enchantmentsToApply, this.enchantmentsOnStack), level, pos);

            this.bookcaseStats1 = BookcaseUtils.getObsidianCount(level, pos) ? "☆" : "";
            this.bookcaseStats2 = BookcaseUtils.getObsidianCount2(level, pos) ? "☆" : "";
            this.bookcaseStats3 = BookcaseUtils.getConduits(level, pos) ? "☆" : "";
            this.bookshelfDiscount = (int) (BookcaseUtils.getDiscount(level, pos) * 100);

            boolean enchantmentsUnchanged = true;
            for (var entry : this.enchantmentsToApply.object2IntEntrySet()) {
                Enchantment enchantment = entry.getKey();
                if (!this.enchantmentsOnStack.containsKey(enchantment) || this.enchantmentsOnStack.getInt(enchantment) != entry.getIntValue()) {
                    enchantmentsUnchanged = false;
                }
            }

            if (enchantmentsUnchanged) {
                for (var entry : this.enchantmentsOnStack.object2IntEntrySet()) {
                    Enchantment enchantment = entry.getKey();
                    if (!this.enchantmentsToApply.containsKey(enchantment) || this.enchantmentsToApply.getInt(enchantment) != entry.getIntValue()) {
                        enchantmentsUnchanged = false;
                    }
                }
            }

            boolean hasItem = !this.menu.getEnchantStack().isEmpty();
            this.enchantEnabled = hasItem && ((totalExperience >= this.enchantCost && !enchantmentsUnchanged) || this.player.isCreative());
        });
        if (this.enchantButton != null) {
            this.enchantButton.active = this.enchantEnabled;
        }
    }

    private void recalculateRepairCost() {
        ItemStack stack = this.menu.getEnchantStack();
        this.menu.access.execute((level, pos) -> this.repairCost = BookcaseUtils.applyDiscount(CostUtils.getRepairCost(stack), level, pos));
        this.repairEnabled = stack.isDamaged() || (!stack.isEmpty() && this.player.isCreative());
        if (this.repairButton != null) {
            this.repairButton.active = this.repairEnabled;
        }
    }

    private void enchant() {
        ModPackets.CHANNEL.sendToServer(new ApplyEnchantmentsPacket(new Object2IntOpenHashMap<>(this.enchantmentsToApply)));
    }

    private void repair() {
        ModPackets.CHANNEL.sendToServer(new ApplyRepairPacket());
    }

    private List<ITextComponent> getCostSummary() {
        ITextComponent enchantLine = this.enchantCost > 0
                ? new TranslationTextComponent("gui.dark_enchanting.pay", this.enchantCost)
                : new TranslationTextComponent("gui.dark_enchanting.receive", -this.enchantCost);

        return List.of(
                new TranslationTextComponent("gui.dark_enchanting.enchant_cost").withStyle(TextFormatting.DARK_GREEN),
                enchantLine,
                StringTextComponent.EMPTY,
                StringTextComponent.EMPTY,
                new TranslationTextComponent("gui.dark_enchanting.repair_cost").withStyle(TextFormatting.BLUE),
                new TranslationTextComponent("gui.dark_enchanting.pay", this.repairCost),
                StringTextComponent.EMPTY,
                StringTextComponent.EMPTY,
                new TranslationTextComponent("gui.dark_enchanting.shrine_discount").withStyle(TextFormatting.DARK_PURPLE),
                new StringTextComponent(this.bookcaseStats1 + this.bookcaseStats2 + this.bookcaseStats3 + " " + this.bookshelfDiscount + " %"),
                StringTextComponent.EMPTY,
                StringTextComponent.EMPTY,
                new TranslationTextComponent("gui.dark_enchanting.you_have", PlayerUtils.getTotalExperience(this.player)).withStyle(TextFormatting.GOLD),
                StringTextComponent.EMPTY,
                StringTextComponent.EMPTY);
    }

    private int costPanelTextWidth(List<ITextComponent> summary) {
        int width = 0;
        for (ITextComponent line : summary) {
            width = Math.max(width, this.font.width(line));
        }
        return width;
    }

    /**
     * The window is centred as usual when the cost panel fits to its left. On small screens (e.g. "Auto" GUI scale
     * at 426x240 or 384x240) the window is shifted right just enough for the panel, so neither gets cut off.
     */
    private int computeLeftPos() {
        int panelSpace = this.costPanelTextWidth(this.getCostSummary()) + COST_PANEL_SLACK + 2 * TOOLTIP_FRAME + COST_PANEL_GAP + 2;
        int centered = (this.width - this.imageWidth) / 2;
        int maxLeft = Math.max(0, this.width - this.imageWidth);
        return Math.max(centered, Math.min(panelSpace, maxLeft));
    }

    private void renderCostPanel(MatrixStack poseStack) {
        List<ITextComponent> summary = this.getCostSummary();
        int textWidth = this.costPanelTextWidth(summary);
        // Right-align the panel to the window so longer translations grow to the left instead of covering the slot.
        int x = this.leftPos - COST_PANEL_GAP - TOOLTIP_FRAME - textWidth - TOOLTIP_OFFSET;
        x = Math.max(x, TOOLTIP_FRAME + 1 - TOOLTIP_OFFSET);
        int y = this.topPos + COST_PANEL_Y;

        if (hasModernUiTooltip() && this.minecraft != null) {
            MainWindow window = this.minecraft.getWindow();
            MouseHelper mouse = this.minecraft.mouseHandler;
            float mx = (float) (mouse.xpos() * (double) window.getGuiScaledWidth() / (double) window.getScreenWidth());
            float my = (float) (mouse.ypos() * (double) window.getGuiScaledHeight() / (double) window.getScreenHeight());
            float partialX = mx - (int) mx;
            float partialY = my - (int) my;
            int panelHeight = 8 + (summary.size() > 1 ? (summary.size() - 1) * 10 + 2 : 0);
            float maxTy = this.height - panelHeight - 5.0F;
            float baseTy = MathHelper.clamp(y - 12.0F, 5.0F, maxTy);
            float actualTy = MathHelper.clamp(y - 12.0F + partialY, 5.0F, maxTy);
            float offsetY = actualTy - baseTy;

            poseStack.pushPose();
            poseStack.translate(-partialX, -offsetY, 0.0D);
            this.renderComponentTooltip(poseStack, summary, x, y);
            poseStack.popPose();
        } else {
            this.renderComponentTooltip(poseStack, summary, x, y);
        }
    }

    private static boolean hasModernUiTooltip() {
        if (MODERN_UI_TOOLTIP_ENABLED == null) {
            return false;
        }
        try {
            return MODERN_UI_TOOLTIP_ENABLED.getBoolean(null);
        } catch (Throwable ignored) {
            return false;
        }
    }

    // ---------------------------------------------------------------- scrolling list

    private int contentHeight() {
        return this.enchantmentSliders.isEmpty() ? 0 : this.enchantmentSliders.size() * ROW_HEIGHT - SLIDER_SPACING + 2;
    }

    private int maxScroll() {
        return Math.max(0, this.contentHeight() - LIST_HEIGHT);
    }

    private void clampScroll() {
        this.scrollAmount = MathHelper.clamp(this.scrollAmount, 0, this.maxScroll());
    }

    private void layoutSliders() {
        int y = this.topPos + LIST_Y + 1 - (int) this.scrollAmount;
        for (EnchantmentSlider slider : this.enchantmentSliders) {
            slider.x = this.leftPos + SLIDER_X;
            slider.y = y;
            y += ROW_HEIGHT;
        }
    }

    private boolean isInList(double mouseX, double mouseY) {
        int x = this.leftPos + LIST_X;
        int y = this.topPos + LIST_Y;
        return mouseX >= x && mouseX < x + LIST_WIDTH && mouseY >= y && mouseY < y + LIST_HEIGHT;
    }

    private boolean isOnScrollbar(double mouseX, double mouseY) {
        int x = this.leftPos + SCROLLBAR_X;
        int y = this.topPos + LIST_Y;
        return this.maxScroll() > 0 && mouseX >= x && mouseX < x + SCROLLBAR_WIDTH && mouseY >= y && mouseY < y + LIST_HEIGHT;
    }

    private int scrollbarThumbHeight() {
        int content = Math.max(1, this.contentHeight());
        return MathHelper.clamp(LIST_HEIGHT * LIST_HEIGHT / content, 16, LIST_HEIGHT);
    }

    private void scrollToMouse(double mouseY) {
        int thumb = this.scrollbarThumbHeight();
        double track = LIST_HEIGHT - thumb;
        double relative = mouseY - (this.topPos + LIST_Y) - thumb / 2.0D;
        this.scrollAmount = track <= 0 ? 0 : relative / track * this.maxScroll();
        this.clampScroll();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.isOnScrollbar(mouseX, mouseY)) {
            this.draggingScrollbar = true;
            this.scrollToMouse(mouseY);
            return true;
        }

        if (this.isInList(mouseX, mouseY)) {
            this.layoutSliders();
            for (EnchantmentSlider slider : this.enchantmentSliders) {
                if (slider.mouseClicked(mouseX, mouseY, button)) {
                    this.draggingSlider = slider;
                    return true;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingScrollbar) {
            this.scrollToMouse(mouseY);
            return true;
        }

        if (this.draggingSlider != null) {
            this.draggingSlider.mouseDragged(mouseX, mouseY, button, dragX, dragY);
            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.draggingScrollbar) {
            this.draggingScrollbar = false;
            return true;
        }

        if (this.draggingSlider != null) {
            EnchantmentSlider slider = this.draggingSlider;
            this.draggingSlider = null;
            slider.mouseReleased(mouseX, mouseY, button);
            return true;
        }

        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.isInList(mouseX, mouseY) || this.isOnScrollbar(mouseX, mouseY)) {
            this.scrollAmount -= delta * ROW_HEIGHT;
            this.clampScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    // ---------------------------------------------------------------- rendering

    @Override
    public void render(MatrixStack poseStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(poseStack);
        super.render(poseStack, mouseX, mouseY, partialTick);
        this.renderSliders(poseStack, mouseX, mouseY, partialTick);
        this.renderCostPanel(poseStack);
        this.renderTooltip(poseStack, mouseX, mouseY);
        this.renderSliderTooltip(poseStack, mouseX, mouseY);
    }

    private void renderSliderTooltip(MatrixStack poseStack, int mouseX, int mouseY) {
        if (this.draggingSlider != null || !this.player.inventory.getCarried().isEmpty()
                || !this.isInList(mouseX, mouseY) || !DarkEnchantingConfig.showEnchantmentDescriptions()) {
            return;
        }
        int listY = this.topPos + LIST_Y;
        for (EnchantmentSlider slider : this.enchantmentSliders) {
            if (slider.y + SLIDER_HEIGHT >= listY && slider.y <= listY + LIST_HEIGHT && slider.isMouseOver(mouseX, mouseY)) {
                ITextComponent description = EnchantmentSlider.getDescription(slider.enchantment);
                if (description != null) {
                    this.renderTooltip(poseStack, this.font.split(description, 170), mouseX, mouseY);
                }
                return;
            }
        }
    }

    private void renderSliders(MatrixStack poseStack, int mouseX, int mouseY, float partialTick) {
        this.clampScroll();
        this.layoutSliders();

        int x = this.leftPos + LIST_X;
        int y = this.topPos + LIST_Y;
        boolean mouseInList = this.isInList(mouseX, mouseY) || this.draggingSlider != null;
        int sliderMouseX = mouseInList ? mouseX : -1000;
        int sliderMouseY = mouseInList ? mouseY : -1000;

        this.enableScissor(x, y, x + LIST_WIDTH, y + LIST_HEIGHT);
        for (EnchantmentSlider slider : this.enchantmentSliders) {
            if (slider.y + SLIDER_HEIGHT >= y && slider.y <= y + LIST_HEIGHT) {
                slider.render(poseStack, sliderMouseX, sliderMouseY, partialTick);
            }
        }
        RenderSystem.disableScissor();

        int maxScroll = this.maxScroll();
        if (maxScroll > 0) {
            int barX = this.leftPos + SCROLLBAR_X;
            fill(poseStack, barX, y, barX + SCROLLBAR_WIDTH, y + LIST_HEIGHT, 0xFF000000);
            int thumb = this.scrollbarThumbHeight();
            int thumbY = y + (int) (this.scrollAmount * (LIST_HEIGHT - thumb) / maxScroll);
            fill(poseStack, barX, thumbY, barX + SCROLLBAR_WIDTH, thumbY + thumb, 0xFF808080);
            fill(poseStack, barX, thumbY, barX + SCROLLBAR_WIDTH - 1, thumbY + thumb - 1, 0xFFC0C0C0);
        }
    }

    /**
     * Clip rendering to a GUI-space rectangle. 1.16.5 has no GUI-space scissor helper, and RenderSystem's scissor
     * takes window pixels with the origin at the bottom-left.
     */
    private void enableScissor(int minX, int minY, int maxX, int maxY) {
        MainWindow window = this.minecraft.getWindow();
        double scale = window.getGuiScale();
        int x = (int) (minX * scale);
        int y = (int) (window.getHeight() - maxY * scale);
        int width = Math.max(0, (int) ((maxX - minX) * scale));
        int height = Math.max(0, (int) ((maxY - minY) * scale));
        RenderSystem.enableScissor(x, y, width, height);
    }

    @Override
    protected void renderBg(MatrixStack poseStack, float partialTick, int mouseX, int mouseY) {
        drawPanel(poseStack, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        for (Slot slot : this.menu.slots) {
            drawSlot(poseStack, this.leftPos + slot.x - 1, this.topPos + slot.y - 1);
        }
        // The texture is a 143x138 framed box (rest transparent). Draw it 12 px shorter by skipping
        // rows of its uniform interior, matching the shortened list.
        int bgX = this.leftPos + 64;
        int bgY = this.topPos + 16;
        int bottomRows = TABLE_BG_HEIGHT - TABLE_BG_TOP_ROWS - TABLE_BG_SKIPPED_ROWS;
        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        this.minecraft.getTextureManager().bind(TABLE_BACKGROUND);
        blit(poseStack, bgX, bgY, 0, 0, TABLE_BG_WIDTH, TABLE_BG_TOP_ROWS, 208, 160);
        blit(poseStack, bgX, bgY + TABLE_BG_TOP_ROWS, 0, TABLE_BG_TOP_ROWS + TABLE_BG_SKIPPED_ROWS,
                TABLE_BG_WIDTH, bottomRows, 208, 160);
    }

    /**
     * Vanilla-style light gray panel, like LibGui's default root panel background.
     */
    private static void drawPanel(MatrixStack g, int x, int y, int w, int h) {
        int black = 0xFF000000;
        int white = 0xFFFFFFFF;
        int shadow = 0xFF555555;
        int fill = 0xFFC6C6C6;

        fill(g, x + 1, y + 1, x + w - 1, y + h - 1, fill);
        // outline
        fill(g, x + 2, y, x + w - 2, y + 1, black);
        fill(g, x + 2, y + h - 1, x + w - 2, y + h, black);
        fill(g, x, y + 2, x + 1, y + h - 2, black);
        fill(g, x + w - 1, y + 2, x + w, y + h - 2, black);
        fill(g, x + 1, y + 1, x + 2, y + 2, black);
        fill(g, x + w - 2, y + 1, x + w - 1, y + 2, black);
        fill(g, x + 1, y + h - 2, x + 2, y + h - 1, black);
        fill(g, x + w - 2, y + h - 2, x + w - 1, y + h - 1, black);
        // highlight (top/left) and shadow (bottom/right)
        fill(g, x + 2, y + 1, x + w - 3, y + 3, white);
        fill(g, x + 1, y + 2, x + 3, y + h - 3, white);
        fill(g, x + 3, y + h - 3, x + w - 2, y + h - 1, shadow);
        fill(g, x + w - 3, y + 3, x + w - 1, y + h - 2, shadow);
        fill(g, x + 2, y + 2, x + 3, y + 3, white);
    }

    private static void drawSlot(MatrixStack g, int x, int y) {
        fill(g, x, y, x + 18, y + 18, 0xFF8B8B8B);
        fill(g, x, y, x + 17, y + 1, 0xFF373737);
        fill(g, x, y, x + 1, y + 17, 0xFF373737);
        fill(g, x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        fill(g, x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }
}
