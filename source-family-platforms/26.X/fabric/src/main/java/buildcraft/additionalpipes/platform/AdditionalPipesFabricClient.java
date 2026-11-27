package buildcraft.additionalpipes.platform;

import buildcraft.additionalpipes.platform.network.PlatformNetwork;
import net.fabricmc.api.ClientModInitializer;

public final class AdditionalPipesFabricClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        APAdvancedWoodScreens.register();
        PlatformNetwork.registerClientReceivers();
    }
}
