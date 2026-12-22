package buildcraft.additionalpipes.gametest;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.function.Consumer;

/** Test-only mod. The test instances live in this mod's server data pack. */
@Mod(ApceNeoGameTests.MOD_ID)
public final class ApceNeoGameTests {
    public static final String MOD_ID = "apce_gametest";

    public ApceNeoGameTests(IEventBus modBus) {
        modBus.addListener(this::registerFunctions);
    }

    private void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            register(registry, "distribution_honors_quotas", RoutingGameTests::distributionHonorsQuotas);
            register(registry, "switch_stops_and_resumes_items", RoutingGameTests::switchStopsAndResumesItems);
            register(registry, "priority_falls_back_when_full", RoutingGameTests::priorityFallsBackWhenFull);
            register(registry, "addition_prefers_matching_inventory", RoutingGameTests::additionPrefersMatchingInventory);
            register(registry, "teleport_items_deliver_only_to_matching_receiver", TeleportGameTests::teleportItemsDeliverOnlyToMatchingReceiver);
            register(registry, "teleport_fluids_reach_remote_tank", TeleportGameTests::teleportFluidsReachRemoteTank);
            register(registry, "every_pipe_places_and_round_trips", InfrastructureGameTests::everyPipePlacesAndRoundTrips);
            register(registry, "registries_and_recipes_match_shipped_pipes", InfrastructureGameTests::registriesAndRecipesMatchShippedPipes);
            register(registry, "chunk_ticket_ownership_is_reference_counted", InfrastructureGameTests::chunkTicketOwnershipIsReferenceCounted);
            register(registry, "teleport_mj_powers_remote_receiver", EnergyTeleportGameTests::teleportMjPowersRemoteReceiver);
            register(registry, "teleport_fe_powers_remote_receiver", EnergyTeleportGameTests::teleportFePowersRemoteReceiver);
            register(registry, "jeweled_routes_matching_items", SpecializedItemGameTests::jeweledRoutesMatchingItems);
            register(registry, "advanced_wood_extracts_only_matching_items", SpecializedItemGameTests::advancedWoodExtractsOnlyMatchingItems);
            register(registry, "gravity_feed_pulls_from_above", SpecializedItemGameTests::gravityFeedPullsFromAbove);
            register(registry, "closed_pipe_buffers_incoming_items", SpecializedItemGameTests::closedPipeBuffersIncomingItems);
            register(registry, "switch_stops_and_resumes_mj", SwitchGameTests::switchStopsAndResumesMj);
            register(registry, "switch_stops_and_resumes_fe", SwitchGameTests::switchStopsAndResumesFe);
            register(registry, "switch_stops_and_resumes_fluids", SwitchGameTests::switchStopsAndResumesFluids);
            register(registry, "water_pump_requires_source_water", FluidUtilityGameTests::waterPumpRequiresSourceWater);
            register(registry, "obsidian_pipe_drains_and_returns_bucket", FluidUtilityGameTests::obsidianPipeDrainsAndReturnsBucket);
        });
    }

    private static void register(RegisterEvent.RegisterHelper<Consumer<GameTestHelper>> registry, String name,
                                 Consumer<GameTestHelper> body) {
        registry.register(Identifier.fromNamespaceAndPath(MOD_ID, name), body);
    }
}
