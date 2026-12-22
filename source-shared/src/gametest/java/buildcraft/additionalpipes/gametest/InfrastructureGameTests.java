package buildcraft.additionalpipes.gametest;

import buildcraft.additionalpipes.chunkloader.ChunkCoordinates;
import buildcraft.additionalpipes.chunkloader.ChunkLoadingService;
import buildcraft.additionalpipes.content.APContent;
import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftRegistries;
import buildcraft.api.v2.BuildCraftServices;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.tile.TilePipeHolder;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.util.ProblemReporter;

/** Production registries, native block-entity persistence and AP-owned server tickets. */
public final class InfrastructureGameTests {
    private static final String MOD_ID = "additionalpipes";

    private InfrastructureGameTests() {}

    public static void registriesAndRecipesMatchShippedPipes(GameTestHelper helper) {
        require(APContent.BLOCKS.size() == 17, "Expected 17 shipped APCE pipe definitions");
        var types = BuildCraftApi.registry(BuildCraftRegistries.PIPE_TYPES);
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (var definition : APContent.BLOCKS) {
            var id = id(definition.id());
            require(types.get(id) != null, "Missing BCCE pipe type " + id);
            require(BuiltInRegistries.ITEM.getOptional(id).isPresent(), "Missing pipe item " + id);
            String recipe = definition.id().equals("pipe_items_teleport") ? "assembly/" + definition.id() : definition.id();
            require(recipes.byKey(ResourceKey.create(Registries.RECIPE, id(recipe))).isPresent(), "Missing loaded recipe " + recipe);
        }
        for (String menu : new String[] {"advanced_wood", "closed_pipe", "jeweled"}) {
            require(BuiltInRegistries.MENU.getOptional(id(menu)).isPresent(), "Missing menu " + menu);
        }
        helper.succeed();
    }

    public static void everyPipePlacesAndRoundTrips(GameTestHelper helper) {
        var world = helper.getLevel();
        var pipes = BuildCraftApi.service(BuildCraftServices.PIPES);
        for (int i = 0; i < APContent.BLOCKS.size(); i++) {
            var id = id(APContent.BLOCKS.get(i).id());
            var item = BuiltInRegistries.ITEM.getOptional(id).orElseThrow(() -> new AssertionError("Missing item " + id));
            // Space fixtures apart so adjacent types cannot form a live network.
            var pos = new BlockPos(1 + 2 * (i % 7), 1, 1 + 2 * (i / 7));
            var absolute = helper.absolutePos(pos);
            helper.setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState());
            var original = holder(helper, pos);
            original.onPlacedBy(null, new ItemStack(item));
            var placed = pipes.pipe(world, absolute).orElseThrow(() -> new AssertionError("Pipe not placed: " + id));
            require(placed.typeId().equals(id), "Wrong placed pipe type: " + id);
            var expectedComponents = placed.components().stream().map(component -> component.typeId()).collect(java.util.stream.Collectors.toUnmodifiableSet());
            require(!expectedComponents.isEmpty(), "Missing native pipe components: " + id);

            var data = original.saveWithoutMetadata(world.registryAccess());
            helper.setBlock(pos, Blocks.AIR.defaultBlockState());
            helper.setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState());
            var restoredHolder = holder(helper, pos);
            require(restoredHolder != original, "Restoration must use a fresh block entity");
            restoredHolder.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), data));
            var restored = pipes.pipe(world, absolute).orElseThrow(() -> new AssertionError("Pipe lost on read: " + id));
            require(restored.typeId().equals(id), "Wrong restored pipe type: " + id);
            require(restored.components().stream().map(component -> component.typeId()).collect(java.util.stream.Collectors.toUnmodifiableSet()).equals(expectedComponents), "Pipe components lost on read: " + id);
        }
        helper.succeed();
    }

    public static void chunkTicketOwnershipIsReferenceCounted(GameTestHelper helper) {
        var level = helper.getLevel();
        // Both logical owners are in the same chunk regardless of the structure rotation.
        var start = helper.absolutePos(new BlockPos(1, 1, 1));
        int x = (start.getX() >> 4) * 16;
        int z = (start.getZ() >> 4) * 16;
        var first = new BlockPos(x + 2, start.getY(), z + 2);
        var second = new BlockPos(x + 3, start.getY(), z + 3);
        var centre = new ChunkCoordinates(x >> 4, z >> 4);
        var service = new ChunkLoadingService();
        try {
            service.update(level, first, 1);
            require(service.allForcedIn(level).size() == 9, "Radius 1 must cover nine chunks");
            service.update(level, second, 0);
            service.update(level, second, 0);
            require(service.allForcedIn(level).size() == 9, "Repeated updates duplicated AP tracking");
            service.release(level, first);
            require(service.allForcedIn(level).equals(Set.of(centre)), "First release removed another owner's chunk");
            service.release(level, second);
            require(service.allForcedIn(level).isEmpty(), "Final release leaked AP chunk tracking");
        } finally {
            service.releaseAll();
        }
        helper.succeed();
    }

    private static TilePipeHolder holder(GameTestHelper helper, BlockPos pos) {
        if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof TilePipeHolder result) return result;
        throw new AssertionError("Missing real BCCE holder at " + pos);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
