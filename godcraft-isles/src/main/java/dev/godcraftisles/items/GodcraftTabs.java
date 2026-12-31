package dev.godcraftisles.items;

import dev.godcraftisles.GodcraftIsles;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** The mod's single, organized creative tab. */
public final class GodcraftTabs {
    private static final ResourceKey<CreativeModeTab> GOD_TOOLS_KEY =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, GodcraftIsles.id("god_tools"));

    private GodcraftTabs() { }

    public static void initialize() {
        CreativeModeTab tab = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup.godcraftisles.god_tools"))
                .icon(() -> new ItemStack(GodcraftItems.SPAWN_WAND))
                .displayItems((parameters, output) -> {
                    output.accept(GodcraftItems.SPAWN_WAND);
                    output.accept(GodcraftItems.HEAL_WAND);
                    output.accept(GodcraftItems.NOURISH_WAND);
                    output.accept(GodcraftItems.FLIGHT_WAND);
                    output.accept(GodcraftItems.TELEPORT_WAND);
                    output.accept(GodcraftItems.CLEAR_SKY_WAND);
                    output.accept(GodcraftItems.RAIN_WAND);
                    output.accept(GodcraftItems.PLATFORM_WAND);
                    output.accept(GodcraftItems.LIGHT_WAND);
                    output.accept(GodcraftItems.TREE_WAND);
                    output.accept(GodcraftItems.TERRAFORM_WAND);
                    output.accept(GodcraftItems.UNDO_WAND);
                    output.accept(GodcraftItems.SETTLEMENT_WAND);
                    output.accept(GodcraftItems.TERRITORY_WAND);
                    output.accept(GodcraftItems.DIPLOMACY_WAND);
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, GOD_TOOLS_KEY, tab);
    }
}
