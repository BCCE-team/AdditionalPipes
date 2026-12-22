package buildcraft.additionalpipes.platform;

import buildcraft.additionalpipes.AdditionalPipes;
import buildcraft.additionalpipes.client.AdvancedWoodScreen;
import buildcraft.additionalpipes.client.ClosedPipeScreen;
import buildcraft.additionalpipes.client.JeweledScreen;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** NeoForge 26.4+ menu screens are entries in a writable client registry. */
@EventBusSubscriber(modid = AdditionalPipes.MOD_ID, value = Dist.CLIENT)
public final class APAdvancedWoodScreens {
    private APAdvancedWoodScreens() { }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (!event.getRegistryKey().equals(ClientRegistries.MENU_SCREEN)) return;
        register(event, APContentRegistry.ADVANCED_WOOD_MENU.get(), AdvancedWoodScreen::new);
        register(event, APContentRegistry.CLOSED_PIPE_MENU.get(), ClosedPipeScreen::new);
        register(event, APContentRegistry.JEWELED_MENU.get(), JeweledScreen::new);
    }

    private static <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>>
            void register(RegisterEvent event, MenuType<M> type, MenuScreens.ScreenConstructor<M, S> factory) {
        event.register(ClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(type), () -> factory);
    }
}
