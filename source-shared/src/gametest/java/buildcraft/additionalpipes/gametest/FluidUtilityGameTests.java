package buildcraft.additionalpipes.gametest;

import buildcraft.additionalpipes.APConfiguration;
import buildcraft.additionalpipes.pipes.APUtilityPipes;
import buildcraft.additionalpipes.pipes.ObsidianFluidComponent;
import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftServices;
import buildcraft.api.v2.OperationMode;
import buildcraft.api.v2.energy.MjAmount;
import buildcraft.api.v2.fluid.FluidAmount;
import buildcraft.api.v2.fluid.FluidMatcher;
import buildcraft.api.v2.fluid.FluidPort;
import buildcraft.api.v2.fluid.FluidVariant;
import buildcraft.api.v2.fluid.FluidVolume;
import buildcraft.api.v2.pipe.PipeView;
import buildcraft.factory.BCFactoryBlocks;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.tile.TilePipeHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FluidUtilityGameTests {
    private static final FluidVariant WATER = FluidVariant.of(Identifier.parse("minecraft:water"));
    private static final BlockPos PIPE = new BlockPos(4, 2, 4);
    private static final BlockPos OUTPUT = PIPE.east();

    private FluidUtilityGameTests() {
    }

    /** Flowing water alone does not pump; a source produces water without being consumed. */
    public static void waterPumpRequiresSourceWater(GameTestHelper helper) {
        BlockPos intake = PIPE.below();
        for (Direction side : new Direction[] {
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN
        }) {
            helper.setBlock(intake.relative(side), Blocks.STONE);
        }
        helper.setBlock(intake, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 4));
        helper.assertTrue(!helper.getBlockState(intake).getFluidState().isSource(),
            "flowing water fixture unexpectedly started as a source");
        helper.setBlock(OUTPUT, BCFactoryBlocks.TANK_BLOCK.get());
        PipeView pump = placePipe(helper, APUtilityPipes.WATER_PUMP);
        int rate = APConfiguration.get().waterPumpWaterPerTick;
        helper.assertTrue(rate > 0, "the GameTest configuration must enable the water pump");

        helper.runAfterDelay(25, () -> {
            assertOutput(helper, pump);
            helper.assertTrue(contents(tankPort(helper, OUTPUT, Direction.WEST)).isEmpty(),
                "the water pump collected flowing water");
            helper.setBlock(intake, Blocks.WATER);
        });
        helper.runAfterDelay(60, () -> {
            FluidVolume output = contents(tankPort(helper, OUTPUT, Direction.WEST));
            helper.assertTrue(!output.isEmpty() && output.requireVariant().equals(WATER),
                "still water beneath the pipe did not reach the tank");
            helper.assertTrue(output.amount().milliBuckets() <= 36L * rate,
                "the water pump exceeded its configured production rate");
            helper.assertTrue(helper.getBlockState(intake).is(Blocks.WATER)
                && helper.getBlockState(intake).getFluidState().isSource(),
                "the water pump consumed its source");
            // A tank beneath the intake is neither source water nor an allowed fluid connection.
            helper.setBlock(intake, BCFactoryBlocks.TANK_BLOCK.get());
        });
        long[] stoppedAmount = {0};
        helper.runAfterDelay(90, () -> {
            assertOutput(helper, pump);
            stoppedAmount[0] = contents(tankPort(helper, OUTPUT, Direction.WEST)).amount().milliBuckets();
            helper.assertTrue(stoppedAmount[0] > 0 && stoppedAmount[0] < 16_000,
                "the output tank must have room to prove the pump stopped");
            helper.assertTrue(contents(tankPort(helper, intake, Direction.UP)).isEmpty(),
                "water leaked through the intake into the lower tank");
        });
        helper.runAfterDelay(110, () -> {
            helper.assertValueEqual(contents(tankPort(helper, OUTPUT, Direction.WEST)).amount().milliBuckets(),
                stoppedAmount[0], "the water pump did not stop after the source was removed");
            helper.succeed();
        });
    }

    /** From two blocks away: no suction without MJ; then exactly 1 bucket drains and one empty returns. */
    public static void obsidianPipeDrainsAndReturnsBucket(GameTestHelper helper) {
        helper.setBlock(OUTPUT, BCFactoryBlocks.TANK_BLOCK.get());
        for (int x = 1; x <= 6; x++) helper.setBlock(new BlockPos(x, 1, 4), Blocks.STONE);
        PipeView pipe = placePipe(helper, APUtilityPipes.OBSIDIAN);
        ObsidianFluidComponent obsidian = pipe.component(APUtilityPipes.OBSIDIAN_COMPONENT)
            .map(ObsidianFluidComponent.class::cast).orElseThrow();

        ItemEntity full = drop(helper, PIPE.west(2), new ItemStack(Items.WATER_BUCKET));
        ItemEntity inert = drop(helper, PIPE.west(3), new ItemStack(Items.COBBLESTONE));
        MjAmount supplied = MjAmount.ofMicro(4L * MjAmount.MICRO_MJ_PER_MJ);

        helper.runAfterDelay(20, () -> {
            assertOutput(helper, pipe);
            helper.assertTrue(!full.isRemoved() && full.getItem().is(Items.WATER_BUCKET),
                "the distant filled bucket was collected without MJ");
            helper.assertTrue(contents(tankPort(helper, OUTPUT, Direction.WEST)).isEmpty(),
                "unpowered suction filled the output tank");
            helper.assertValueEqual(
                obsidian.powerPort().insert(supplied, OperationMode.EXECUTE).transferred(), supplied,
                "could not energize the real obsidian pipe");
        });
        helper.runAfterDelay(210, () -> {
            helper.assertTrue(full.isRemoved(), "the powered pipe did not collect the distant bucket");
            helper.assertTrue(!inert.isRemoved() && inert.getItem().is(Items.COBBLESTONE),
                "the pipe collected a non-fluid item");
            helper.assertValueEqual(obsidian.storedMj(), MjAmount.ofMicro(2L * MjAmount.MICRO_MJ_PER_MJ),
                "suction should spend exactly 2 MJ over two blocks, without an idle fee");
            helper.assertValueEqual(contents(tankPort(helper, OUTPUT, Direction.WEST)),
                FluidVolume.of(WATER, 1_000), "the tank must receive the entire bucket without fluid duplication");
            helper.assertTrue(obsidian.pendingFluid().isEmpty() && obsidian.pendingContainer().isEmpty(),
                "the pipe kept a duplicate fluid batch or container");
            AABB fixture = helper.absoluteAABB(new AABB(1, 0, 3, 7, 5, 6));
            var returned = helper.getLevel().getEntitiesOfClass(ItemEntity.class, fixture,
                item -> item.getItem().is(Items.BUCKET));
            helper.assertTrue(returned.size() == 1 && returned.get(0).getItem().getCount() == 1,
                "the drained container was not returned exactly once");
            full.discard();
            inert.discard();
            returned.forEach(ItemEntity::discard);
            helper.succeed();
        });
    }

    private static ItemEntity drop(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        Vec3 center = Vec3.atCenterOf(helper.absolutePos(pos));
        ItemEntity item = new ItemEntity(helper.getLevel(), center.x, center.y, center.z, stack);
        item.setNoGravity(true);
        item.setDeltaMovement(Vec3.ZERO);
        helper.assertTrue(helper.getLevel().addFreshEntity(item), "could not spawn fixture item");
        return item;
    }

    private static PipeView placePipe(GameTestHelper helper, String path) {
        var pipes = BuildCraftApi.service(BuildCraftServices.PIPES);
        Identifier id = Identifier.fromNamespaceAndPath("additionalpipes", path);
        helper.setBlock(PIPE, BCTransportBlocks.pipeHolder.get());
        helper.getBlockEntity(PIPE, TilePipeHolder.class).onPlacedBy(null, new ItemStack(pipes.createItem(id)));
        PipeView view = pipes.pipe(helper.getLevel(), helper.absolutePos(PIPE)).orElseThrow();
        helper.assertValueEqual(view.typeId(), id, "fixture did not place the requested APCE pipe");
        return view;
    }

    private static void assertOutput(GameTestHelper helper, PipeView pipe) {
        helper.assertValueEqual(pipe.connectedSides(), java.util.Set.of(helper.getTestRotation().rotate(Direction.EAST)),
            "fluid utility pipe must have only the side-tank output");
    }

    private static FluidPort tankPort(GameTestHelper helper, BlockPos pos, Direction side) {
        return BuildCraftApi.service(BuildCraftServices.PLATFORM).fluidTransfer().orElseThrow()
            .find(helper.getLevel(), helper.absolutePos(pos), helper.getTestRotation().rotate(side)).orElseThrow();
    }

    private static FluidVolume contents(FluidPort tank) {
        return tank.extract(FluidMatcher.any(), FluidAmount.of(16_000), OperationMode.SIMULATE).transferred();
    }
}
