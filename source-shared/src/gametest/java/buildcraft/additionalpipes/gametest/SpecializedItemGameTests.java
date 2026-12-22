package buildcraft.additionalpipes.gametest;

import buildcraft.additionalpipes.filter.SideFilterData;
import buildcraft.additionalpipes.pipes.APInsertionPipes;
import buildcraft.additionalpipes.pipes.APJeweledPipes;
import buildcraft.additionalpipes.pipes.APStoragePipes;
import buildcraft.additionalpipes.pipes.AdvancedWoodComponent;
import buildcraft.additionalpipes.pipes.ClosedPipeComponent;
import buildcraft.additionalpipes.pipes.JeweledPipeComponent;
import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftServices;
import buildcraft.api.v2.OperationMode;
import buildcraft.api.v2.content.BuildCraftContentIds;
import buildcraft.api.v2.energy.MjAmount;
import buildcraft.api.v2.pipe.ItemInjectionRequest;
import buildcraft.api.v2.pipe.ItemTransitData;
import buildcraft.api.v2.pipe.PipeService;
import buildcraft.api.v2.pipe.PipeView;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.tile.TilePipeHolder;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

public final class SpecializedItemGameTests {
    private static final BlockPos HUB = new BlockPos(4, 1, 4);
    private static final ItemTransitData TRANSIT = new ItemTransitData(Optional.empty(), 0.05);

    private SpecializedItemGameTests() {
    }

    /** Exact component filters beat unsorted fallback; the same item with different data takes the fallback. */
    public static void jeweledRoutesMatchingItems(GameTestHelper helper) {
        ChestBlockEntity input = chest(helper, HUB.west());
        ChestBlockEntity exact = chest(helper, HUB.east());
        ChestBlockEntity otherFilter = chest(helper, HUB.south());
        ChestBlockEntity unsorted = chest(helper, HUB.north());
        PipeView router = pipe(helper, HUB, ap(APJeweledPipes.JEWELED));
        JeweledPipeComponent filters = component(router, APJeweledPipes.COMPONENT, JeweledPipeComponent.class);
        int east = direction(helper, Direction.EAST).ordinal();
        int south = direction(helper, Direction.SOUTH).ordinal();
        int north = direction(helper, Direction.NORTH).ordinal();
        ItemStack named = new ItemStack(Items.APPLE, 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named APCE test apple"));
        filters.setItem(east, 0, named.copyWithCount(1));
        filters.setOptions(east, new SideFilterData.Options(false, true, false));
        filters.setItem(south, 0, new ItemStack(Items.CARROT));
        filters.setOptions(north, new SideFilterData.Options(false, false, true));

        helper.runAfterDelay(12, () -> send(helper, HUB, named));
        helper.runAfterDelay(25, () -> send(helper, HUB, new ItemStack(Items.APPLE, 2)));
        helper.runAfterDelay(38, () -> send(helper, HUB, new ItemStack(Items.CARROT, 4)));
        helper.runAfterDelay(160, () -> {
            count(helper, exact, named, 3, "the exact component match did not win over unsorted fallback");
            count(helper, unsorted, new ItemStack(Items.APPLE), 2, "plain apples did not use unsorted fallback");
            count(helper, otherFilter, new ItemStack(Items.CARROT), 4, "carrots did not use their own filter");
            helper.assertTrue(total(exact) == 3 && total(otherFilter) == 4 && total(unsorted) == 2 && total(input) == 0,
                "jeweled pipe leaked or duplicated cargo");
            assertNoDroppedItems(helper, Items.APPLE, Items.CARROT);
            helper.succeed();
        });
    }

    /** Powered extraction honors both filter modes and spends MJ only on extracted items. */
    public static void advancedWoodExtractsOnlyMatchingItems(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, HUB.west());
        ChestBlockEntity destination = chest(helper, HUB.east(2));
        ItemStack apples = new ItemStack(Items.APPLE, 4);
        ItemStack carrots = new ItemStack(Items.CARROT, 3);
        source.setItem(0, carrots);
        source.setItem(1, apples);
        PipeView extractor = pipe(helper, HUB, ap(APInsertionPipes.ADVANCED_WOOD));
        pipe(helper, HUB.east(), BuildCraftContentIds.Pipes.COBBLESTONE_ITEM);
        AdvancedWoodComponent filters = component(extractor, APInsertionPipes.ADVANCED_COMPONENT, AdvancedWoodComponent.class);
        filters.setFilterStack(0, new ItemStack(Items.APPLE));

        helper.runAfterDelay(30, () -> {
            helper.assertTrue(total(source) == 7 && total(destination) == 0, "unpowered advanced wood removed items");
            helper.assertTrue(filters.source() == direction(helper, Direction.WEST), "advanced wood did not select its source chest");
            var port = extractor.mjPort(direction(helper, Direction.NORTH)).orElseThrow();
            helper.assertTrue(port.insert(mj(10), OperationMode.EXECUTE).transferred().equals(mj(10)),
                "advanced wood did not accept 10 MJ");
        });
        helper.runAfterDelay(85, () -> {
            helper.assertTrue(total(source) == 3, "whitelist did not extract exactly four apples");
            count(helper, source, new ItemStack(Items.CARROT), 3, "whitelist removed unmatched carrots");
            helper.assertTrue(filters.storedEnergy() == 6, "extracting four items did not cost 4 MJ");
            // Process a new mixed inventory in blacklist mode; the freshly added apple must stay put.
            source.setItem(1, new ItemStack(Items.APPLE));
            filters.setExcluded(true);
        });
        helper.runAfterDelay(130, () -> {
            count(helper, source, new ItemStack(Items.APPLE), 1, "blacklist removed the forbidden apple");
            count(helper, source, new ItemStack(Items.CARROT), 0, "blacklist did not extract the allowed carrots");
            helper.assertTrue(total(source) == 1 && filters.storedEnergy() == 3,
                "extracting three items in blacklist mode did not cost 3 MJ");
            // The component injects at minimum transport speed; extraction is observable
            // before the packet passes the entire two-pipe test line.
            helper.succeedWhen(() -> {
                count(helper, destination, new ItemStack(Items.APPLE), 4, "four whitelisted apples were not delivered");
                count(helper, destination, new ItemStack(Items.CARROT), 3, "three blacklist-mode carrots were not delivered");
                helper.assertTrue(total(destination) == 7, "advanced wood duplicated cargo");
                assertNoDroppedItems(helper, Items.APPLE, Items.CARROT);
            });
        });
    }

    /** Gravity feed pulls cargo from the inventory above without receiving power. */
    public static void gravityFeedPullsFromAbove(GameTestHelper helper) {
        ChestBlockEntity upper = chest(helper, HUB.above());
        ChestBlockEntity output = chest(helper, HUB.east());
        upper.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        output.setItem(0, new ItemStack(Items.CARROT, 3));
        PipeView extractor = pipe(helper, HUB, ap(APStoragePipes.GRAVITY));

        helper.runAfterDelay(12, () -> helper.assertTrue(extractor.connectedSides().contains(Direction.UP)
                && extractor.connectedSides().contains(direction(helper, Direction.EAST)),
            "gravity feed did not connect to its source and output inventories"));

        helper.succeedWhen(() -> {
            helper.assertTrue(total(upper) == 0, "upper inventory was not drained without power");
            count(helper, output, new ItemStack(Items.IRON_INGOT), 2, "gravity feed did not deliver both ingots");
            count(helper, output, new ItemStack(Items.CARROT), 3, "gravity feed changed inventory cargo not above it");
            helper.assertTrue(total(output) == 5, "gravity feed duplicated cargo");
            assertNoDroppedItems(helper, Items.IRON_INGOT, Items.CARROT);
        });
    }

    /** At a dead end the pipe catches real in-flight items and exposes its overflow when a GUI slot is freed. */
    public static void closedPipeBuffersIncomingItems(GameTestHelper helper) {
        BlockPos line = HUB.west();
        ChestBlockEntity input = chest(helper, line.west());
        PipeView closed = pipe(helper, HUB, ap(APStoragePipes.CLOSED));
        pipe(helper, line, BuildCraftContentIds.Pipes.COBBLESTONE_ITEM);
        ClosedPipeComponent storage = component(closed, APStoragePipes.CLOSED_COMPONENT, ClosedPipeComponent.class);
        storage.setItem(0, new ItemStack(Items.APPLE, 62));
        for (int slot = 1; slot < ClosedPipeComponent.GUI_SLOT_COUNT; slot++) {
            storage.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }

        helper.runAfterDelay(12, () -> send(helper, line, new ItemStack(Items.APPLE, 6)));
        helper.runAfterDelay(160, () -> {
            expect(helper, storage.getItem(0), new ItemStack(Items.APPLE, 64), "the closed pipe did not merge incoming apples");
            expect(helper, storage.getItem(ClosedPipeComponent.GUI_SLOT_COUNT), new ItemStack(Items.APPLE, 4),
                "the remainder did not enter the closed pipe overflow");
            int slot = ClosedPipeComponent.GUI_SLOT_COUNT - 1;
            expect(helper, storage.removeItem(slot), new ItemStack(Items.COBBLESTONE, 64),
                "removing a normal slot did not return its contents");
            expect(helper, storage.getItem(slot), new ItemStack(Items.APPLE, 4),
                "freeing a slot did not reveal the overflow");
            helper.assertTrue(storage.getItem(ClosedPipeComponent.GUI_SLOT_COUNT).isEmpty(), "overflow contents were duplicated");
            helper.assertTrue(total(input) == 0, "closed pipe returned incoming cargo to its input");
            assertNoDroppedItems(helper, Items.APPLE, Items.COBBLESTONE);
            helper.succeed();
        });
    }

    private static MjAmount mj(long whole) {
        return MjAmount.ofMicro(whole * MjAmount.MICRO_MJ_PER_MJ);
    }

    private static Identifier ap(String name) {
        return Identifier.fromNamespaceAndPath("additionalpipes", name);
    }

    private static PipeService service() {
        return BuildCraftApi.service(BuildCraftServices.PIPES);
    }

    private static PipeView pipe(GameTestHelper helper, BlockPos pos, Identifier id) {
        helper.setBlock(pos, BCTransportBlocks.pipeHolder.get());
        helper.getBlockEntity(pos, TilePipeHolder.class).onPlacedBy(null, new ItemStack(service().createItem(id)));
        PipeView view = service().pipe(helper.getLevel(), helper.absolutePos(pos))
            .orElseThrow(() -> new IllegalStateException("missing pipe after placing " + id + " at " + pos));
        helper.assertTrue(view.typeId().equals(id), "expected pipe " + id + ", got " + view.typeId());
        return view;
    }

    private static <T> T component(PipeView pipe, Identifier id, Class<T> type) {
        return pipe.component(id).map(type::cast)
            .orElseThrow(() -> new IllegalStateException("missing component " + id + " on " + pipe.typeId()));
    }

    private static Direction direction(GameTestHelper helper, Direction relative) {
        return helper.getTestRotation().rotate(relative);
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.getBlockEntity(pos, ChestBlockEntity.class);
    }

    private static void send(GameTestHelper helper, BlockPos pos, ItemStack cargo) {
        var result = service().injectItem(helper.getLevel(), helper.absolutePos(pos),
            new ItemInjectionRequest(cargo.copy(), direction(helper, Direction.WEST), TRANSIT), OperationMode.EXECUTE);
        helper.assertTrue(result.transferredCount() == cargo.getCount(), "pipe did not accept " + cargo);
    }

    private static void count(GameTestHelper helper, ChestBlockEntity chest, ItemStack expected, int amount, String message) {
        int found = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, expected)) found += stack.getCount();
        }
        helper.assertTrue(found == amount, message + " (expected " + amount + " of " + expected.getHoverName().getString()
            + ", found " + found + ")");
    }

    private static void expect(GameTestHelper helper, ItemStack actual, ItemStack expected, String message) {
        helper.assertTrue(ItemStack.matches(actual, expected), message + " (expected " + expected + ", got " + actual + ")");
    }

    private static int total(ChestBlockEntity chest) {
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) count += chest.getItem(slot).getCount();
        return count;
    }

    private static void assertNoDroppedItems(GameTestHelper helper, Item... cargo) {
        var bounds = helper.absoluteAABB(new AABB(1, 0, 1, 8, 4, 8));
        // A GameTest world can create unrelated entities, e.g. falling gravel broken by its fixture.
        var cargoTypes = Set.of(cargo);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, bounds,
            entity -> cargoTypes.contains(entity.getItem().getItem()));
        helper.assertTrue(drops.isEmpty(), "a transport pipe dropped cargo onto the ground: " + drops.stream()
            .map(drop -> drop.getItem() + " at " + drop.position()).toList());
    }
}
