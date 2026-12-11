package net.okitsu.gemcasebackport;

import java.util.function.Supplier;

import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** Client/server synchronization for the currently selected gem in a case. */
public final class NetworkHandler {

    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(GemCaseBackport.MOD_ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static int nextId;

    private NetworkHandler() {}

    public static void register() {
        CHANNEL.registerMessage(nextId++, SelectGemPacket.class, SelectGemPacket::encode, SelectGemPacket::decode, SelectGemPacket::handle);
    }

    public static void sendToServer(ResourceLocation id) {
        CHANNEL.sendToServer(new SelectGemPacket(id));
    }

    public static void sendToPlayer(ServerPlayer player, ResourceLocation id) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SelectGemPacket(id));
    }

    public record SelectGemPacket(ResourceLocation gemId) {

        public static void encode(SelectGemPacket packet, FriendlyByteBuf buf) {
            buf.writeResourceLocation(packet.gemId);
        }

        public static SelectGemPacket decode(FriendlyByteBuf buf) {
            return new SelectGemPacket(buf.readResourceLocation());
        }

        public static void handle(SelectGemPacket packet, Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context context = supplier.get();
            if (context.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
                context.enqueueWork(() -> {
                    if (context.getSender() != null && context.getSender().containerMenu instanceof GemCaseMenu menu) {
                        GemCaseBackport.LOGGER.debug("Gem Case selection from {}: {}", context.getSender().getGameProfile().getName(), packet.gemId);
                        var holder = GemRegistry.INSTANCE.holder(packet.gemId);
                        if (holder.isBound()) {
                            menu.setSelectedGem(holder);
                            sendToPlayer(context.getSender(), packet.gemId);
                        }
                    }
                });
            }
            else {
                context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClientNetworkHandler.handleSelection(packet.gemId)));
            }
            context.setPacketHandled(true);
        }
    }
}
