package buildcraft.additionalpipes.platform;

import buildcraft.additionalpipes.AdditionalPipes;
import buildcraft.additionalpipes.platform.chunk.PlatformChunkTickets;
import buildcraft.additionalpipes.platform.network.PlatformNetwork;
import buildcraft.additionalpipes.service.APServices;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.level.storage.LevelResource;

public final class AdditionalPipesFabric implements ModInitializer {
    @Override public void onInitialize() {
        AdditionalPipes.initialize();
        APContentRegistry.register();
        PlatformChunkTickets.init();
        PlatformNetwork.registerPayloads();
        ServerLifecycleEvents.SERVER_STARTING.register(server ->
            APServices.serverStarted(server.getWorldPath(LevelResource.ROOT), server));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> APServices.serverStopped());
    }
}
