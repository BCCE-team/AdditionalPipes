package buildcraft.additionalpipes.gametest;

import buildcraft.additionalpipes.pipes.APSwitchPipes;
import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftServices;
import buildcraft.api.v2.OperationMode;
import buildcraft.api.v2.content.BuildCraftContentIds;
import buildcraft.api.v2.energy.MjAmount;
import buildcraft.api.v2.fluid.FluidAmount;
import buildcraft.api.v2.fluid.FluidMatcher;
import buildcraft.api.v2.fluid.FluidPort;
import buildcraft.api.v2.fluid.FluidVariant;
import buildcraft.api.v2.fluid.FluidVolume;
import buildcraft.api.v2.pipe.PipeView;
import buildcraft.core.BCCoreBlocks;
import buildcraft.energy.BCEnergyBlocks;
import buildcraft.energy.tile.TileDynamoMJ;
import buildcraft.energy.tile.TileEngineFE;
import buildcraft.factory.BCFactoryBlocks;
import buildcraft.lib.internal.enums.EnumEngineType;
import buildcraft.lib.internal.properties.BuildCraftProperties;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.tile.TilePipeHolder;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Real redstone edges and medium-specific transport through the three non-item switches. */
public final class SwitchGameTests {
    private static final BlockPos SWITCH = new BlockPos(4, 1, 4);
    private static final BlockPos SOURCE = SWITCH.west();
    private static final BlockPos SIGNAL = SWITCH.north();
    private static final FluidVariant WATER = FluidVariant.of(Identifier.parse("minecraft:water"));

    private SwitchGameTests() {}

    public static void switchStopsAndResumesFluids(GameTestHelper helper) {
        BlockPos sink = SWITCH.east(2);
        BlockPos directTank = SWITCH.south();
        helper.setBlock(sink, BCFactoryBlocks.TANK_BLOCK.get());
        helper.setBlock(directTank, BCFactoryBlocks.TANK_BLOCK.get());
        pipe(helper, SOURCE, BuildCraftContentIds.Pipes.GOLD_FLUID);
        PipeView control = pipe(helper, SWITCH, ap(APSwitchPipes.FLUID));
        pipe(helper, SWITCH.east(), BuildCraftContentIds.Pipes.GOLD_FLUID);
        FluidPort source = view(helper, SOURCE).fluidPort(side(helper, Direction.WEST)).orElseThrow();
        FluidPort receiver = tank(helper, sink, Direction.WEST);
        FluidPort wrongSide = tank(helper, directTank, Direction.NORTH);

        helper.runAfterDelay(12, () -> {
            assertOpen(helper, control); // A fluid switch must not directly connect to the neighboring tank.
            pushWater(helper, source, 60);
        });
        helper.runAfterDelay(75, () -> {
            assertWater(helper, receiver, 60);
            helper.assertTrue(contents(wrongSide).isEmpty(), "fluid switch connected directly to a tank");
            helper.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(95, () -> {
            assertClosed(helper, control);
            pushWater(helper, source, 40);
        });
        helper.runAfterDelay(160, () -> {
            assertWater(helper, receiver, 60);
            helper.assertTrue(contents(wrongSide).isEmpty(), "fluid leaked to a different tank while closed");
            helper.setBlock(SIGNAL, Blocks.AIR);
        });
        helper.runAfterDelay(240, () -> {
            assertOpen(helper, control);
            assertWater(helper, receiver, 100);
            helper.assertTrue(contents(wrongSide).isEmpty(), "fluid leaked to the adjacent tank after reopening");
            helper.succeed();
        });
    }

    public static void switchStopsAndResumesMj(GameTestHelper helper) {
        BlockPos sink = SWITCH.east();
        helper.setBlock(sink, BCEnergyBlocks.DYNAMO_MJ.get());
        helper.setBlock(sink.below(), Blocks.REDSTONE_BLOCK);
        TileDynamoMJ dynamo = helper.getBlockEntity(sink, TileDynamoMJ.class);
        PipeView inlet = pipe(helper, SOURCE, BuildCraftContentIds.Pipes.WOOD_POWER);
        PipeView control = pipe(helper, SWITCH, ap(APSwitchPipes.POWER));
        var port = inlet.mjPort(side(helper, Direction.WEST)).orElseThrow();
        MjAmount offer = MjAmount.ofMj(16);
        long ratio = BuildCraftApi.service(BuildCraftServices.ENERGY).conversion().microMjPerFe();
        int[] beforeClose = {0};

        helper.runAfterDelay(20, () -> {
            assertOpen(helper, control);
            var received = port.insert(offer, OperationMode.EXECUTE).transferred();
            helper.assertValueEqual(received, offer, "wooden MJ inlet did not accept the open-network pulse");
        });
        helper.runAfterDelay(105, () -> {
            beforeClose[0] = dynamo.getCurrentFe();
            helper.assertTrue(beforeClose[0] > 0 && beforeClose[0] * ratio <= offer.microMj(),
                "open MJ switch failed to deliver a bounded pulse to the dynamo: " + beforeClose[0]);
            helper.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(130, () -> {
            assertClosed(helper, control);
            helper.assertTrue(port.insert(offer, OperationMode.EXECUTE).transferred().isZero(),
                "closed MJ switch left demand on its source-side inlet");
        });
        helper.runAfterDelay(170, () -> {
            helper.assertValueEqual(dynamo.getCurrentFe(), beforeClose[0], "energy crossed the powered MJ switch");
            helper.setBlock(SIGNAL, Blocks.AIR);
        });
        helper.runAfterDelay(195, () -> {
            assertOpen(helper, control);
            var received = port.insert(offer, OperationMode.EXECUTE).transferred();
            helper.assertValueEqual(received, offer, "reopened MJ switch did not restore demand");
        });
        helper.runAfterDelay(285, () -> {
            int amount = dynamo.getCurrentFe();
            helper.assertTrue(amount > beforeClose[0] && amount * ratio <= 2L * offer.microMj(),
                "reopened MJ switch failed to resume bounded transfer: " + amount);
            helper.succeed();
        });
    }

    public static void switchStopsAndResumesFe(GameTestHelper helper) {
        BlockPos sink = SWITCH.east();
        helper.setBlock(sink, BCCoreBlocks.ENGINE_BC8.get().defaultBlockState()
            .setValue(BuildCraftProperties.ENGINE_TYPE, EnumEngineType.FE));
        TileEngineFE receiver = helper.getBlockEntity(sink, TileEngineFE.class);
        PipeView inlet = pipe(helper, SOURCE, BuildCraftContentIds.Pipes.WOOD_FE);
        PipeView control = pipe(helper, SWITCH, ap(APSwitchPipes.FE));
        var port = inlet.externalEnergyPort(side(helper, Direction.WEST)).orElseThrow();
        long offer = 80;

        helper.runAfterDelay(20, () -> {
            assertOpen(helper, control);
            helper.assertTrue(!helper.getLevel().hasNeighborSignal(helper.absolutePos(sink)),
                "FE receiver must retain energy instead of consuming it");
            helper.assertValueEqual(port.insert(offer, OperationMode.EXECUTE), offer,
                "wooden FE inlet did not accept the open-network pulse");
        });
        helper.runAfterDelay(90, () -> {
            helper.assertValueEqual((long) receiver.getCurrentFe(), offer, "open FE switch did not deliver the full pulse");
            helper.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(115, () -> {
            assertClosed(helper, control);
            helper.assertValueEqual(port.insert(offer, OperationMode.EXECUTE), 0L,
                "closed FE switch left demand on its source-side inlet");
        });
        helper.runAfterDelay(160, () -> {
            helper.assertValueEqual((long) receiver.getCurrentFe(), offer, "energy crossed the powered FE switch");
            helper.setBlock(SIGNAL, Blocks.AIR);
        });
        helper.runAfterDelay(185, () -> {
            assertOpen(helper, control);
            helper.assertValueEqual(port.insert(offer, OperationMode.EXECUTE), offer,
                "reopened FE switch did not restore demand");
        });
        helper.runAfterDelay(255, () -> {
            helper.assertValueEqual((long) receiver.getCurrentFe(), 2 * offer,
                "reopened FE switch lost or duplicated the second pulse");
            helper.succeed();
        });
    }

    private static void pushWater(GameTestHelper helper, FluidPort source, long amount) {
        var water = FluidVolume.of(WATER, amount);
        helper.assertValueEqual(source.insert(water, OperationMode.EXECUTE).transferred(), water,
            "source did not retain the complete fluid pulse");
    }

    private static FluidPort tank(GameTestHelper helper, BlockPos pos, Direction input) {
        return BuildCraftApi.service(BuildCraftServices.PLATFORM).fluidTransfer().orElseThrow()
            .find(helper.getLevel(), helper.absolutePos(pos), side(helper, input)).orElseThrow();
    }

    private static void assertWater(GameTestHelper helper, FluidPort port, long amount) {
        helper.assertValueEqual(contents(port), FluidVolume.of(WATER, amount), "wrong fluid amount or kind at receiver");
    }

    private static FluidVolume contents(FluidPort port) {
        return port.extract(FluidMatcher.any(), FluidAmount.of(16_000), OperationMode.SIMULATE).transferred();
    }

    private static Identifier ap(String path) {
        return Identifier.fromNamespaceAndPath("additionalpipes", path);
    }

    private static Direction side(GameTestHelper helper, Direction relative) {
        return helper.getTestRotation().rotate(relative);
    }

    private static PipeView view(GameTestHelper helper, BlockPos pos) {
        return BuildCraftApi.service(BuildCraftServices.PIPES).pipe(helper.getLevel(), helper.absolutePos(pos)).orElseThrow();
    }

    private static PipeView pipe(GameTestHelper helper, BlockPos pos, Identifier type) {
        helper.setBlock(pos, BCTransportBlocks.pipeHolder.get());
        var tile = helper.getBlockEntity(pos, TilePipeHolder.class);
        tile.onPlacedBy(null, new ItemStack(BuildCraftApi.service(BuildCraftServices.PIPES).createItem(type)));
        PipeView pipe = view(helper, pos);
        helper.assertValueEqual(pipe.typeId(), type, "wrong pipe placed at " + pos);
        return pipe;
    }

    private static void assertOpen(GameTestHelper helper, PipeView control) {
        helper.assertTrue(!helper.getLevel().hasNeighborSignal(helper.absolutePos(SWITCH)),
            "switch was unexpectedly powered");
        helper.assertValueEqual(control.connectedSides(), Set.of(side(helper, Direction.WEST), side(helper, Direction.EAST)),
            "open switch must connect only to its input and output");
    }

    private static void assertClosed(GameTestHelper helper, PipeView control) {
        helper.assertTrue(helper.getLevel().hasNeighborSignal(helper.absolutePos(SWITCH)),
            "redstone signal did not reach the switch");
        helper.assertTrue(control.connectedSides().isEmpty(), "powered switch retained connections: " + control.connectedSides());
    }
}
