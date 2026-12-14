package fr.naylek.proscenium.capture;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** Entry point of the capture tool on NeoForge. It deliberately does not depend on Proscenium: the showcase stays on. */
@Mod(value = "proscenium_capture", dist = Dist.CLIENT)
public final class CaptureMod {
    public CaptureMod() {
        Capture.start();
    }
}
