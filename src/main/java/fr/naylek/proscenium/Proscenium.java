package fr.naylek.proscenium;

import net.neoforged.fml.common.Mod;

/**
 * Mod entry point. The library does nothing by itself: a mod decides when to open a {@link ThemedTitleScreen}.
 */
@Mod(Proscenium.MOD_ID)
public final class Proscenium {
    /** Identifier of the library mod. */
    public static final String MOD_ID = "proscenium";

    /** Called by the mod loader. */
    public Proscenium() {}
}
