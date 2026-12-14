package fr.naylek.proscenium.hud;

import java.util.Set;

/** Names of the parts of the vanilla HUD an element can stand in for, see {@link Hud#replace}. */
public final class VanillaParts {
    /**
     * {@code health}, {@code armor}, {@code food}, {@code air}, {@code experience} (bar and level), {@code mount_health},
     * {@code effects} (status effect icons), {@code item_name} (name shown when the held item changes) and {@code hotbar}.
     */
    public static final Set<String> NAMES = Set.of("health", "armor", "food", "air", "experience", "mount_health", "effects",
            "item_name", "hotbar");

    private VanillaParts() {}
}
