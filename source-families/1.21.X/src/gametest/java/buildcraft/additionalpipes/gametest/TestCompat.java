package buildcraft.additionalpipes.gametest;

import buildcraft.transport.tile.TilePipeHolder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class TestCompat {
    private TestCompat() {}

    static Optional<Item> item(ResourceLocation id) { return BuiltInRegistries.ITEM.getOptional(id); }
    static Optional<MenuType<?>> menu(ResourceLocation id) { return BuiltInRegistries.MENU.getOptional(id); }

    static void restore(TilePipeHolder holder, ServerLevel level, CompoundTag data) {
        holder.loadWithComponents(data, level.registryAccess());
    }

    static <T extends BlockEntity> T blockEntity(GameTestHelper helper, BlockPos pos, Class<T> type) {
        var entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(type.isInstance(entity), "Expected " + type.getSimpleName() + " at " + pos);
        return type.cast(entity);
    }

    static AABB absoluteAabb(GameTestHelper helper, AABB area) {
        return new AABB(helper.absoluteVec(new Vec3(area.minX, area.minY, area.minZ)),
                        helper.absoluteVec(new Vec3(area.maxX, area.maxY, area.maxZ)));
    }
}
