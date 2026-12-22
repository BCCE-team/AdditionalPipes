package buildcraft.additionalpipes.gametest;

import buildcraft.additionalpipes.pipes.APTeleportPipes;
import buildcraft.additionalpipes.pipes.TeleportPipeComponent;
import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftServices;
import buildcraft.api.v2.content.BuildCraftContentIds;
import buildcraft.api.v2.energy.MjAmount;
import buildcraft.api.v2.pipe.PipeView;
import buildcraft.core.BCCoreBlocks;
import buildcraft.energy.BCEnergyBlocks;
import buildcraft.energy.tile.TileDynamoMJ;
import buildcraft.energy.tile.TileEngineFE;
import buildcraft.lib.internal.enums.EnumEngineType;
import buildcraft.lib.internal.properties.BuildCraftProperties;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.pipe.flow.PipeFlowForgeEnergy;
import buildcraft.transport.pipe.flow.PipeFlowPower;
import buildcraft.transport.tile.TilePipeHolder;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public final class EnergyTeleportGameTests {
    private static final byte SEND = 1;
    private static final byte RECEIVE = 2;
    private static final BlockPos SOURCE = new BlockPos(2, 2, 2);
    private static final BlockPos TARGET = new BlockPos(7, 2, 2);
    private static final BlockPos DECOY = new BlockPos(7, 2, 6);
    private static final BlockPos TARGET_LOAD = TARGET.east();
    private static final BlockPos DECOY_LOAD = DECOY.east();

    private EnergyTeleportGameTests() {
    }

    public static void teleportMjPowersRemoteReceiver(GameTestHelper helper) {
        exercise(helper, EnergyKind.MJ);
    }

    public static void teleportFePowersRemoteReceiver(GameTestHelper helper) {
        exercise(helper, EnergyKind.FE);
    }

    private static void exercise(GameTestHelper helper, EnergyKind kind) {
        UUID owner = UUID.randomUUID();
        int firstFrequency = kind == EnergyKind.MJ ? 10_000 : 20_000;
        int frequency = ThreadLocalRandom.current().nextInt(firstFrequency, firstFrequency + 9_999);
        for (BlockPos pos : new BlockPos[] {SOURCE, TARGET, DECOY}) {
            placePipe(helper, pos.below(), kind.stub);
        }
        kind.placeLoad(helper, TARGET_LOAD);
        kind.placeLoad(helper, DECOY_LOAD);
        configure(helper, SOURCE, kind.path, owner, frequency, SEND);
        TeleportPipeComponent receiver = configure(helper, TARGET, kind.path, owner, frequency, SEND);
        configure(helper, DECOY, kind.path, owner, frequency + 1, RECEIVE);

        helper.runAfterDelay(12, () -> {
            Direction loadDirection = helper.getTestRotation().rotate(Direction.EAST);
            helper.assertTrue(view(helper, SOURCE).connectedSides().contains(Direction.DOWN),
                "source's buffer face is not connected");
            for (BlockPos pos : new BlockPos[] {TARGET, DECOY}) {
                helper.assertTrue(view(helper, pos).connectedSides().contains(Direction.DOWN),
                    "receiver has no connected ingress face");
                helper.assertTrue(view(helper, pos).connectedSides().contains(loadDirection),
                    "receiver cannot see its actual energy consumer");
            }
            // Precharge a native source buffer, as an upstream machine would. Do not call the
            // teleport transfer API or tick hooks; subsequent movement is driven by the server.
            kind.precharge(holder(helper, SOURCE), Direction.DOWN);
            helper.assertValueEqual(kind.buffer(view(helper, SOURCE), Direction.DOWN), kind.amount,
                "source pipe was not charged");
        });
        helper.runAfterDelay(60, () -> {
            helper.assertValueEqual(kind.buffer(view(helper, SOURCE), Direction.DOWN), kind.amount,
                "stored energy escaped without an eligible receiver");
            helper.assertValueEqual(kind.load(helper, TARGET_LOAD), 0L,
                "a send-only endpoint received energy");
            helper.assertValueEqual(kind.load(helper, DECOY_LOAD), 0L,
                "energy crossed to another frequency");
            receiver.setState(RECEIVE);
        });
        helper.runAfterDelay(130, () -> {
            helper.assertValueEqual(kind.load(helper, TARGET_LOAD), kind.amount,
                "remote unpowered converter did not receive exactly the injected energy");
            helper.assertValueEqual(kind.load(helper, DECOY_LOAD), 0L,
                "energy was duplicated or sent to another frequency");
            for (BlockPos pos : new BlockPos[] {SOURCE, TARGET, DECOY}) {
                PipeView pipe = view(helper, pos);
                PipeView stub = view(helper, pos.below());
                for (Direction side : Direction.values()) {
                    helper.assertValueEqual(kind.buffer(pipe, side), 0L, "stranded energy in a teleport pipe");
                    helper.assertValueEqual(kind.buffer(stub, side), 0L, "energy leaked into a stub pipe");
                }
            }
            for (BlockPos pos : new BlockPos[] {SOURCE, TARGET, DECOY}) {
                helper.setBlock(pos, Blocks.AIR);
            }
            helper.succeed();
        });
    }

    private static void placePipe(GameTestHelper helper, BlockPos pos, Identifier id) {
        helper.setBlock(pos, BCTransportBlocks.pipeHolder.get());
        var item = BuiltInRegistries.ITEM.getOptional(id)
            .orElseThrow(() -> new IllegalStateException("Missing registered pipe item " + id));
        holder(helper, pos).onPlacedBy(null, new ItemStack(item));
        helper.assertValueEqual(view(helper, pos).typeId(), id, "wrong fixture pipe at " + pos);
    }

    private static TilePipeHolder holder(GameTestHelper helper, BlockPos pos) {
        if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof TilePipeHolder holder) {
            return holder;
        }
        throw new IllegalStateException("Missing pipe holder at " + pos);
    }

    private static PipeView view(GameTestHelper helper, BlockPos pos) {
        return BuildCraftApi.service(BuildCraftServices.PIPES).pipe(helper.getLevel(), helper.absolutePos(pos))
            .orElseThrow(() -> new IllegalStateException("Missing live pipe at " + pos));
    }

    private static TeleportPipeComponent configure(GameTestHelper helper, BlockPos pos, String path,
                                                   UUID owner, int frequency, byte mode) {
        placePipe(helper, pos, APTeleportPipes.id(path));
        var endpoint = (TeleportPipeComponent) view(helper, pos).component(APTeleportPipes.COMPONENT_ID)
            .orElseThrow(() -> new IllegalStateException("Missing teleport component at " + pos));
        endpoint.setOwner(owner, "APCE GameTest");
        endpoint.setFrequency(frequency);
        endpoint.setState(mode);
        return endpoint;
    }

    private enum EnergyKind {
        MJ(APTeleportPipes.POWER, BuildCraftContentIds.Pipes.COBBLESTONE_POWER, 2 * MjAmount.MICRO_MJ_PER_MJ),
        FE(APTeleportPipes.FE, BuildCraftContentIds.Pipes.COBBLESTONE_FE, 80);

        private final String path;
        private final Identifier stub;
        private final long amount;

        EnergyKind(String path, Identifier stub, long amount) {
            this.path = path;
            this.stub = stub;
            this.amount = amount;
        }

        private void precharge(TilePipeHolder holder, Direction side) {
            var flow = holder.getPipe().getFlow();
            if (this == MJ && flow instanceof PipeFlowPower power) {
                power.getSection(side).internalNextPower = amount;
            } else if (this == FE && flow instanceof PipeFlowForgeEnergy power) {
                power.getSection(side).internalNextPower = Math.toIntExact(amount);
            } else {
                throw new IllegalStateException("Unexpected source flow " + flow.getClass());
            }
            holder.setChanged();
        }

        private long buffer(PipeView pipe, Direction side) {
            return this == MJ ? pipe.mjPort(side).orElseThrow().stored().microMj()
                : pipe.externalEnergyPort(side).orElseThrow().stored();
        }

        private void placeLoad(GameTestHelper helper, BlockPos pos) {
            if (this == MJ) {
                helper.setBlock(pos, BCEnergyBlocks.DYNAMO_MJ.get());
            } else {
                helper.setBlock(pos, BCCoreBlocks.ENGINE_BC8.get().defaultBlockState()
                    .setValue(BuildCraftProperties.ENGINE_TYPE, EnumEngineType.FE));
            }
        }

        private long load(GameTestHelper helper, BlockPos pos) {
            var tile = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
            if (this == MJ && tile instanceof TileDynamoMJ dynamo) {
                return dynamo.getMjStored();
            }
            if (this == FE && tile instanceof TileEngineFE engine) {
                return engine.getCurrentFe();
            }
            throw new IllegalStateException("Missing " + name() + " receiver at " + pos);
        }
    }
}
