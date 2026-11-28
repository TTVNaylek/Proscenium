package fr.naylek.proscenium;

import net.neoforged.fml.common.Mod;

/**
 * Mod entry point. A mod decides when to open a {@link ThemedTitleScreen}; on its own the library only shows its built-in
 * showcase.
 */
@Mod(Proscenium.MOD_ID)
public final class Proscenium {
    /** Identifier of the library mod. */
    public static final String MOD_ID = "proscenium";

    /** Called by the mod loader. */
    public Proscenium() {}
}
