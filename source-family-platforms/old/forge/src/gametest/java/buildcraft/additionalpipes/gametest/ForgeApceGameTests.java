package buildcraft.additionalpipes.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.parsers.ParserConfigurationException;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.JUnitLikeTestReporter;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Forge 1.19.2/1.20.1 native registration for the shared APCE scenarios. */
@GameTestHolder("apce_gametest")
@PrefixGameTestTemplate(false)
@Mod.EventBusSubscriber(modid = "additionalpipes", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ForgeApceGameTests {
    private ForgeApceGameTests() {}

    @SubscribeEvent
    public static void configureReport(RegisterGameTestsEvent event) {
        String output = System.getProperty("apce.gametest.report");
        if (output == null || output.isBlank()) return;
        try {
            Path report = Path.of(output).toAbsolutePath().normalize();
            Files.createDirectories(report.getParent());
            GlobalTestReporter.replaceWith(new JUnitLikeTestReporter(report.toFile()));
        } catch (IOException | ParserConfigurationException error) {
            throw new IllegalStateException("Cannot create APCE GameTest report", error);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void registriesAndRecipesMatchShippedPipes(GameTestHelper helper) {
        InfrastructureGameTests.registriesAndRecipesMatchShippedPipes(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyPipePlacesAndRoundTrips(GameTestHelper helper) {
        InfrastructureGameTests.everyPipePlacesAndRoundTrips(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void chunkTicketOwnershipIsReferenceCounted(GameTestHelper helper) {
        InfrastructureGameTests.chunkTicketOwnershipIsReferenceCounted(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 350)
    public static void distributionHonorsQuotas(GameTestHelper helper) {
        RoutingGameTests.distributionHonorsQuotas(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 350)
    public static void switchStopsAndResumesItems(GameTestHelper helper) {
        RoutingGameTests.switchStopsAndResumesItems(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 350)
    public static void priorityFallsBackWhenFull(GameTestHelper helper) {
        RoutingGameTests.priorityFallsBackWhenFull(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 350)
    public static void additionPrefersMatchingInventory(GameTestHelper helper) {
        RoutingGameTests.additionPrefersMatchingInventory(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void teleportItemsDeliverOnlyToMatchingReceiver(GameTestHelper helper) {
        TeleportGameTests.teleportItemsDeliverOnlyToMatchingReceiver(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void teleportFluidsReachRemoteTank(GameTestHelper helper) {
        TeleportGameTests.teleportFluidsReachRemoteTank(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void teleportMjPowersRemoteReceiver(GameTestHelper helper) {
        EnergyTeleportGameTests.teleportMjPowersRemoteReceiver(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void teleportFePowersRemoteReceiver(GameTestHelper helper) {
        EnergyTeleportGameTests.teleportFePowersRemoteReceiver(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 350)
    public static void jeweledRoutesMatchingItems(GameTestHelper helper) {
        SpecializedItemGameTests.jeweledRoutesMatchingItems(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 460)
    public static void advancedWoodExtractsOnlyMatchingItems(GameTestHelper helper) {
        SpecializedItemGameTests.advancedWoodExtractsOnlyMatchingItems(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 350)
    public static void gravityFeedPullsFromAbove(GameTestHelper helper) {
        SpecializedItemGameTests.gravityFeedPullsFromAbove(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 350)
    public static void closedPipeBuffersIncomingItems(GameTestHelper helper) {
        SpecializedItemGameTests.closedPipeBuffersIncomingItems(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void switchStopsAndResumesMj(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesMj(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void switchStopsAndResumesFe(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesFe(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void switchStopsAndResumesFluids(GameTestHelper helper) {
        SwitchGameTests.switchStopsAndResumesFluids(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void waterPumpRequiresSourceWater(GameTestHelper helper) {
        FluidUtilityGameTests.waterPumpRequiresSourceWater(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void obsidianPipeDrainsAndReturnsBucket(GameTestHelper helper) {
        FluidUtilityGameTests.obsidianPipeDrainsAndReturnsBucket(helper);
    }
}
