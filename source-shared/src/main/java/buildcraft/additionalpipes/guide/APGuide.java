package buildcraft.additionalpipes.guide;

import buildcraft.additionalpipes.AdditionalPipes;
import buildcraft.api.v2.content.BuildCraftContent;
import buildcraft.api.v2.content.ContentRegistrar;
import buildcraft.api.v2.guide.GuideEntry;
import buildcraft.api.v2.guide.GuidePages;
import buildcraft.api.v2.guide.GuideSection;

/** Adds AP's pipe articles in one category to the native BuildCraft Guide Book through the public API. */
public final class APGuide {
    private static final String ENTRY_KEY = "guide.additionalpipes.entry.";
    private static boolean registered;

    private APGuide() { }

    /** Called after pipe types are ready; registers data only and is safe on dedicated servers. */
    public static synchronized void register() {
        if (registered) return;
        ContentRegistrar content = BuildCraftContent.addon(AdditionalPipes.MOD_ID);
        section(content, "additional_pipes", 0);

        pipe(content, "pipe_items_adv_wood", "additional_pipes", 0);
        pipe(content, "pipe_items_gravity_feed", "additional_pipes", 10);
        pipe(content, "pipe_items_distribution", "additional_pipes", 20);
        pipe(content, "pipe_items_jeweled", "additional_pipes", 30);
        pipe(content, "pipe_items_priority", "additional_pipes", 40);
        pipe(content, "pipe_items_addition", "additional_pipes", 50);
        pipe(content, "pipe_items_closed", "additional_pipes", 60);
        pipe(content, "pipe_items_switch", "additional_pipes", 70);
        pipe(content, "pipe_items_teleport", "additional_pipes", 80);
        pipe(content, "pipe_fluids_water_pump", "additional_pipes", 90);
        pipe(content, "pipe_fluids_obsidian", "additional_pipes", 100);
        pipe(content, "pipe_fluids_switch", "additional_pipes", 110);
        pipe(content, "pipe_fluids_teleport", "additional_pipes", 120);
        pipe(content, "pipe_power_switch", "additional_pipes", 130);
        pipe(content, "pipe_power_teleport", "additional_pipes", 140);
        pipe(content, "pipe_fe_switch", "additional_pipes", 150);
        pipe(content, "pipe_fe_teleport", "additional_pipes", 160);
        registered = true;
    }

    private static void section(ContentRegistrar content, String name, int order) {
        content.guideSection(GuideSection.builder(content.id("guide/sections/" + name),
                "guide.additionalpipes.section." + name)
            .order(order).build());
    }

    private static GuideEntry.Builder entry(ContentRegistrar content, String path, String section, int order) {
        String key = ENTRY_KEY + path.replace('/', '.');
        // One translated document allows chapters and links to paginate naturally. A separate API page for every
        // paragraph would force a page break. Identifier types are inferred by the API on every Minecraft target.
        return GuideEntry.builder(content.id(path), content.id("guide/sections/" + section), key + ".title")
            .order(order).page(GuidePages.textKey(key + ".body"));
    }

    private static void pipe(ContentRegistrar content, String itemPath, String section, int order) {
        String pagePath = "pipe/" + itemPath.substring("pipe_".length());
        content.guideEntry(entry(content, pagePath, section, order).icon(content.id(itemPath)).build());
    }
}
