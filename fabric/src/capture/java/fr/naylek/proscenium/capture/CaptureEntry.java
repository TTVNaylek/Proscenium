package fr.naylek.proscenium.capture;

import net.fabricmc.api.ClientModInitializer;

/** Entry point of the capture tool on Fabric. */
public final class CaptureEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Capture.start();
    }
}
