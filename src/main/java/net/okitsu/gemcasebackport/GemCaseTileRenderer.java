package net.okitsu.gemcasebackport;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Renders the stored gems as small floating items inside the glass lid. */
public final class GemCaseTileRenderer implements BlockEntityRenderer<GemCaseTile> {
    private final Map<DynamicHolder<Gem>, ItemStack> cache = new HashMap<>();

    public GemCaseTileRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(GemCaseTile tile, float partialTicks, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        Direction facing = tile.getBlockState().getValue(GemCaseBlock.FACING);
        float angle = facing == Direction.NORTH ? 0 : facing == Direction.EAST ? 270 : facing == Direction.SOUTH ? 180 : 90;
        GemCaseAnimationState animation = tile.getAnimationState();
        int index = 0;
        final float px = 1F / 16F;

        for (Map.Entry<DynamicHolder<Gem>, Map<DynamicHolder<LootRarity>, Integer>> entry : tile.gems.entrySet()) {
            int count = entry.getValue().values().stream().mapToInt(Integer::intValue).sum();
            if (count <= 0 || !entry.getKey().isBound()) continue;
            ItemStack stack = this.cache.computeIfAbsent(entry.getKey(), key -> {
                // The original renderer uses the highest purity for the floating
                // preview. LootRarity is the 1.20.1 equivalent of Purity here.
                DynamicHolder<LootRarity> max = RarityRegistry.getMaxRarity();
                return GemRegistry.createGemStack(key.get(), max.get());
            });

            pose.pushPose();
            pose.translate(8 * px, 0, 8 * px);
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.translate(-8 * px, 0, -8 * px);
            pose.translate(0, 16 * px, 0);
            float scale = 1F / 6F;
            pose.scale(scale, scale, scale);

            GemCaseAnimationState.PositionInfo position = animation.getPosition(index, partialTicks);
            float gridX = position.baseSlot() % 4 + position.offsetX();
            float gridZ = position.baseSlot() / 4 + position.offsetZ();
            float offsetX = (2.5F + gridX * 3.75F) / scale;
            float offsetZ = (3.5F + gridZ * 3.25F) / scale;
            pose.translate(offsetX * px, -2 * px / scale + 0.01F * index, offsetZ * px);
            pose.mulPose(Axis.XP.rotationDegrees(45));
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffer, Minecraft.getInstance().level, 0);
            pose.popPose();

            if (++index >= 16) break;
        }
    }
}
