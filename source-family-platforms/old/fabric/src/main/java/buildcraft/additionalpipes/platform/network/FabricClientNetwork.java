package buildcraft.additionalpipes.platform.network;

import buildcraft.additionalpipes.client.APClientPackets;
import buildcraft.additionalpipes.network.APPacket;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Loaded exclusively on the client. Copy buffer bytes before scheduling client work. */
final class FabricClientNetwork {
    private FabricClientNetwork() { }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(PlatformNetwork.CLIENTBOUND, (client, handler, buffer, reply) -> {
            byte[] bytes = PlatformNetwork.read(buffer);
            if (bytes != null) client.execute(() -> APClientPackets.receive(bytes));
        });
    }

    static void send(APPacket message) {
        if (ClientPlayNetworking.canSend(PlatformNetwork.SERVERBOUND)) {
            ClientPlayNetworking.send(PlatformNetwork.SERVERBOUND, PlatformNetwork.encode(message));
        }
    }
}
