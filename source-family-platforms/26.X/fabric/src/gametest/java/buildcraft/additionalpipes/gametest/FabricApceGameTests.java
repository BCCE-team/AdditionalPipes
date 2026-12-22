package buildcraft.additionalpipes.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Native Fabric GameTest entry point; all scenarios are shared with NeoForge. */
public final class FabricApceGameTests {

    @GameTest(structure = "apce_gametest:empty", maxTicks = 200)
    public void registriesAndRecipesMatchShippedPipes(GameTestHelper helper) {
        InfrastructureGameTests.registriesAndRecipesMatchShippedPipes(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 200)
    public void everyPipePlacesAndRoundTrips(GameTestHelper helper) {
        InfrastructureGameTests.everyPipePlacesAndRoundTrips(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 200)
    public void chunkTicketOwnershipIsReferenceCounted(GameTestHelper helper) {
        InfrastructureGameTests.chunkTicketOwnershipIsReferenceCounted(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 350)
    public void distributionHonorsQuotas(GameTestHelper helper) {
        RoutingGameTests.distributionHonorsQuotas(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 350)
    public void switchStopsAndResumesItems(GameTestHelper helper) {
        RoutingGameTests.switchStopsAndResumesItems(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 350)
    public void priorityFallsBackWhenFull(GameTestHelper helper) {
        RoutingGameTests.priorityFallsBackWhenFull(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 350)
    public void additionPrefersMatchingInventory(GameTestHelper helper) {
        RoutingGameTests.additionPrefersMatchingInventory(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 200)
    public void teleportItemsDeliverOnlyToMatchingReceiver(GameTestHelper helper) {
        TeleportGameTests.teleportItemsDeliverOnlyToMatchingReceiver(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 240)
    public void teleportFluidsReachRemoteTank(GameTestHelper helper) {
        TeleportGameTests.teleportFluidsReachRemoteTank(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 240)
    public void teleportMjPowersRemoteReceiver(GameTestHelper helper) {
        EnergyTeleportGameTests.teleportMjPowersRemoteReceiver(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 240)
    public void teleportFePowersRemoteReceiver(GameTestHelper helper) {
        EnergyTeleportGameTests.teleportFePowersRemoteReceiver(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 350)
    public void jeweledRoutesMatchingItems(GameTestHelper helper) {
        SpecializedItemGameTests.jeweledRoutesMatchingItems(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 460)
    public void advancedWoodExtractsOnlyMatchingItems(GameTestHelper helper) {
        SpecializedItemGameTests.advancedWoodExtractsOnlyMatchingItems(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 350)
    public void gravityFeedPullsFromAbove(GameTestHelper helper) {
        SpecializedItemGameTests.gravityFeedPullsFromAbove(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 350)
    public void closedPipeBuffersIncomingItems(GameTestHelper helper) {
        SpecializedItemGameTests.closedPipeBuffersIncomingItems(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 300)
    public void switchStopsAndResumesMj(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesMj(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 300)
    public void switchStopsAndResumesFe(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesFe(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 300)
    public void switchStopsAndResumesFluids(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesFluids(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 120)
    public void waterPumpRequiresSourceWater(GameTestHelper helper) {
        FluidUtilityGameTests.waterPumpRequiresSourceWater(helper);
    }

    @GameTest(structure = "apce_gametest:empty", maxTicks = 240)
    public void obsidianPipeDrainsAndReturnsBucket(GameTestHelper helper) {
        FluidUtilityGameTests.obsidianPipeDrainsAndReturnsBucket(helper);
    }
}
