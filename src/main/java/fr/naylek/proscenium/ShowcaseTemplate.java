package fr.naylek.proscenium;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Turns a scene of the showcase into a resource pack of its own, under the {@code mytitle} namespace: the theme, its
 * textures, its button sprites and a note explaining how to make it the title screen of a modpack.
 */
final class ShowcaseTemplate {
    static final String NAMESPACE = "mytitle";

    private ShowcaseTemplate() {}

    static Path write(String scene, ResourceLocation themeFile, Path resourcePacks) throws IOException {
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        Path pack = resourcePacks.resolve(NAMESPACE + "-" + scene);
        Path assets = pack.resolve("assets").resolve(NAMESPACE);
        String textures = "textures/showcase/" + scene;
        String sprites = "textures/gui/sprites/showcase/" + scene;

        copy(resources, textures, assets.resolve("textures").resolve("title"));
        copy(resources, sprites, assets.resolve("textures").resolve("gui").resolve("sprites").resolve("title"));

        Resource theme = resources.getResource(themeFile).orElseThrow(() -> new IOException("missing " + themeFile));
        String json;
        try (InputStream in = theme.open()) {
            json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String subtitleKey = "proscenium.subtitle." + scene;
        json = json.replace(Proscenium.MOD_ID + ":" + textures + "/", NAMESPACE + ":textures/title/")
                .replace(Proscenium.MOD_ID + ":showcase/" + scene + "/", NAMESPACE + ":title/")
                .replace(subtitleKey, NAMESPACE + ".subtitle");
        text(assets.resolve("ui").resolve("title.json"), json);
        text(assets.resolve("lang").resolve("en_us.json"),
                "{\n  \"" + NAMESPACE + ".subtitle\": \"" + Component.translatable(subtitleKey).getString().replace("\"", "\\\"") + "\"\n}\n");
        text(pack.resolve("pack.mcmeta"),
                "{\n  \"pack\": {\n    \"pack_format\": 34,\n    \"description\": \"Title screen made with Proscenium\"\n  }\n}\n");
        text(pack.resolve("README.txt"), """
                A title screen for your modpack, made with Proscenium. No Java needed.

                1. Enable this pack: Options > Resource Packs.
                2. In config/proscenium-client.toml, set:   titleScreen = "mytitle:ui/title.json"
                3. Edit assets/mytitle/ui/title.json and the images in assets/mytitle/textures/title/,
                   then press F3+T in the game and reopen the title screen: the change is there.

                Things to try first in title.json:
                - "layout" > "align": "left", "center" or "right"
                - "buttons": remove or reorder the entries
                - any "emitter": change "count", "colors" or "speed"
                - any layer: change "depth" (parallax), "scrollX", "opacity"
                The subtitle is in assets/mytitle/lang/en_us.json.

                The whole format: https://github.com/TTVNaylek/Proscenium/blob/main/docs/theme-format.md
                Ship the pack with your modpack (for instance with a mod that loads default resource packs).
                """);
        return pack;
    }

    private static void copy(ResourceManager resources, String folder, Path target) throws IOException {
        Map<ResourceLocation, Resource> found = resources.listResources(folder, file -> file.getNamespace().equals(Proscenium.MOD_ID));
        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            Path file = target.resolve(entry.getKey().getPath().substring(folder.length() + 1));
            Files.createDirectories(file.getParent());
            try (InputStream in = entry.getValue().open()) {
                Files.write(file, in.readAllBytes());
            }
        }
    }

    private static void text(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }
}
