package dev.godcraftisles;

import dev.godcraftisles.items.GodcraftItems;
import dev.godcraftisles.items.GodcraftTabs;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Main entry point for Godcraft Isles. */
public final class GodcraftIsles implements ModInitializer {
    public static final String MOD_ID = "godcraftisles";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        GodcraftItems.initialize();
        GodcraftTabs.initialize();
        LOGGER.info("Godcraft Isles initialized: island settings, validated Architect and Shaper tools, Undo, settlements, and factions are registered.");
    }
}
