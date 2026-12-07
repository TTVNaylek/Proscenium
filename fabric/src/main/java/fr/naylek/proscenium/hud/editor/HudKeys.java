package fr.naylek.proscenium.hud.editor;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * The shortcuts of the editor on Fabric: fixed. Vanilla gives a key to a single mapping, so registering arrows or Z as
 * controls would take them from the game (on AZERTY, Z moves forward).
 */
public final class HudKeys {
    private HudKeys() {}

    static int horizontal(int keyCode, int scanCode) {
        return keyCode == GLFW.GLFW_KEY_LEFT ? -1 : keyCode == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
    }

    static int vertical(int keyCode, int scanCode) {
        return keyCode == GLFW.GLFW_KEY_UP ? -1 : keyCode == GLFW.GLFW_KEY_DOWN ? 1 : 0;
    }

    static boolean undoes(int keyCode, int scanCode) {
        return Screen.hasControlDown() && !Screen.hasShiftDown() && letter(keyCode, scanCode, "z");
    }

    static boolean redoes(int keyCode, int scanCode) {
        return Screen.hasControlDown() && (letter(keyCode, scanCode, "y") || Screen.hasShiftDown() && letter(keyCode, scanCode, "z"));
    }

    static Component shortcutName(String action) {
        return action.equals("undo") ? Component.literal("Ctrl + Z")
                : action.equals("redo") ? Component.literal("Ctrl + Y") : null;
    }

    /** The letter printed on the key, whatever the keyboard layout. */
    private static boolean letter(int keyCode, int scanCode, String letter) {
        return letter.equalsIgnoreCase(GLFW.glfwGetKeyName(keyCode, scanCode));
    }
}
