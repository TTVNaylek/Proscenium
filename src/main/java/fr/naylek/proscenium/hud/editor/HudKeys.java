package fr.naylek.proscenium.hud.editor;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/** The shortcuts of the editor, changed in the controls menu of the game. */
public final class HudKeys {
    private static final String CATEGORY = "key.categories.proscenium";

    static KeyMapping undo;
    static KeyMapping redo;
    static KeyMapping left;
    static KeyMapping right;
    static KeyMapping up;
    static KeyMapping down;
    private static List<KeyMapping> mappings;

    private HudKeys() {}

    /**
     * The mappings, created at the first call: the default undo and redo keys are the Z and Y of the player's keyboard
     * layout, which is only known once the window exists.
     *
     * @return every shortcut of the editor
     */
    public static synchronized List<KeyMapping> all() {
        if (mappings == null) {
            undo = shortcut("undo", letter("z", GLFW.GLFW_KEY_Z));
            redo = shortcut("redo", letter("y", GLFW.GLFW_KEY_Y));
            left = plain("left", GLFW.GLFW_KEY_LEFT);
            right = plain("right", GLFW.GLFW_KEY_RIGHT);
            up = plain("up", GLFW.GLFW_KEY_UP);
            down = plain("down", GLFW.GLFW_KEY_DOWN);
            mappings = List.of(undo, redo, left, right, up, down);
        }
        return mappings;
    }

    /** True if this key is the one of the mapping, whatever the modifiers held. */
    static boolean is(KeyMapping mapping, int keyCode, int scanCode) {
        return mapping.getKey().equals(InputConstants.getKey(keyCode, scanCode));
    }

    private static KeyMapping shortcut(String name, int key) {
        return new KeyMapping("key.proscenium.editor." + name, KeyConflictContext.GUI, KeyModifier.CONTROL,
                InputConstants.Type.KEYSYM, key, CATEGORY);
    }

    private static KeyMapping plain(String name, int key) {
        return new KeyMapping("key.proscenium.editor." + name, KeyConflictContext.GUI, InputConstants.Type.KEYSYM, key,
                CATEGORY);
    }

    /** The key code carrying this letter on the player's keyboard (AZERTY swaps Z and W). */
    private static int letter(String letter, int fallback) {
        for (int key = GLFW.GLFW_KEY_A; key <= GLFW.GLFW_KEY_Z; key++) {
            if (letter.equalsIgnoreCase(GLFW.glfwGetKeyName(key, 0))) {
                return key;
            }
        }
        return fallback;
    }
}
