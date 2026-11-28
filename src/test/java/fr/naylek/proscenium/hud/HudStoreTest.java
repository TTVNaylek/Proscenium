package fr.naylek.proscenium.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HudStoreTest {
    private static final Placement CODE = new Placement(Anchor.TOP_LEFT, 50, 14, 1F, "bronze", true);

    private static PartialPlacement life(String fields) {
        return HudStore.parse("{\"version\":1,\"elements\":{\"a:life\":{" + fields + "}}}").get("a:life");
    }

    @Test
    void eachFieldFallsBackOnTheLayerBelow() {
        Placement mod = life("\"x\":60,\"model\":\"slim\"").over(CODE);
        Placement user = life("\"y\":99").over(mod);
        assertEquals(new Placement(Anchor.TOP_LEFT, 60, 99, 1F, "slim", true), user);
    }

    @Test
    void badFieldsAreIgnoredOneByOne() {
        Placement bad = life("\"anchor\":\"middle\",\"x\":\"abc\",\"y\":7,\"scale\":99,\"visible\":\"no\",\"model\":3").over(CODE);
        assertEquals(new Placement(Anchor.TOP_LEFT, 50, 7, 2F, "bronze", true), bad);
        assertEquals(0.5F, life("\"scale\":0.01").over(CODE).scale());
    }

    @Test
    void unreadableTextIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> HudStore.parse("{oups"));
        assertThrows(IllegalArgumentException.class, () -> HudStore.parse("[1]"));
        assertThrows(IllegalArgumentException.class, () -> HudStore.parse("{\"version\":2,\"elements\":{}}"));
    }

    @Test
    void differenceKeepsOnlyChangedFields() {
        assertTrue(PartialPlacement.diff(CODE, CODE).isEmpty());
        Placement changed = new Placement(Anchor.BOTTOM, 50, 14, 1.5F, "bronze", false);
        assertEquals(new PartialPlacement(Anchor.BOTTOM, null, null, 1.5F, null, false), PartialPlacement.diff(changed, CODE));
    }

    @Test
    void writtenTextReadsBack() {
        Map<String, PartialPlacement> map = new LinkedHashMap<>();
        map.put("a:life", new PartialPlacement(Anchor.BOTTOM_RIGHT, -4, null, 1.5F, "slim", false));
        map.put("a:map", PartialPlacement.diff(CODE, new Placement(Anchor.TOP, 0, 0, 2F, "x", false)));
        assertEquals(map, HudStore.parse(HudStore.write(map)));
        assertTrue(HudStore.write(map).contains("\"bottom_right\""));
    }

    @Test
    void brokenFileIsKeptAsideBeforeWriting(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("sub").resolve("a.json");
        assertTrue(HudStore.read(file).isEmpty());
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{oups");
        assertTrue(HudStore.read(file).isEmpty());
        Map<String, PartialPlacement> map = Map.of("a:life", new PartialPlacement(null, 1, null, null, null, null));
        HudStore.save(file, map);
        assertEquals("{oups", Files.readString(file.resolveSibling("a.json.bak")));
        assertEquals(map, HudStore.read(file));
        HudStore.save(file, Map.of());   // un fichier sain n'est pas mis de côté
        assertEquals("{oups", Files.readString(file.resolveSibling("a.json.bak")));
        assertTrue(HudStore.read(file).isEmpty());
    }

    @Test
    void impossibleWriteIsReported(@TempDir Path dir) throws IOException {
        Path folder = Files.createDirectory(dir.resolve("a.json"));
        assertThrows(IOException.class, () -> HudStore.save(folder, Map.of()));
        assertTrue(Files.isDirectory(folder));
    }
}
