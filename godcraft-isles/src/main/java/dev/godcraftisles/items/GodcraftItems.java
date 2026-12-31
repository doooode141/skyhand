package dev.godcraftisles.items;

import dev.godcraftisles.GodcraftIsles;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** Registers the complete set of Godcraft Isles tools. */
public final class GodcraftItems {
    public static final Item SPAWN_WAND = registerSpawnWand();
    public static final Item HEAL_WAND = register("heal_wand", GodToolItem.Action.HEAL);
    public static final Item NOURISH_WAND = register("nourish_wand", GodToolItem.Action.NOURISH);
    public static final Item FLIGHT_WAND = register("flight_wand", GodToolItem.Action.FLIGHT);
    public static final Item TELEPORT_WAND = register("teleport_wand", GodToolItem.Action.TELEPORT);
    public static final Item CLEAR_SKY_WAND = register("clear_sky_wand", GodToolItem.Action.CLEAR_SKY);
    public static final Item RAIN_WAND = register("rain_wand", GodToolItem.Action.RAIN);
    public static final Item PLATFORM_WAND = register("platform_wand", GodToolItem.Action.ARCHITECT);
    public static final Item LIGHT_WAND = registerNatureWand("light_wand", false);
    public static final Item TREE_WAND = registerNatureWand("tree_wand", true);
    public static final Item WATER_WAND = register("water_wand", GodToolItem.Action.WATER);
    public static final Item TERRAFORM_WAND = register("terraform_wand", GodToolItem.Action.SHAPER);
    public static final Item UNDO_WAND = register("undo_wand", GodToolItem.Action.UNDO);
    public static final Item SETTLEMENT_WAND = register("settlement_wand", GodToolItem.Action.SETTLEMENT);
    public static final Item TERRITORY_WAND = register("territory_wand", GodToolItem.Action.TERRITORY);
    public static final Item DIPLOMACY_WAND = register("diplomacy_wand", GodToolItem.Action.DIPLOMACY);

    private GodcraftItems() { }

    private static Item registerSpawnWand() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, GodcraftIsles.id("spawn_wand"));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new SpawnWandItem(new Item.Properties().setId(key).stacksTo(1)));
    }

    private static Item registerNatureWand(String path, boolean grove) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, GodcraftIsles.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new GodcraftNatureWandItem(new Item.Properties().setId(key).stacksTo(1), grove));
    }

    private static Item register(String path, GodToolItem.Action action) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, GodcraftIsles.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new GodToolItem(new Item.Properties().setId(key).stacksTo(1), action));
    }

    public static void initialize() {
        // Loading this class performs all item registrations.
    }
}
