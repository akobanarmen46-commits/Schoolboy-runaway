package ru.schoolboyrunaway.client;

import net.minecraft.client.Minecraft;

public final class ClientScreens {
    private ClientScreens() {
    }

    public static void openEditor() {
        Minecraft.getInstance().setScreen(new RunawayScreen());
    }
}
