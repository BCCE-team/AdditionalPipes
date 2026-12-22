package buildcraft.additionalpipes.platform;

import buildcraft.additionalpipes.AdditionalPipes;
import buildcraft.additionalpipes.content.APContent;
import buildcraft.additionalpipes.pipes.*;
import buildcraft.lib.compat.minecraft.registry.BCRegistrationScope;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import buildcraft.lib.platform.registry.PlatformMenus;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Ensure BCCE transport is bootstrapped, then register before vanilla freezes registries. */
public final class APContentRegistry {
    private static MenuType<AdvancedWoodMenu> advancedWood;
    private static MenuType<ClosedPipeMenu> closedPipe;
    private static MenuType<JeweledMenu> jeweled;
    public static final Supplier<MenuType<AdvancedWoodMenu>> ADVANCED_WOOD_MENU = () -> advancedWood;
    public static final Supplier<MenuType<ClosedPipeMenu>> CLOSED_PIPE_MENU = () -> closedPipe;
    public static final Supplier<MenuType<JeweledMenu>> JEWELED_MENU = () -> jeweled;
    private static final Map<String, Item> ALL_ITEMS = new LinkedHashMap<>();
    private static boolean registered;
    private APContentRegistry() { }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(AdditionalPipes.MOD_ID, path); }

    public static synchronized void register() {
        if (registered) return;
        FabricBCCERegistration.ensureTransportReady();
        AdditionalPipes.ensurePipeTypesRegistered();
        for (APContent.Definition definition : APContent.BLOCKS) {
            String id = definition.id();
            if (!(APSwitchPipes.isSwitch(id) || APTeleportPipes.isTeleport(id) || APInsertionPipes.isInsertion(id)
                || APStoragePipes.isStorage(id) || APUtilityPipes.isUtility(id) || APJeweledPipes.isJeweled(id)
                || APAdditionPipes.isAddition(id))) throw new IllegalStateException("Unregistered AP pipe " + id);
            ResourceLocation key = id(id);
            Item item = BCRegistrationScope.item(ResourceKey.create(Registries.ITEM, key),
                () -> AdditionalPipes.createPipeItem(id));
            ALL_ITEMS.put(id, Registry.register(BuiltInRegistries.ITEM, key, item));
        }
        advancedWood = Registry.register(BuiltInRegistries.MENU, id("advanced_wood"),
            PlatformMenus.create((id, inventory, payload) -> new AdvancedWoodMenu(id, inventory)));
        closedPipe = Registry.register(BuiltInRegistries.MENU, id("closed_pipe"),
            PlatformMenus.create((id, inventory, payload) -> new ClosedPipeMenu(id, inventory)));
        jeweled = Registry.register(BuiltInRegistries.MENU, id("jeweled"),
            PlatformMenus.create((id, inventory, payload) -> new JeweledMenu(id, inventory)));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("additional_pipes"), FabricItemGroup.builder()
            .title(Component.translatable("itemGroup.additionalpipes"))
            .icon(() -> new ItemStack(ALL_ITEMS.get("pipe_items_teleport")))
            .displayItems((parameters, output) -> ALL_ITEMS.values().forEach(output::accept))
            .build());
        registered = true;
    }
}
