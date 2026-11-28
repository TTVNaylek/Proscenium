package fr.naylek.proscenium;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client settings ({@code config/proscenium-client.toml}). */
final class ProsceniumConfig {
    private ProsceniumConfig() {}

    enum Showcase {
        /** Only while no other installed mod depends on the library. */
        AUTO,
        ALWAYS,
        NEVER
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static final ModConfigSpec.EnumValue<Showcase> SHOWCASE = BUILDER
            .comment("Replace the title screen with the Proscenium showcase.",
                    "AUTO: only while no installed mod uses the library. ALWAYS or NEVER: as stated.")
            .defineEnum("showcase", Showcase.AUTO);

    static final ModConfigSpec SPEC = BUILDER.build();

    static void hideShowcase() {
        SHOWCASE.set(Showcase.NEVER);
        SHOWCASE.save();
    }
}
