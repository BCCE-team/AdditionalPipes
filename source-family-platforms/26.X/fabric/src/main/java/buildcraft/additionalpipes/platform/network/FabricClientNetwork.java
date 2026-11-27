package buildcraft.additionalpipes.platform.network;

import buildcraft.additionalpipes.client.APClientPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** Loaded exclusively from client entrypoints and client GUI actions. */
final class FabricClientNetwork {
    private FabricClientNetwork() { }
    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(PlatformNetwork.CLIENTBOUND, (payload, context) ->
            Minecraft.getInstance().execute(() -> APClientPackets.receive(payload.bytes())));
    }
    static void send(PlatformNetwork.Serverbound payload) {
        if (ClientPlayNetworking.canSend(PlatformNetwork.SERVERBOUND)) ClientPlayNetworking.send(payload);
    }
}
