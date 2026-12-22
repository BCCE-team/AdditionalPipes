package buildcraft.additionalpipes.gametest;

import buildcraft.additionalpipes.pipes.APTeleportPipes;
import buildcraft.additionalpipes.pipes.TeleportPipeComponent;
import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftServices;
import buildcraft.api.v2.OperationMode;
import buildcraft.api.v2.content.BuildCraftContentIds;
import buildcraft.api.v2.fluid.FluidAmount;
import buildcraft.api.v2.fluid.FluidMatcher;
import buildcraft.api.v2.fluid.FluidPort;
import buildcraft.api.v2.fluid.FluidVariant;
import buildcraft.api.v2.fluid.FluidVolume;
import buildcraft.api.v2.pipe.ItemInjectionRequest;
import buildcraft.api.v2.pipe.ItemTransitData;
import buildcraft.api.v2.pipe.PipeService;
import buildcraft.api.v2.pipe.PipeView;
import buildcraft.factory.BCFactoryBlocks;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.tile.TilePipeHolder;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

public final class TeleportGameTests {
    private static final byte SEND = 1;
    private static final byte RECEIVE = 2;

    private TeleportGameTests() {
    }

    public static void teleportItemsDeliverOnlyToMatchingReceiver(GameTestHelper helper) {
        BlockPos inlet = new BlockPos(1, 1, 2);
        BlockPos sender = new BlockPos(2, 1, 2);
        BlockPos match = new BlockPos(7, 1, 2);
        BlockPos wrongMode = new BlockPos(7, 1, 4);
        BlockPos wrongOwner = new BlockPos(7, 1, 6);
        BlockPos wrongFrequency = new BlockPos(7, 1, 8);
        BlockPos localOutput = sender.east();
        BlockPos matchingOutput = match.east();
        BlockPos wrongModeOutput = wrongMode.east();
        BlockPos wrongOwnerOutput = wrongOwner.east();
        BlockPos wrongFrequencyOutput = wrongFrequency.east();
        UUID owner = UUID.randomUUID();
        int frequency = testFrequency();
        ItemStack first = cargo("APCE teleport / first delivery", 7);
        ItemStack fallback = cargo("APCE teleport / no matching receiver", 5);
        ItemStack second = cargo("APCE teleport / after retuning", 11);

        for (BlockPos output : new BlockPos[] {
            localOutput, matchingOutput, wrongModeOutput, wrongOwnerOutput, wrongFrequencyOutput
        }) {
            helper.setBlock(output, Blocks.CHEST);
        }
        helper.setBlock(inlet.west(), Blocks.CHEST);
        placePipe(helper, inlet, BuildCraftContentIds.Pipes.COBBLESTONE_ITEM);
        endpoint(helper, sender, APTeleportPipes.ITEMS, frequency, SEND, owner);
        TeleportPipeComponent matched = endpoint(helper, match, APTeleportPipes.ITEMS, frequency, RECEIVE, owner);
        endpoint(helper, wrongMode, APTeleportPipes.ITEMS, frequency, SEND, owner);
        endpoint(helper, wrongOwner, APTeleportPipes.ITEMS, frequency, RECEIVE, UUID.randomUUID());
        TeleportPipeComponent retuned = endpoint(
            helper, wrongFrequency, APTeleportPipes.ITEMS, frequency + 1, RECEIVE, owner);

        helper.runAfterDelay(12, () -> {
            assertConnected(helper, inlet, Direction.WEST);
            assertConnected(helper, inlet, Direction.EAST);
            assertConnected(helper, sender, Direction.EAST);
            for (BlockPos remote : new BlockPos[] {match, wrongMode, wrongOwner, wrongFrequency}) {
                assertConnected(helper, remote, Direction.EAST);
            }
            inject(helper, inlet, first);
        });
        helper.runAfterDelay(72, () -> {
            assertCargo(helper, matchingOutput, first);
            helper.assertContainerEmpty(localOutput);
            helper.assertContainerEmpty(wrongModeOutput);
            helper.assertContainerEmpty(wrongOwnerOutput);
            helper.assertContainerEmpty(wrongFrequencyOutput);
            helper.assertItemEntityNotPresent(Items.COPPER_INGOT);

            matched.setState(SEND);
            inject(helper, inlet, fallback);
        });
        helper.runAfterDelay(132, () -> {
            assertCargo(helper, localOutput, fallback);
            assertCargo(helper, matchingOutput, first);
            helper.assertContainerEmpty(wrongModeOutput);
            helper.assertContainerEmpty(wrongOwnerOutput);
            helper.assertContainerEmpty(wrongFrequencyOutput);

            // The original receiver is removed; the same channel must find a newly retuned receiver.
            helper.setBlock(match, Blocks.AIR);
            retuned.setFrequency(frequency);
            inject(helper, inlet, second);
        });
        helper.runAfterDelay(192, () -> {
            assertCargo(helper, matchingOutput, first);
            assertCargo(helper, wrongFrequencyOutput, second);
            assertCargo(helper, localOutput, fallback);
            helper.assertContainerEmpty(wrongModeOutput);
            helper.assertContainerEmpty(wrongOwnerOutput);
            helper.assertItemEntityNotPresent(Items.COPPER_INGOT);
            removePipes(helper, inlet, sender, wrongMode, wrongOwner, wrongFrequency);
            helper.succeed();
        });
    }

    public static void teleportFluidsReachRemoteTank(GameTestHelper helper) {
        BlockPos sender = new BlockPos(2, 1, 2);
        BlockPos receiver = new BlockPos(7, 1, 2);
        BlockPos wrongFrequency = new BlockPos(7, 1, 5);
        BlockPos blockedTankPos = sender.east();
        BlockPos outputTankPos = receiver.east();
        BlockPos wrongTankPos = wrongFrequency.east();
        int frequency = testFrequency();
        UUID owner = UUID.randomUUID();
        FluidVolume blocker = FluidVolume.of(FluidVariant.of(Identifier.parse("minecraft:lava")), 1_000);
        FluidVolume water = FluidVolume.of(FluidVariant.of(Identifier.parse("minecraft:water")), 80);

        for (BlockPos pos : new BlockPos[] {blockedTankPos, outputTankPos, wrongTankPos}) {
            helper.setBlock(pos, BCFactoryBlocks.TANK_BLOCK.get());
        }
        endpoint(helper, sender, APTeleportPipes.FLUIDS, frequency, SEND, owner);
        endpoint(helper, receiver, APTeleportPipes.FLUIDS, frequency, RECEIVE, owner);
        endpoint(helper, wrongFrequency, APTeleportPipes.FLUIDS, frequency + 1, RECEIVE, owner);

        helper.runAfterDelay(12, () -> {
            assertConnected(helper, sender, Direction.EAST);
            assertConnected(helper, receiver, Direction.EAST);
            assertConnected(helper, wrongFrequency, Direction.EAST);
            // Give the sender a real connection that cannot consume water locally.
            helper.assertValueEqual(
                tankPort(helper, blockedTankPos).insert(blocker, OperationMode.EXECUTE).transferred(),
                blocker, "could not seed the source-side tank with lava");
            FluidPort inlet = view(helper, sender).fluidPort(rotate(helper, Direction.WEST)).orElseThrow();
            helper.assertValueEqual(inlet.insert(water, OperationMode.EXECUTE).transferred(),
                water, "teleport inlet rejected the water batch");
        });
        helper.runAfterDelay(170, () -> {
            helper.assertValueEqual(contents(tankPort(helper, outputTankPos)), water,
                "remote tank did not receive exactly the injected water");
            helper.assertValueEqual(contents(tankPort(helper, blockedTankPos)), blocker,
                "water mixed with or displaced lava in the source-side tank");
            helper.assertTrue(contents(tankPort(helper, wrongTankPos)).isEmpty(),
                "water crossed into a different frequency");
            removePipes(helper, sender, receiver, wrongFrequency);
            helper.succeed();
        });
    }

    private static int testFrequency() {
        // Per-test owner UUIDs also isolate concurrent tests when random frequencies happen to collide.
        return ThreadLocalRandom.current().nextInt(100_000, 999_999);
    }

    private static Direction rotate(GameTestHelper helper, Direction side) {
        return helper.getTestRotation().rotate(side);
    }

    private static ItemStack cargo(String name, int count) {
        ItemStack stack = new ItemStack(Items.COPPER_INGOT, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static PipeService pipes() {
        return BuildCraftApi.service(BuildCraftServices.PIPES);
    }

    private static PipeView view(GameTestHelper helper, BlockPos pos) {
        return pipes().pipe(helper.getLevel(), helper.absolutePos(pos))
            .orElseThrow(() -> new IllegalStateException("Missing BuildCraft pipe at " + pos));
    }

    private static void placePipe(GameTestHelper helper, BlockPos pos, Identifier id) {
        helper.setBlock(pos, BCTransportBlocks.pipeHolder.get());
        if (!(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof TilePipeHolder holder)) {
            throw new IllegalStateException("Missing BuildCraft pipe holder at " + pos);
        }
        var item = BuiltInRegistries.ITEM.getOptional(id)
            .orElseThrow(() -> new IllegalStateException("Missing registered pipe item " + id));
        holder.onPlacedBy(null, new ItemStack(item));
        helper.assertValueEqual(view(helper, pos).typeId(), id, "installed wrong pipe at " + pos);
    }

    private static TeleportPipeComponent endpoint(GameTestHelper helper, BlockPos pos, String path,
                                                  int frequency, byte mode, UUID owner) {
        placePipe(helper, pos, APTeleportPipes.id(path));
        var endpoint = (TeleportPipeComponent) view(helper, pos).component(APTeleportPipes.COMPONENT_ID)
            .orElseThrow(() -> new IllegalStateException("Missing teleport component at " + pos));
        endpoint.setOwner(owner, "APCE GameTest");
        endpoint.setFrequency(frequency);
        endpoint.setState(mode);
        return endpoint;
    }

    private static void assertConnected(GameTestHelper helper, BlockPos pos, Direction side) {
        helper.assertTrue(view(helper, pos).connectedSides().contains(rotate(helper, side)),
            "pipe at " + pos + " did not connect on its " + side + " side");
    }

    private static void inject(GameTestHelper helper, BlockPos inlet, ItemStack cargo) {
        var transit = new ItemTransitData(Optional.empty(), 0.075);
        var request = new ItemInjectionRequest(cargo, rotate(helper, Direction.WEST), transit);
        helper.assertValueEqual(pipes().injectItem(helper.getLevel(), helper.absolutePos(inlet), request,
            OperationMode.EXECUTE).transferredCount(), cargo.getCount(), "inlet rejected the item batch");
    }

    private static void assertCargo(GameTestHelper helper, BlockPos pos, ItemStack expected) {
        if (!(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof ChestBlockEntity chest)) {
            throw new IllegalStateException("Missing fixture chest at " + pos);
        }
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); ++slot) {
            ItemStack actual = chest.getItem(slot);
            if (!actual.isEmpty()) {
                helper.assertTrue(ItemStack.isSameItemSameComponents(expected, actual),
                    "wrong item or lost item components at " + pos);
                count += actual.getCount();
            }
        }
        helper.assertValueEqual(count, expected.getCount(), "wrong item quantity at " + pos);
    }

    private static FluidPort tankPort(GameTestHelper helper, BlockPos pos) {
        return BuildCraftApi.service(BuildCraftServices.PLATFORM).fluidTransfer().orElseThrow()
            .find(helper.getLevel(), helper.absolutePos(pos), rotate(helper, Direction.WEST))
            .orElseThrow(() -> new IllegalStateException("Missing fluid access to tank at " + pos));
    }

    private static FluidVolume contents(FluidPort tank) {
        return tank.extract(FluidMatcher.any(), FluidAmount.of(16_000), OperationMode.SIMULATE).transferred();
    }

    private static void removePipes(GameTestHelper helper, BlockPos... positions) {
        for (BlockPos pos : positions) {
            helper.setBlock(pos, Blocks.AIR);
        }
    }
}
