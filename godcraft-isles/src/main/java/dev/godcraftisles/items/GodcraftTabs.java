package dev.godcraftisles.items;

import dev.godcraftisles.GodcraftIsles;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** Dedicated creative tabs for Godcraft Isles' tool categories. */
public final class GodcraftTabs {
    private static final ResourceKey<CreativeModeTab> SPAWN_TOOLS_KEY =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, GodcraftIsles.id("spawn_tools"));

    private GodcraftTabs() {
    }

    public static void initialize() {
        CreativeModeTab spawnTools = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup.godcraftisles.spawn_tools"))
                .icon(() -> new ItemStack(GodcraftItems.SPAWN_WAND))
                .displayItems((parameters, output) -> output.accept(GodcraftItems.SPAWN_WAND))
                .build();

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, SPAWN_TOOLS_KEY, spawnTools);
    }
}
