package com.cosmiclogic.rangesight.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.MinecraftServer;

/** Test helpers for Minecraft before 1.19 (TextComponent, performCommand). */
final class TestHooks {

    private TestHooks() {
    }

    static Screen holdScreen() {
        return new Hold();
    }

    static void runCommand(MinecraftServer server, String command) {
        // On the server thread: running it from the render thread races the server tick (crashed Fabric 1.20.1).
        server.execute(() -> server.getCommands().performCommand(server.createCommandSourceStack(), command));
    }

    private static final class Hold extends Screen {
        Hold() {
            super(new TextComponent(""));
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }
    }
}
