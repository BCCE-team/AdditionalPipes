package buildcraft.additionalpipes.pipes;

import buildcraft.api.v2.fluid.FluidVolume;
import buildcraft.lib.fluid.FuelApiBridge;
import net.minecraft.world.item.ItemStack;
import buildcraft.lib.fluid.FluidStack;
import buildcraft.lib.compat.neoforge263.fluids.FluidUtil;
import buildcraft.lib.compat.neoforge263.fluids.IFluidHandler;
import buildcraft.lib.compat.neoforge263.fluids.IFluidHandlerItem;

/** Fabric item-fluid bridge. BCCE handles Transfer API transactions and droplet-to-mB conversion. */
public final class APFluidContainers {
    public record Drained(FluidVolume fluid, ItemStack container) { }
    private APFluidContainers() { }

    public static Drained drainOne(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ItemStack unit = stack.copy();
        unit.setCount(1);
        IFluidHandlerItem handler = FluidUtil.getFluidHandler(unit).orElse(null);
        if (handler == null) return null;
        FluidStack sample = handler.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
        if (sample == null || sample.isEmpty() || sample.getAmount() <= 0) return null;
        FluidStack drained = handler.drain(sample.copy(), IFluidHandler.FluidAction.EXECUTE);
        if (drained == null || drained.isEmpty() || drained.getAmount() != sample.getAmount()
            || !FluidStack.isSameFluidSameComponents(drained, sample)) return null;
        FluidVolume volume = FuelApiBridge.volumeOf(drained);
        return volume.isEmpty() ? null : new Drained(volume, handler.getContainer().copy());
    }
}
