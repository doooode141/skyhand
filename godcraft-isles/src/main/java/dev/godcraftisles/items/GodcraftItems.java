package dev.godcraftisles.items;

import dev.godcraftisles.GodcraftIsles;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** Registers the mod's god-sandbox tools. */
public final class GodcraftItems {
    public static final ResourceKey<Item> SPAWN_WAND_KEY =
            ResourceKey.create(Registries.ITEM, GodcraftIsles.id("spawn_wand"));

    public static final Item SPAWN_WAND = Registry.register(
            BuiltInRegistries.ITEM,
            SPAWN_WAND_KEY,
            new SpawnWandItem(new Item.Properties().setId(SPAWN_WAND_KEY).stacksTo(1))
    );

    private GodcraftItems() {
    }

    public static void initialize() {
        // Loading this class performs the item registration above.
    }
}
