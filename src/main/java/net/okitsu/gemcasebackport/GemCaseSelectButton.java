package net.okitsu.gemcasebackport;

import java.util.function.Function;

import javax.annotation.Nullable;

import com.mojang.blaze3d.systems.RenderSystem;

import dev.shadowsoffire.apotheosis.adventure.affix.salvaging.SalvagingScreen;
import dev.shadowsoffire.apotheosis.adventure.client.GhostVertexBuilder;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** One of the 18 virtual gem selector buttons in the 1.21.1-style GUI. */
public final class GemCaseSelectButton extends AbstractButton {
    private final GemCaseScreen screen;
    private final int index;

    public GemCaseSelectButton(GemCaseScreen screen, int index, int x, int y) {
        super(x, y, 16, 16, CommonComponents.EMPTY);
        this.screen = screen;
        this.index = index;
    }

    @Override
    public void renderWidget(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        GemCaseScreen.SafeSlot slot = this.getSafeSlot();
        if (slot == null) return;
        int count = this.screen.getMenu().getGemCount(slot.gem());
        Function<MultiBufferSource, MultiBufferSource> wrapper = Function.identity();
        if (count == 0) wrapper = GhostVertexBuilder.makeGhostBuffer(0x44);
        SalvagingScreen.renderGuiItem(gfx, slot.displayStack(), this.getX(), this.getY(), wrapper);
        if (count > 1) {
            String text = GemCaseBlock.format(count);
            float scale = text.length() > 2 ? 2F / text.length() : 1F;
            gfx.flush();
            RenderSystem.disableDepthTest();
            gfx.pose().pushPose();
            gfx.pose().scale(scale, scale, 1F);
            gfx.pose().translate(0.0F, 0.0F, 300.0F);
            float tx = (this.getX() + 16 - (Minecraft.getInstance().font.width(text) - 1) * scale) / scale;
            float ty = (this.getY() + 16 - (Minecraft.getInstance().font.lineHeight - 2) * scale) / scale;
            gfx.drawString(Minecraft.getInstance().font, text, (int) tx, (int) ty, 0xAAFFFFFF, true);
            gfx.pose().popPose();
            gfx.flush();
            RenderSystem.enableDepthTest();
        }
        if (this.isHovered()) {
            gfx.pose().pushPose();
            gfx.pose().translate(0.0F, 0.0F, 200.0F);
            gfx.fill(this.getX(), this.getY(), this.getX() + 16, this.getY() + 16, 0x40FFFFFF);
            gfx.pose().popPose();
            // Match Apotheosis: the selector tooltip uses the base gem item name,
            // not the display name of the lowest-rarity stack ("Cracked XXX", etc.).
            Component desc = Component.translatable(slot.displayStack().getDescriptionId());
            gfx.renderTooltip(Minecraft.getInstance().font, desc, mouseX, mouseY);
        }
    }

    @Override
    public void onPress() {
        GemCaseScreen.SafeSlot slot = this.getSafeSlot();
        if (slot == null) return;
        DynamicHolder<Gem> holder = GemRegistry.INSTANCE.holder(slot.gem());
        this.screen.selectGem(holder);
        NetworkHandler.sendToServer(slot.gem().getId());
    }

    @Override
    protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput output) {}

    @Nullable
    private GemCaseScreen.SafeSlot getSafeSlot() {
        int dataIndex = this.screen.getStartIndex() * GemCaseScreen.SLOTS_PER_ROW + this.index;
        return dataIndex >= 0 && dataIndex < this.screen.getData().size() ? this.screen.getData().get(dataIndex) : null;
    }
}
