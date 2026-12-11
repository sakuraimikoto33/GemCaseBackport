package net.okitsu.gemcasebackport;

import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Client-only packet actions kept out of the common network class. */
public final class ClientNetworkHandler {
    private ClientNetworkHandler() {}

    public static void handleSelection(ResourceLocation gemId) {
        if (Minecraft.getInstance().screen instanceof GemCaseScreen screen) {
            screen.selectFromServer(GemRegistry.INSTANCE.holder(gemId));
        }
    }
}
