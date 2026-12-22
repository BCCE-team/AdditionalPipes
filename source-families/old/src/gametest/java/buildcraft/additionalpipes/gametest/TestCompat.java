package buildcraft.additionalpipes.gametest;

import buildcraft.transport.tile.TilePipeHolder;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class TestCompat {
    private TestCompat() {}

    static Optional<Item> item(ResourceLocation id) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id);
    }

    static Optional<MenuType<?>> menu(ResourceLocation id) {
        return net.minecraft.core.registries.BuiltInRegistries.MENU.getOptional(id);
    }

    static void restore(TilePipeHolder holder, ServerLevel level, CompoundTag data) {
        holder.load(data);
    }

    static <T extends BlockEntity> T blockEntity(GameTestHelper helper, BlockPos pos, Class<T> type) {
        var entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        assertTrue(helper, type.isInstance(entity), "Expected " + type.getSimpleName() + " at " + pos);
        return type.cast(entity);
    }

    static AABB absoluteAabb(GameTestHelper helper, AABB area) {
        return new AABB(helper.absoluteVec(new Vec3(area.minX, area.minY, area.minZ)),
                        helper.absoluteVec(new Vec3(area.maxX, area.maxY, area.maxZ)));
    }

    static Direction rotate(GameTestHelper helper, Direction side) {
        var origin = helper.absolutePos(BlockPos.ZERO);
        var south = helper.absolutePos(BlockPos.ZERO.south()).subtract(origin);
        for (var rotation : Rotation.values()) {
            var axis = rotation.rotate(Direction.SOUTH);
            if (axis.getStepX() == south.getX() && axis.getStepZ() == south.getZ()) return rotation.rotate(side);
        }
        throw new IllegalStateException("Unrecognized GameTest structure rotation");
    }

    static void assertTrue(GameTestHelper helper, boolean ok, String message) {
        if (!ok) helper.fail(message);
    }

    static void assertValueEqual(GameTestHelper helper, Object actual, Object expected, String message) {
        if (!Objects.equals(actual, expected)) helper.fail(message + ": expected " + expected + ", got " + actual);
    }

    static ItemStack copyWithCount(ItemStack stack, int count) {
        var copy = stack.copy();
        copy.setCount(count);
        return copy;
    }

    static void assertItemEntityNotPresent(GameTestHelper helper, Item item) {
        var bounds = absoluteAabb(helper, new AABB(0, 0, 0, 16, 8, 16));
        assertTrue(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, bounds,
                entity -> entity.getItem().is(item)).isEmpty(), "Unexpected dropped " + item);
    }
}
