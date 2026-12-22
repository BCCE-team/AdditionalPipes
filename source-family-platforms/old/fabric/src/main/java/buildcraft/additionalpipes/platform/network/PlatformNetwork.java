package buildcraft.additionalpipes.platform.network;

import buildcraft.additionalpipes.AdditionalPipes;
import buildcraft.additionalpipes.network.APPacket;
import buildcraft.additionalpipes.network.APProtocol;
import buildcraft.additionalpipes.network.ChunkloadRequestHandler;
import java.io.IOException;
import java.util.Objects;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** AP protocol adapter for Fabric 1.20.1's buffer-based play networking. */
public final class PlatformNetwork {
    static final ResourceLocation SERVERBOUND = new ResourceLocation(AdditionalPipes.MOD_ID, "services_to_server");
    static final ResourceLocation CLIENTBOUND = new ResourceLocation(AdditionalPipes.MOD_ID, "services_to_client");
    private PlatformNetwork() { }

    public static void registerPayloads() {
        ServerPlayNetworking.registerGlobalReceiver(SERVERBOUND, (server, player, handler, buffer, reply) -> {
            byte[] bytes = read(buffer);
            if (bytes != null) server.execute(() -> ChunkloadRequestHandler.receive(
                player, bytes, message -> sendToPlayer(player, message)));
        });
    }

    static byte[] read(FriendlyByteBuf buffer) {
        try {
            byte[] bytes = buffer.readByteArray(APProtocol.MAX_PACKET_BYTES);
            return buffer.isReadable() ? null : bytes;
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    public static void registerClientReceivers() { FabricClientNetwork.register(); }

    public static void sendToServer(APPacket message) {
        if (!message.type().serverbound()) throw new IllegalArgumentException("Wrong AP packet direction");
        FabricClientNetwork.send(message);
    }

    public static void sendToPlayer(ServerPlayer player, APPacket message) {
        Objects.requireNonNull(player);
        if (message.type().serverbound()) throw new IllegalArgumentException("Wrong AP packet direction");
        if (ServerPlayNetworking.canSend(player, CLIENTBOUND)) {
            ServerPlayNetworking.send(player, CLIENTBOUND, encode(message));
        }
    }

    static FriendlyByteBuf encode(APPacket message) {
        try {
            byte[] bytes = APProtocol.encode(message);
            return PacketByteBufs.create().writeByteArray(bytes);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid AP packet", e);
        }
    }
}
