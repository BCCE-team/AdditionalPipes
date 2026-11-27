package buildcraft.additionalpipes.platform;

import buildcraft.additionalpipes.client.AdvancedWoodScreen;
import buildcraft.additionalpipes.client.ClosedPipeScreen;
import buildcraft.additionalpipes.client.JeweledScreen;
import net.minecraft.client.gui.screens.MenuScreens;

public final class APAdvancedWoodScreens {
    private APAdvancedWoodScreens() { }
    public static void register() {
        MenuScreens.register(APContentRegistry.ADVANCED_WOOD_MENU.get(), AdvancedWoodScreen::new);
        MenuScreens.register(APContentRegistry.CLOSED_PIPE_MENU.get(), ClosedPipeScreen::new);
        MenuScreens.register(APContentRegistry.JEWELED_MENU.get(), JeweledScreen::new);
    }
}
