package buildcraft.additionalpipes.gametest;

import java.io.File;
import javax.xml.parsers.ParserConfigurationException;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.JUnitLikeTestReporter;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Legacy 1.21.1 annotation runner for the shared APCE GameTest scenarios. */
@Mod(ApceNeoGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ApceNeoGameTests {
    public static final String MOD_ID = "apce_gametest";

    public ApceNeoGameTests(IEventBus modBus) {
        modBus.addListener(this::registerTests);
    }

    private void registerTests(RegisterGameTestsEvent event) {
        String report = System.getProperty("apce.gametest.report");
        if (report != null && !report.isBlank()) {
            try {
                GlobalTestReporter.replaceWith(new JUnitLikeTestReporter(new File(report)));
            } catch (ParserConfigurationException exception) {
                throw new IllegalStateException("Cannot create APCE GameTest reporter", exception);
            }
        }
        event.register(ApceNeoGameTests.class);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 350, setupTicks = 1)
    public static void distribution_honors_quotas(GameTestHelper helper) {
        RoutingGameTests.distributionHonorsQuotas(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 350, setupTicks = 1)
    public static void switch_stops_and_resumes_items(GameTestHelper helper) {
        RoutingGameTests.switchStopsAndResumesItems(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 350, setupTicks = 1)
    public static void priority_falls_back_when_full(GameTestHelper helper) {
        RoutingGameTests.priorityFallsBackWhenFull(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 350, setupTicks = 1)
    public static void addition_prefers_matching_inventory(GameTestHelper helper) {
        RoutingGameTests.additionPrefersMatchingInventory(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 200, setupTicks = 1)
    public static void teleport_items_deliver_only_to_matching_receiver(GameTestHelper helper) {
        TeleportGameTests.teleportItemsDeliverOnlyToMatchingReceiver(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 240, setupTicks = 1)
    public static void teleport_fluids_reach_remote_tank(GameTestHelper helper) {
        TeleportGameTests.teleportFluidsReachRemoteTank(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 200, setupTicks = 1)
    public static void every_pipe_places_and_round_trips(GameTestHelper helper) {
        InfrastructureGameTests.everyPipePlacesAndRoundTrips(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 200, setupTicks = 1)
    public static void registries_and_recipes_match_shipped_pipes(GameTestHelper helper) {
        InfrastructureGameTests.registriesAndRecipesMatchShippedPipes(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 200, setupTicks = 1)
    public static void chunk_ticket_ownership_is_reference_counted(GameTestHelper helper) {
        InfrastructureGameTests.chunkTicketOwnershipIsReferenceCounted(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 240, setupTicks = 1)
    public static void teleport_mj_powers_remote_receiver(GameTestHelper helper) {
        EnergyTeleportGameTests.teleportMjPowersRemoteReceiver(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 240, setupTicks = 1)
    public static void teleport_fe_powers_remote_receiver(GameTestHelper helper) {
        EnergyTeleportGameTests.teleportFePowersRemoteReceiver(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 350, setupTicks = 1)
    public static void jeweled_routes_matching_items(GameTestHelper helper) {
        SpecializedItemGameTests.jeweledRoutesMatchingItems(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 460, setupTicks = 1)
    public static void advanced_wood_extracts_only_matching_items(GameTestHelper helper) {
        SpecializedItemGameTests.advancedWoodExtractsOnlyMatchingItems(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 350, setupTicks = 1)
    public static void gravity_feed_pulls_from_above(GameTestHelper helper) {
        SpecializedItemGameTests.gravityFeedPullsFromAbove(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 350, setupTicks = 1)
    public static void closed_pipe_buffers_incoming_items(GameTestHelper helper) {
        SpecializedItemGameTests.closedPipeBuffersIncomingItems(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 300, setupTicks = 1)
    public static void switch_stops_and_resumes_mj(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesMj(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 300, setupTicks = 1)
    public static void switch_stops_and_resumes_fe(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesFe(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 300, setupTicks = 1)
    public static void switch_stops_and_resumes_fluids(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesFluids(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 120, setupTicks = 1)
    public static void water_pump_requires_source_water(GameTestHelper helper) {
        FluidUtilityGameTests.waterPumpRequiresSourceWater(helper);
    }

    @GameTest(templateNamespace = MOD_ID, template = "empty", batch = MOD_ID, timeoutTicks = 240, setupTicks = 1)
    public static void obsidian_pipe_drains_and_returns_bucket(GameTestHelper helper) {
        FluidUtilityGameTests.obsidianPipeDrainsAndReturnsBucket(helper);
    }
}
