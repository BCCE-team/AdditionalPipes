package buildcraft.additionalpipes.platform.network;

import buildcraft.additionalpipes.AdditionalPipes;
import buildcraft.additionalpipes.network.APPacket;
import buildcraft.additionalpipes.network.APProtocol;
import buildcraft.additionalpipes.network.ChunkloadRequestHandler;
import buildcraft.additionalpipes.service.APServices;
import java.io.IOException;
import java.util.Objects;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Bounded AP wire protocol with separate Fabric clientbound and serverbound payload types. */
public final class PlatformNetwork {
    public static final CustomPacketPayload.Type<Serverbound> SERVERBOUND = new CustomPacketPayload.Type<>(
        ResourceLocation.fromNamespaceAndPath(AdditionalPipes.MOD_ID, "services_to_server"));
    public static final CustomPacketPayload.Type<Clientbound> CLIENTBOUND = new CustomPacketPayload.Type<>(
        ResourceLocation.fromNamespaceAndPath(AdditionalPipes.MOD_ID, "services_to_client"));
    public record Serverbound(byte[] bytes) implements CustomPacketPayload {
        @Override public Type<? extends CustomPacketPayload> type() { return SERVERBOUND; }
    }
    public record Clientbound(byte[] bytes) implements CustomPacketPayload {
        @Override public Type<? extends CustomPacketPayload> type() { return CLIENTBOUND; }
    }
    private static final StreamCodec<RegistryFriendlyByteBuf, Serverbound> SERVER_CODEC = StreamCodec.of(
        (buf, payload) -> buf.writeByteArray(payload.bytes()), buf -> new Serverbound(buf.readByteArray(APProtocol.MAX_PACKET_BYTES)));
    private static final StreamCodec<RegistryFriendlyByteBuf, Clientbound> CLIENT_CODEC = StreamCodec.of(
        (buf, payload) -> buf.writeByteArray(payload.bytes()), buf -> new Clientbound(buf.readByteArray(APProtocol.MAX_PACKET_BYTES)));
    private PlatformNetwork() { }
    public static void registerPayloads() {
        PayloadTypeRegistry.playC2S().register(SERVERBOUND, SERVER_CODEC);
        PayloadTypeRegistry.playS2C().register(CLIENTBOUND, CLIENT_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SERVERBOUND, (payload, context) -> {
            ServerPlayer player = context.player();
            var server = APServices.server();
            if (server != null) server.execute(() -> ChunkloadRequestHandler.receive(
                player, payload.bytes(), reply -> sendToPlayer(player, reply)));
        });
    }
    public static void registerClientReceivers() { FabricClientNetwork.register(); }
    public static void sendToServer(APPacket message) {
        if (!message.type().serverbound()) throw new IllegalArgumentException("Wrong AP packet direction");
        FabricClientNetwork.send(new Serverbound(encode(message)));
    }
    public static void sendToPlayer(ServerPlayer player, APPacket message) {
        Objects.requireNonNull(player);
        if (message.type().serverbound()) throw new IllegalArgumentException("Wrong AP packet direction");
        if (ServerPlayNetworking.canSend(player, CLIENTBOUND)) ServerPlayNetworking.send(player, new Clientbound(encode(message)));
    }
    private static byte[] encode(APPacket message) {
        try { return APProtocol.encode(message); }
        catch (IOException e) { throw new IllegalArgumentException("Invalid AP packet", e); }
    }
}
