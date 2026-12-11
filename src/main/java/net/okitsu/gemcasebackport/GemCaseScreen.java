package net.okitsu.gemcasebackport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import javax.annotation.Nullable;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;

import dev.shadowsoffire.apotheosis.adventure.affix.salvaging.SalvagingScreen;
import dev.shadowsoffire.apotheosis.adventure.client.GhostVertexBuilder;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** The 1.21.1 Gem Case layout adapted to 1.20.1's GuiGraphics API. */
public final class GemCaseScreen extends AbstractContainerScreen<GemCaseMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(GemCaseBackport.MOD_ID, "textures/gui/gem_case.png");
    public static final int MAX_ROWS = 3;
    public static final int SLOTS_PER_ROW = 6;
    public static final int LEFT_PANEL_WIDTH = 65;
    public static final int LEFT_PANEL_HEIGHT = 193;
    public static final int LEFT_PANEL_Y_OFFSET = 16;
    private static final int MAX_VISIBLE_RARITIES = 6;

    private final List<SafeSlot> data = new ArrayList<>();
    private final List<GemCaseSelectButton> selectButtons = new ArrayList<>();
    private final List<Button> upgradeButtons = new ArrayList<>();
    private EditBox filter;
    private float scrollOffs;
    private boolean scrolling;
    private int startIndex;
    private int rarityScrollOffset;

    public GemCaseScreen(GemCaseMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 230;
        this.menu.setNotifier(this::containerChanged);
        this.containerChanged();
    }

    @Override
    protected void init() {
        super.init();
        this.filter = this.addRenderableWidget(new EditBox(this.font, this.leftPos + 16, this.topPos + 16, 110, 11, Component.empty()));
        this.filter.setBordered(false);
        this.filter.setTextColor(0x97714F);
        this.filter.setResponder(text -> this.containerChanged());

        this.selectButtons.clear();
        for (int i = 0; i < MAX_ROWS * SLOTS_PER_ROW; i++) {
            GemCaseSelectButton button = new GemCaseSelectButton(this, i, this.leftPos + 21 + i % SLOTS_PER_ROW * 18,
                this.topPos + 31 + i / SLOTS_PER_ROW * 19);
            this.selectButtons.add(button);
            this.addRenderableWidget(button);
        }

        this.upgradeButtons.clear();
        // The first rarity is the base tier and has no upgrade action.  The original
        // Gem Case displays one button for each transition to the next rarity.
        for (int rarityIndex = 1; rarityIndex < this.menu.getRarities().size(); rarityIndex++) {
            final int index = rarityIndex;
            int buttonIndex = rarityIndex - 1;
            Button button = new TextureButton(this.leftPos + 30 + buttonIndex * 18, this.topPos + 109, ignored -> {
                boolean all = hasShiftDown();
                Minecraft.getInstance().gameMode.handleInventoryButtonClick(this.menu.containerId, index | (all ? 0x1000 : 0));
            });
            button.visible = false;
            this.upgradeButtons.add(button);
            this.addRenderableWidget(button);
        }
        this.containerChanged();
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        int left = this.leftPos;
        int top = this.topPos;
        gfx.blit(TEXTURE, left, top, 0, 0, this.imageWidth, this.imageHeight, 307, 256);
        int scrollbar = (int) (90F * this.scrollOffs);
        gfx.blit(TEXTURE, left + 13, top + 29 + scrollbar, 303, this.isScrollBarActive() ? 0 : 12, 4, 12, 307, 256);
        gfx.blit(TEXTURE, left - LEFT_PANEL_WIDTH, top + LEFT_PANEL_Y_OFFSET, 198, 0, LEFT_PANEL_WIDTH, LEFT_PANEL_HEIGHT, 307, 256);

        if (this.menu.selectedGem != null) {
            List<Integer> rarityView = this.getRarityViewIndices();
            for (int viewIndex = 0; viewIndex < rarityView.size(); viewIndex++) {
                int visibleIndex = viewIndex - this.rarityScrollOffset;
                if (visibleIndex < 0 || visibleIndex >= MAX_VISIBLE_RARITIES) continue;
                int i = rarityView.get(viewIndex);
                DynamicHolder<LootRarity> rarity = this.menu.getRarities().get(i);
                if (this.menu.getGemCount(this.menu.selectedGem, rarity) == 0) {
                    ItemStack ghost = GemRegistry.createGemStack(this.menu.selectedGem, rarity.get());
                    Function<MultiBufferSource, MultiBufferSource> wrapper = GhostVertexBuilder.makeGhostBuffer(0x44);
                    SalvagingScreen.renderGuiItem(gfx, ghost, left + 21 + visibleIndex * 18, top + 91, wrapper);
                }
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        for (Slot slot : this.menu.slots) {
            if (slot instanceof GemCaseSlot gemSlot && slot.x >= 0 && gemSlot.hasItem() && gemSlot.getStoredCount() > 1) {
                this.drawCount(gfx, GemCaseBlock.format(gemSlot.getStoredCount()), this.leftPos + slot.x, this.topPos + slot.y);
            }
        }
        if (this.canScrollRaritiesLeft()) {
            gfx.drawString(this.font, "◄", this.leftPos + 13, this.topPos + 93, 0xFFAAAAAA, false);
        }
        if (this.canScrollRaritiesRight()) {
            gfx.drawString(this.font, "►", this.leftPos + 21 + MAX_VISIBLE_RARITIES * 18 + 1, this.topPos + 93, 0xFFAAAAAA, false);
        }
        this.renderTooltip(gfx, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics gfx, int mouseX, int mouseY) {
        super.renderTooltip(gfx, mouseX, mouseY);
        if (this.menu.selectedGem != null && this.menu.getCarried().isEmpty()) {
            List<Integer> rarityView = this.getRarityViewIndices();
            for (int viewIndex = 0; viewIndex < rarityView.size(); viewIndex++) {
                int visibleIndex = viewIndex - this.rarityScrollOffset;
                if (visibleIndex < 0 || visibleIndex >= MAX_VISIBLE_RARITIES) continue;
                int i = rarityView.get(viewIndex);
                int x = this.leftPos + 21 + visibleIndex * 18;
                int y = this.topPos + 91;
                if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16
                    && this.menu.getGemCount(this.menu.selectedGem, this.menu.getRarities().get(i)) == 0) {
                    ItemStack stack = GemRegistry.createGemStack(this.menu.selectedGem, this.menu.getRarities().get(i).get());
                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(stack.getHoverName());
                    tooltip.add(Component.translatable("tooltip.gemcasebackport.none_owned").withStyle(ChatFormatting.RED));
                    tooltip.add(CommonComponents.SPACE);
                    stack.getItem().appendHoverText(stack, Minecraft.getInstance().level, tooltip, TooltipFlag.NORMAL);
                    gfx.renderComponentTooltip(this.font, tooltip, mouseX, mouseY);
                    break;
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.scrolling = false;
        if (this.filter != null && this.getFocused() == this.filter && !this.filter.isMouseOver(mouseX, mouseY)) {
            this.setFocused(null);
        }
        if (this.filter != null && this.filter.isMouseOver(mouseX, mouseY) && button == 1) {
            this.filter.setValue("");
            return true;
        }
        if (this.isOverRarityScrollArea(mouseX, mouseY)) {
            int rightArrow = this.leftPos + 21 + MAX_VISIBLE_RARITIES * 18;
            if (mouseX >= rightArrow && this.canScrollRaritiesRight()) {
                this.setRarityScrollOffset(this.rarityScrollOffset + 1);
                return true;
            }
            if (mouseX < this.leftPos + 21 && this.canScrollRaritiesLeft()) {
                this.setRarityScrollOffset(this.rarityScrollOffset - 1);
                return true;
            }
        }
        if (mouseX >= this.leftPos + 14 && mouseX < this.leftPos + 18 && mouseY >= this.topPos + 29 && mouseY < this.topPos + 132) {
            this.scrolling = true;
            this.updateScroll(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        if (this.minecraft.options.keyInventory.isActiveAndMatches(key) && this.getFocused() == this.filter) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.scrolling && this.isScrollBarActive()) {
            this.updateScroll(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.isOverRarityScrollArea(mouseX, mouseY)) {
            if (this.getRarityViewIndices().size() > MAX_VISIBLE_RARITIES) {
                this.setRarityScrollOffset(this.rarityScrollOffset + (delta > 0 ? 1 : -1));
            }
            return true;
        }
        if (this.isScrollBarActive()) {
            int rows = this.getOffscreenRows();
            this.scrollOffs = Mth.clamp(this.scrollOffs - (float) delta / rows, 0, 1);
            this.startIndex = (int) (this.scrollOffs * rows + 0.5D);
        }
        return true;
    }

    private void updateScroll(double mouseY) {
        if (!this.isScrollBarActive()) return;
        double barTop = this.topPos + 14;
        double barBottom = barTop + 103;
        this.scrollOffs = (float) ((mouseY - barTop - 6) / (barBottom - barTop - 12) - 0.12);
        this.scrollOffs = Mth.clamp(this.scrollOffs, 0, 1);
        this.startIndex = (int) (this.scrollOffs * this.getOffscreenRows() + 0.5D);
    }

    private void containerChanged() {
        if (this.filter == null) return;
        this.data.clear();
        for (Gem gem : GemRegistry.INSTANCE.getValues()) {
            ItemStack display = GemRegistry.createGemStack(gem, gem.getMinRarity());
            this.data.add(new SafeSlot(gem, this.menu.getGemCount(gem), display));
        }
        this.filterData();
        this.data.sort(Comparator.<SafeSlot>comparingInt(slot -> slot.count <= 0 ? 1 : 0).thenComparing(slot -> slot.gem.getId().toString()));
        if (!this.isScrollBarActive()) {
            this.scrollOffs = 0;
            this.startIndex = 0;
        }
        this.clampRarityScrollOffset();
        this.refreshUpgradeButtons();
        this.updateRarityView();
    }

    private void filterData() {
        Iterator<SafeSlot> iterator = this.data.iterator();
        String search = this.filter.getValue().trim().toLowerCase(Locale.ROOT);
        ItemStack filterStack = this.menu.getFilterStack();
        while (iterator.hasNext()) {
            SafeSlot slot = iterator.next();
            String displayName = ChatFormatting.stripFormatting(slot.displayStack.getHoverName().getString()).toLowerCase(Locale.ROOT);
            if (!search.isEmpty() && !displayName.contains(search)) {
                iterator.remove();
                continue;
            }
            if (!filterStack.isEmpty() && !slot.gem.getBonus(LootCategory.forItem(filterStack), slot.gem.getMinRarity()).isPresent()) {
                iterator.remove();
            }
        }
    }

    private void refreshUpgradeButtons() {
        for (int i = 0; i < this.upgradeButtons.size(); i++) {
            Button button = this.upgradeButtons.get(i);
            if (i + 1 >= this.menu.getRarities().size()) {
                button.active = false;
                button.visible = false;
                continue;
            }
            DynamicHolder<LootRarity> target = this.menu.getRarities().get(i + 1);
            GemUpgradeMatch match = this.menu.getUpgradeMatch(target);
            button.active = match != null;
            if (match != null) {
                ItemStack dust = this.menu.getUpgradeMaterial(match.dustSlot());
                ItemStack material = this.menu.getUpgradeMaterial(match.materialSlot());
                Component cost = Component.translatable("button.gemcasebackport.upgrade_cost", match.dustCost(), dust.getHoverName(),
                    match.materialCost(), material.getHoverName());
                ((TextureButton) button).setUpgradeTooltips(cost, Component.empty(),
                    Component.translatable("button.gemcasebackport.upgrade_all").withStyle(ChatFormatting.YELLOW));
            }
            else {
                DynamicHolder<LootRarity> source = this.menu.getRarities().get(i);
                boolean noGems = this.menu.selectedGem == null || this.menu.getGemCount(this.menu.selectedGem, source) < 2;
                Component inactive = Component.translatable(noGems
                    ? "button.gemcasebackport.upgrade_no_gems"
                    : "button.gemcasebackport.upgrade_no_materials").withStyle(ChatFormatting.RED);
                ((TextureButton) button).setUpgradeTooltips(Component.empty(), inactive, Component.empty());
            }
        }
    }

    private void updateRarityView() {
        List<Integer> rarityView = this.getRarityViewIndices();
        int rarityIndex = 0;
        for (Slot slot : this.menu.slots) {
            if (!(slot instanceof GemCaseSlot)) continue;
            int viewIndex = rarityView.indexOf(rarityIndex);
            int visibleIndex = viewIndex - this.rarityScrollOffset;
            if (visibleIndex >= 0 && visibleIndex < MAX_VISIBLE_RARITIES) {
                this.setSlotPosition(slot, 21 + visibleIndex * 18, 91);
            }
            else {
                this.setSlotPosition(slot, -1000, 91);
            }
            rarityIndex++;
        }

        for (int i = 0; i < this.upgradeButtons.size(); i++) {
            Button button = this.upgradeButtons.get(i);
            int viewIndex = rarityView.indexOf(i);
            int nextViewIndex = rarityView.indexOf(i + 1);
            int visibleIndex = viewIndex - this.rarityScrollOffset;
            boolean visible = viewIndex >= 0 && nextViewIndex == viewIndex + 1
                && visibleIndex >= 0 && visibleIndex < MAX_VISIBLE_RARITIES - 1;
            button.visible = visible;
            if (visible) {
                button.setX(this.leftPos + 30 + visibleIndex * 18);
                button.setY(this.topPos + 109);
            }
        }
    }

    private void setSlotPosition(Slot slot, int x, int y) {
        try {
            // Forge's 1.20.1 runtime uses the SRG field names for Slot.x/y.
            // Looking up the source names works in a development environment but
            // fails in the packaged client, leaving the real items at their old
            // positions while only the custom overlays appear to scroll.
            java.lang.reflect.Field xField = findSlotField("f_40220_", "x");
            java.lang.reflect.Field yField = findSlotField("f_40221_", "y");
            xField.setAccessible(true);
            yField.setAccessible(true);
            xField.setInt(slot, x);
            yField.setInt(slot, y);
        }
        catch (ReflectiveOperationException e) {
            GemCaseBackport.LOGGER.error("Failed to move Gem Case rarity slot", e);
        }
    }

    private static java.lang.reflect.Field findSlotField(String runtimeName, String developmentName)
        throws NoSuchFieldException {
        try {
            return Slot.class.getDeclaredField(runtimeName);
        }
        catch (NoSuchFieldException ignored) {
            return Slot.class.getDeclaredField(developmentName);
        }
    }

    private boolean canScrollRaritiesLeft() {
        return this.rarityScrollOffset > 0;
    }

    private boolean canScrollRaritiesRight() {
        return this.rarityScrollOffset + MAX_VISIBLE_RARITIES < this.getRarityViewIndices().size();
    }

    private boolean isOverRarityScrollArea(double mouseX, double mouseY) {
        int x0 = this.leftPos + 14;
        int x1 = x0 + MAX_VISIBLE_RARITIES * 18 + 4;
        int y0 = this.topPos + 83;
        int y1 = this.topPos + 127;
        return mouseX >= x0 && mouseX < x1 && mouseY >= y0 && mouseY < y1;
    }

    private void setRarityScrollOffset(int offset) {
        int maxOffset = Math.max(0, this.getRarityViewIndices().size() - MAX_VISIBLE_RARITIES);
        this.rarityScrollOffset = Mth.clamp(offset, 0, maxOffset);
        this.updateRarityView();
    }

    /**
     * Returns global rarity indices that are valid for the selected gem. Empty
     * rarities inside this range are intentionally retained so their ghost
     * items and upgrade path remain visible.
     */
    private List<Integer> getRarityViewIndices() {
        List<Integer> result = new ArrayList<>();
        Gem selected = this.menu.selectedGem;
        for (int i = 0; i < this.menu.getRarities().size(); i++) {
            DynamicHolder<LootRarity> rarity = this.menu.getRarities().get(i);
            if (selected == null
                || (rarity.get().isAtLeast(selected.getMinRarity())
                    && rarity.get().isAtMost(selected.getMaxRarity()))) {
                result.add(i);
            }
        }
        return result;
    }

    private void clampRarityScrollOffset() {
        int maxOffset = Math.max(0, this.getRarityViewIndices().size() - MAX_VISIBLE_RARITIES);
        this.rarityScrollOffset = Mth.clamp(this.rarityScrollOffset, 0, maxOffset);
    }

    private void drawCount(GuiGraphics gfx, String text, int x, int y) {
        float scale = text.length() > 2 ? 2F / text.length() : 1F;
        gfx.flush();
        RenderSystem.disableDepthTest();
        gfx.pose().pushPose();
        gfx.pose().scale(scale, scale, 1F);
        gfx.pose().translate(0.0F, 0.0F, 300.0F);
        float tx = (x + 16 - (this.font.width(text) - 1) * scale) / scale;
        float ty = (y + 16 - (this.font.lineHeight - 2) * scale) / scale;
        gfx.drawString(this.font, text, (int) tx, (int) ty, 0xFFFFFFFF, true);
        gfx.pose().popPose();
        gfx.flush();
        RenderSystem.enableDepthTest();
    }

    private boolean isScrollBarActive() {
        return this.data.size() > MAX_ROWS * SLOTS_PER_ROW;
    }

    private int getOffscreenRows() {
        return Math.max(1, (int) Math.ceil((this.data.size() - MAX_ROWS * SLOTS_PER_ROW) / (double) SLOTS_PER_ROW));
    }

    /** Keeps recipe-viewer overlays from covering the left-side material panel. */
    public List<Rect2i> getExclusionAreas() {
        return List.of(new Rect2i(this.leftPos - LEFT_PANEL_WIDTH, this.topPos + LEFT_PANEL_Y_OFFSET,
            LEFT_PANEL_WIDTH, LEFT_PANEL_HEIGHT));
    }

    @Override
    public int getSlotColor(int index) {
        return 0x40FFFFFF;
    }

    public void selectGem(DynamicHolder<Gem> holder) {
        // Each gem can have a different min/max rarity range. Reusing the
        // previous gem's horizontal offset can hide every valid slot for the
        // newly selected gem.
        this.rarityScrollOffset = 0;
        this.menu.setSelectedGem(holder);
        this.containerChanged();
    }

    public void selectFromServer(DynamicHolder<Gem> holder) {
        this.selectGem(holder);
    }

    public List<SafeSlot> getData() {
        return this.data;
    }

    public int getStartIndex() {
        return this.startIndex;
    }

    public record SafeSlot(Gem gem, int count, ItemStack displayStack) {}

    /** Uses the three-state upgrade button sprites from the generated GUI atlas. */
    private static final class TextureButton extends Button {
        private Component activeTooltip = Component.empty();
        private Component inactiveTooltip = Component.empty();
        private Component upgradeAllTooltip = Component.empty();

        private TextureButton(int x, int y, OnPress onPress) {
            super(x, y, 16, 16, Component.empty(), onPress, DEFAULT_NARRATION);
        }

        private void setUpgradeTooltips(Component active, Component inactive, Component upgradeAll) {
            this.activeTooltip = active;
            this.inactiveTooltip = inactive;
            this.upgradeAllTooltip = upgradeAll;
            this.updateTooltip();
        }

        private void updateTooltip() {
            Component tooltip = this.isActive() ? this.activeTooltip : this.inactiveTooltip;
            if (this.isActive() && Screen.hasShiftDown() && !this.upgradeAllTooltip.getString().isEmpty()) {
                tooltip = tooltip.copy().append(CommonComponents.NEW_LINE).append(this.upgradeAllTooltip);
            }
            this.setTooltip(Tooltip.create(tooltip));
        }

        @Override
        public void renderWidget(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
            this.updateTooltip();
            int textureY = 29;
            if (!this.isActive()) textureY += this.height;
            else if (this.isHoveredOrFocused()) textureY += this.height * 2;
            gfx.blit(TEXTURE, this.getX(), this.getY(), 291, textureY, this.width, this.height, 307, 256);
        }
    }
}
