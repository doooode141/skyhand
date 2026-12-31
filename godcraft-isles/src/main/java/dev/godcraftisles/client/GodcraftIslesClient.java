package dev.godcraftisles.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;

public final class GodcraftIslesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof CreateWorldScreen createWorldScreen) {
                Button settingsButton = Button.builder(Component.literal("Island Settings"),
                                button -> client.gui.setScreen(new IslandSettingsScreen(createWorldScreen)))
                        .bounds(Math.max(8, scaledWidth - 166), Math.max(8, scaledHeight - 86), 158, 20)
                        .build();
                Screens.getWidgets(screen).add(settingsButton);
            }
        });
    }
}
