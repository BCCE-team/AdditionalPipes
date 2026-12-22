package buildcraft.additionalpipes.platform;

import buildcraft.additionalpipes.client.AdvancedWoodScreen;
import buildcraft.additionalpipes.client.ClosedPipeScreen;
import buildcraft.additionalpipes.client.JeweledScreen;
import buildcraft.lib.platform.client.PlatformClientRegistration;

public final class APAdvancedWoodScreens {
    private APAdvancedWoodScreens() { }
    public static void register() {
        var screens = PlatformClientRegistration.screens();
        screens.register(APContentRegistry.ADVANCED_WOOD_MENU.get(), AdvancedWoodScreen::new);
        screens.register(APContentRegistry.CLOSED_PIPE_MENU.get(), ClosedPipeScreen::new);
        screens.register(APContentRegistry.JEWELED_MENU.get(), JeweledScreen::new);
    }
}
