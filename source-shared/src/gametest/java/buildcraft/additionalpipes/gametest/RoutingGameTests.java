package buildcraft.additionalpipes.gametest;

import buildcraft.additionalpipes.pipes.APAdditionPipes;
import buildcraft.additionalpipes.pipes.APInsertionPipes;
import buildcraft.additionalpipes.pipes.APSwitchPipes;
import buildcraft.additionalpipes.pipes.APUtilityPipes;
import buildcraft.additionalpipes.pipes.DistributionComponent;
import buildcraft.additionalpipes.pipes.PriorityInsertionComponent;
import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftServices;
import buildcraft.api.v2.OperationMode;
import buildcraft.api.v2.content.BuildCraftContentIds;
import buildcraft.api.v2.pipe.ItemInjectionRequest;
import buildcraft.api.v2.pipe.ItemTransitData;
import buildcraft.api.v2.pipe.PipeService;
import buildcraft.api.v2.pipe.PipeView;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.tile.TilePipeHolder;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

public final class RoutingGameTests {
    private static final BlockPos ROUTER = new BlockPos(3, 1, 3);
    private static final ItemTransitData TEST_TRANSIT = new ItemTransitData(Optional.empty(), 0.05);

    private RoutingGameTests() {
    }

    /** The quota counts items, not packets; a connected face at zero gets no cargo. */
    public static void distributionHonorsQuotas(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, ROUTER.west());
        ChestBlockEntity upper = chest(helper, ROUTER.above());
        ChestBlockEntity south = chest(helper, ROUTER.south());
        ChestBlockEntity disabled = chest(helper, ROUTER.east());
        PipeView router = pipe(helper, ROUTER, ap(APUtilityPipes.DISTRIBUTION));
        DistributionComponent distribution = router.component(APUtilityPipes.DISTRIBUTION_COMPONENT)
            .map(DistributionComponent.class::cast).orElseThrow();

        for (Direction side : Direction.values()) {
            int quota = side == Direction.UP ? 3 : side == direction(helper, Direction.SOUTH) ? 2 : 0;
            distribution.setQuota(side.ordinal(), quota);
        }

        helper.runAfterDelay(12, () -> {
            assertConnections(helper, router, Direction.WEST, Direction.UP, Direction.SOUTH, Direction.EAST);
            send(helper, ROUTER, Items.APPLE, 2);
        });
        // Distinct cargo shows which output each packet used, rather than only testing totals.
        helper.runAfterDelay(20, () -> send(helper, ROUTER, Items.CARROT, 1));
        helper.runAfterDelay(28, () -> send(helper, ROUTER, Items.POTATO, 2));
        helper.runAfterDelay(36, () -> send(helper, ROUTER, Items.BEETROOT, 1));

        helper.runAfterDelay(170, () -> {
            expectCount(helper, upper, Items.APPLE, 2, "first packet follows the UP quota");
            expectCount(helper, upper, Items.CARROT, 1, "second packet completes the UP quota of three items");
            expectCount(helper, south, Items.POTATO, 2, "third packet completes the SOUTH quota of two items");
            expectCount(helper, upper, Items.BEETROOT, 1, "the quota cycle wraps back to UP");
            helper.assertTrue(total(upper) == 4 && total(south) == 2, "distribution spread or duplicated cargo");
            helper.assertTrue(total(disabled) == 0, "a zero-quota face received cargo");
            helper.assertTrue(total(source) == 0, "distribution sent cargo back to its input");
            assertNoDroppedItems(helper, Items.APPLE, Items.CARROT, Items.POTATO, Items.BEETROOT);
            helper.succeed();
        });
    }

    /** A redstone signal closes both ends of a live switch and removes the injection path. */
    public static void switchStopsAndResumesItems(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, ROUTER.west());
        ChestBlockEntity destination = chest(helper, ROUTER.east());
        PipeView router = pipe(helper, ROUTER, ap(APSwitchPipes.ITEM));
        BlockPos signal = ROUTER.north();

        helper.runAfterDelay(12, () -> {
            assertConnections(helper, router, Direction.WEST, Direction.EAST);
            send(helper, ROUTER, Items.APPLE, 3);
        });
        helper.runAfterDelay(90, () -> {
            expectCount(helper, destination, Items.APPLE, 3, "the unpowered switch forwards items");
            helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(105, () -> {
            helper.assertTrue(helper.getLevel().hasNeighborSignal(helper.absolutePos(ROUTER)),
                "redstone block did not power the switch");
            assertConnections(helper, router);
            int accepted = inject(helper, ROUTER, Items.CARROT, 5);
            helper.assertTrue(accepted == 0, "the powered switch accepted " + accepted + " items");
        });
        helper.runAfterDelay(155, () -> {
            helper.assertTrue(total(destination) == 3, "cargo passed while the switch was powered");
            helper.setBlock(signal, Blocks.AIR);
        });
        helper.runAfterDelay(170, () -> {
            assertConnections(helper, router, Direction.WEST, Direction.EAST);
            send(helper, ROUTER, Items.CARROT, 5);
        });
        helper.runAfterDelay(250, () -> {
            expectCount(helper, destination, Items.CARROT, 5, "the unpowered switch resumed transport");
            helper.assertTrue(total(destination) == 8, "switch dropped or duplicated deliveries");
            helper.assertTrue(total(source) == 0, "switch bounced cargo into its input");
            assertNoDroppedItems(helper, Items.APPLE, Items.CARROT);
            helper.succeed();
        });
    }

    /** Once the favored chest becomes full, a later packet goes to the lower priority chest. */
    public static void priorityFallsBackWhenFull(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, ROUTER.west());
        ChestBlockEntity favored = chest(helper, ROUTER.east());
        ChestBlockEntity fallback = chest(helper, ROUTER.south());
        ChestBlockEntity disabled = chest(helper, ROUTER.north());
        favored.setItem(0, new ItemStack(Items.APPLE, 62));
        for (int slot = 1; slot < favored.getContainerSize(); slot++) {
            favored.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }

        PipeView router = pipe(helper, ROUTER, ap(APInsertionPipes.PRIORITY));
        PriorityInsertionComponent priority = router.component(APInsertionPipes.PRIORITY_COMPONENT)
            .map(PriorityInsertionComponent.class::cast).orElseThrow();
        priority.setPriority(direction(helper, Direction.EAST).ordinal(), 6);
        priority.setPriority(direction(helper, Direction.SOUTH).ordinal(), 2);
        priority.setPriority(direction(helper, Direction.NORTH).ordinal(), 0);

        helper.runAfterDelay(12, () -> {
            assertConnections(helper, router, Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH);
            send(helper, ROUTER, Items.APPLE, 2);
        });
        helper.runAfterDelay(90, () -> {
            expectCount(helper, favored, Items.APPLE, 64, "highest priority fills its last two items of capacity");
            helper.assertTrue(total(fallback) == 0, "the fallback received cargo while higher priority had room");
            send(helper, ROUTER, Items.COAL, 5);
        });
        helper.runAfterDelay(170, () -> {
            expectCount(helper, favored, Items.APPLE, 64, "full highest-priority chest remains unchanged");
            expectCount(helper, fallback, Items.COAL, 5, "a full output falls back to the next priority");
            helper.assertTrue(total(fallback) == 5 && total(disabled) == 0 && total(source) == 0,
                "priority leaked cargo to a nonselected inventory");
            assertNoDroppedItems(helper, Items.APPLE, Items.COAL);
            helper.succeed();
        });
    }

    /** Addition inserts only into inventories that accept the cargo and already contain it. */
    public static void additionPrefersMatchingInventory(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, ROUTER.west());
        ChestBlockEntity matching = chest(helper, ROUTER.east());
        ChestBlockEntity unmatched = chest(helper, ROUTER.north());
        ChestBlockEntity downstream = chest(helper, ROUTER.south(2));
        matching.setItem(0, new ItemStack(Items.APPLE, 2));
        unmatched.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        PipeView router = pipe(helper, ROUTER, ap(APAdditionPipes.ADDITION));
        PipeView onward = pipe(helper, ROUTER.south(), BuildCraftContentIds.Pipes.COBBLESTONE_ITEM);

        helper.runAfterDelay(12, () -> {
            assertConnections(helper, router, Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH);
            assertConnections(helper, onward, Direction.NORTH, Direction.SOUTH);
            send(helper, ROUTER, Items.APPLE, 3);
        });
        helper.runAfterDelay(95, () -> {
            expectCount(helper, matching, Items.APPLE, 5, "matching stack is preferred over empty slots or a neighboring pipe");
            helper.assertTrue(total(downstream) == 0, "matching cargo bypassed its preferred chest");
            send(helper, ROUTER, Items.CARROT, 4);
        });
        helper.runAfterDelay(220, () -> {
            expectCount(helper, downstream, Items.CARROT, 4, "unmatched cargo continues through a physical pipe");
            helper.assertTrue(total(downstream) == 4 && total(unmatched) == 1
                && total(matching) == 5 && total(source) == 0, "addition leaked or duplicated cargo");
            assertNoDroppedItems(helper, Items.APPLE, Items.CARROT);
            helper.succeed();
        });
    }

    private static Identifier ap(String name) {
        return Identifier.fromNamespaceAndPath("additionalpipes", name);
    }

    private static PipeService service() {
        return BuildCraftApi.service(BuildCraftServices.PIPES);
    }

    private static PipeView pipe(GameTestHelper helper, BlockPos pos, Identifier id) {
        helper.setBlock(pos, BCTransportBlocks.pipeHolder.get());
        TilePipeHolder holder = helper.getBlockEntity(pos, TilePipeHolder.class);
        holder.onPlacedBy(null, new ItemStack(service().createItem(id)));
        PipeView pipe = service().pipe(helper.getLevel(), helper.absolutePos(pos))
            .orElseThrow(() -> new IllegalStateException("missing pipe after placing " + id + " at " + pos));
        helper.assertTrue(id.equals(pipe.typeId()), "expected pipe " + id + ", got " + pipe.typeId());
        return pipe;
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.getBlockEntity(pos, ChestBlockEntity.class);
    }

    private static Direction direction(GameTestHelper helper, Direction relative) {
        return helper.getTestRotation().rotate(relative);
    }

    private static void assertConnections(GameTestHelper helper, PipeView pipe, Direction... relative) {
        Set<Direction> expected = EnumSet.noneOf(Direction.class);
        for (Direction side : relative) expected.add(direction(helper, side));
        Set<Direction> actual = pipe.connectedSides();
        helper.assertTrue(actual.equals(expected), pipe.typeId() + " connections: expected " + expected + ", got " + actual);
    }

    private static int inject(GameTestHelper helper, BlockPos pos, Item item, int count) {
        return service().injectItem(helper.getLevel(), helper.absolutePos(pos),
            new ItemInjectionRequest(new ItemStack(item, count), direction(helper, Direction.WEST), TEST_TRANSIT),
            OperationMode.EXECUTE).transferredCount();
    }

    private static void send(GameTestHelper helper, BlockPos pos, Item item, int count) {
        int accepted = inject(helper, pos, item, count);
        helper.assertTrue(accepted == count, "transport accepted " + accepted + " of " + count + " " + item);
    }

    private static void expectCount(GameTestHelper helper, ChestBlockEntity chest, Item item, int expected, String message) {
        int actual = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.is(item)) actual += stack.getCount();
        }
        helper.assertTrue(actual == expected, message + " (expected " + expected + " " + item + ", got " + actual + ")");
    }

    private static int total(ChestBlockEntity chest) {
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) count += chest.getItem(slot).getCount();
        return count;
    }

    private static void assertNoDroppedItems(GameTestHelper helper, Item... cargo) {
        AABB fixture = helper.absoluteAABB(new AABB(1, 0, 1, 6, 3, 6));
        // A GameTest world can create unrelated entities, e.g. falling gravel broken by its fixture.
        var cargoTypes = Set.of(cargo);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, fixture,
            entity -> cargoTypes.contains(entity.getItem().getItem()));
        helper.assertTrue(drops.isEmpty(), "a transport pipe dropped cargo onto the ground: " + drops.stream()
            .map(drop -> drop.getItem() + " at " + drop.position()).toList());
    }
}
