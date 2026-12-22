package buildcraft.additionalpipes.platform;

import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftRegistries;
import buildcraft.api.v2.content.BuildCraftContentIds;
import buildcraft.core.BCCore;
import buildcraft.energy.BCEnergy;
import buildcraft.lib.BCLib;
import buildcraft.lib.net.MessageManager;
import buildcraft.transport.BCTransport;
import net.minecraft.resources.ResourceLocation;

/**
 * Fabric's dependency constraints resolve installed mods, not the execution
 * order of their main entrypoints. BCCE 8.0.30 exposes idempotent module
 * bootstraps; run the prerequisite prefix of its normal common bootstrap
 * before registering AP content, even if AP's main entrypoint runs first.
 * Do not invoke BCCE's whole ModInitializer: that would install duplicate
 * callbacks. Do not finish/freeze BCCE registries here, either.
 */
final class FabricBCCERegistration {
    private FabricBCCERegistration() { }

    static void ensureTransportReady() {
        MessageManager.registerPayloads();
        BCLib.bootstrap();
        BCCore.bootstrap();
        BCEnergy.bootstrap();
        BCTransport.bootstrap();

        // Validate every required base pipe type before AP mutates any
        // of the component/type registries. A missing built-in pipe is a
        // dependency failure, not a reason to synthesize different defaults.
        var types = BuildCraftApi.registry(BuildCraftRegistries.PIPE_TYPES);
        for (ResourceLocation id : new ResourceLocation[] {
            BuildCraftContentIds.Pipes.GOLD_FLUID,
            BuildCraftContentIds.Pipes.IRON_POWER,
            BuildCraftContentIds.Pipes.GOLD_POWER,
            BuildCraftContentIds.Pipes.IRON_FE,
            BuildCraftContentIds.Pipes.GOLD_FE
        }) {
            if (types.get(id) == null) {
                throw new IllegalStateException("BCCE transport bootstrap completed without required pipe type: " + id);
            }
        }
    }
}
