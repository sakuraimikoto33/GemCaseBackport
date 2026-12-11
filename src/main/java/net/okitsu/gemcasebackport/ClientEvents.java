package net.okitsu.gemcasebackport;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Client-only registration kept out of the dedicated-server classloading path. */
@Mod.EventBusSubscriber(modid = GemCaseBackport.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {

    private ClientEvents() {}

    @SubscribeEvent
    public static void registerScreens(FMLClientSetupEvent event) {
        event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(ModContent.GEM_CASE_MENU.get(), GemCaseScreen::new));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModContent.GEM_CASE_TILE.get(), GemCaseTileRenderer::new);
        event.registerBlockEntityRenderer(ModContent.ENDER_GEM_CASE_TILE.get(), GemCaseTileRenderer::new);
    }
}
