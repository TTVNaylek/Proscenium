package fr.naylek.proscenium.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.hud.editor.HudEditorScreen;
import fr.naylek.proscenium.moment.BossBars;
import fr.naylek.proscenium.platform.Platform;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.Logger;

/**
 * Registry of HUD elements. Declare them once on the client with {@link #register}; the library then draws them above the
 * crosshair, unless the interface is hidden.
 *
 * <p>Each field of a placement comes from the first of: the player's file
 * {@code config/proscenium/hud/<modid>.json}, the resource {@code assets/<modid>/ui/hud.json}, the declaration. The files are
 * read again when resources are reloaded.
 */
public final class Hud {
    /** Name of the GUI layer drawing the elements, for mods that draw right above or below them. */
    public static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath("proscenium", "hud");

    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Map<ResourceLocation, HudElement> elements = Map.of();
    /** Elements described by files, replaced at each reload; drawn after those declared in code. */
    private static volatile Map<ResourceLocation, HudElement> fromFiles = Map.of();
    private static final Map<String, Map<String, PartialPlacement>> PACK = new LinkedHashMap<>();
    private static final Map<String, Map<String, PartialPlacement>> PLAYER = new LinkedHashMap<>();
    private static final Set<ResourceLocation> BROKEN = new HashSet<>();
    /** Parts of the vanilla HUD an element stands in for, see {@link #replace}. */
    public static final Set<String> VANILLA_PARTS = VanillaParts.NAMES;
    private static final Map<ResourceLocation, Set<String>> REPLACES = new java.util.concurrent.ConcurrentHashMap<>();
    /** Vanilla parts hidden right now: those of the elements drawn in the last frame. */
    private static volatile Set<String> hidden = Set.of();

    private Hud() {}

    /**
     * Declares an element. Elements are drawn in the order of their declaration.
     *
     * @param element the element
     * @throws IllegalStateException if the identifier is already used
     */
    public static synchronized void register(HudElement element) {
        if (elements.containsKey(element.id())) {
            throw new IllegalStateException("HUD element already registered: " + element.id());
        }
        Map<ResourceLocation, HudElement> next = new LinkedHashMap<>(elements);
        next.put(element.id(), element);
        elements = next;
    }

    /**
     * Says that an element stands in for parts of the vanilla HUD: while the element is shown, the game does not draw them.
     * They come back as soon as the element has nothing to show or the player hides it in the editor.
     *
     * @param id    identifier of the element
     * @param parts names from {@link #VANILLA_PARTS}; an empty set forgets the element
     * @throws IllegalArgumentException if a name is unknown
     */
    public static void replace(ResourceLocation id, Set<String> parts) {
        for (String part : parts) {
            if (!VANILLA_PARTS.contains(part)) {
                throw new IllegalArgumentException("unknown vanilla HUD part: " + part);
            }
        }
        if (parts.isEmpty()) {
            REPLACES.remove(id);
        } else {
            REPLACES.put(id, Set.copyOf(parts));
        }
    }

    /**
     * Whether the game should leave a part of its HUD undrawn. Asked by the library's own hooks.
     *
     * @param part a name from {@link #VANILLA_PARTS}
     * @return true while an element replacing it is shown
     */
    public static boolean hides(String part) {
        return hidden.contains(part);
    }

    /**
     * Replaces the elements described by files. Used by the library when resources are reloaded; one using the identifier
     * of an element declared in code is ignored.
     *
     * @param read the elements read from the files
     */
    public static synchronized void replaceFileElements(List<HudElement> read) {
        Map<ResourceLocation, HudElement> next = new LinkedHashMap<>();
        for (HudElement element : read) {
            if (elements.containsKey(element.id())) {
                LOGGER.warn("HUD element {} of a file ignored: a mod declares it", element.id());
            } else {
                next.put(element.id(), element);
            }
        }
        REPLACES.keySet().removeIf(id -> fromFiles.containsKey(id) && !next.containsKey(id));
        fromFiles = next;
        BROKEN.clear();
    }

    /**
     * Whether some elements come from files. The demonstration elements installed from the showcase ({@code demo_*} in the
     * config folder) do not count: trying them must not make the showcase step aside.
     *
     * @return true if at least one element is described by a file
     */
    public static boolean hasFileElements() {
        return BossBars.hasFiles() || fromFiles.keySet().stream()
                .anyMatch(id -> !id.getPath().substring(id.getPath().lastIndexOf('/') + 1).startsWith("demo_"));
    }

    private static List<HudElement> all() {
        List<HudElement> all = new ArrayList<>(elements.values());
        all.addAll(fromFiles.values());
        return all;
    }

    private static HudElement find(ResourceLocation id) {
        HudElement element = elements.get(id);
        return element != null ? element : fromFiles.get(id);
    }

    /**
     * Mods having declared elements.
     *
     * @return their identifiers, in order of declaration
     */
    public static List<String> mods() {
        return all().stream().map(e -> e.id().getNamespace()).distinct().toList();
    }

    /**
     * Elements of a mod.
     *
     * @param modId identifier of the mod
     * @return its elements, in order of declaration
     */
    public static List<HudElement> elements(String modId) {
        return all().stream().filter(e -> e.id().getNamespace().equals(modId)).toList();
    }

    /**
     * Current placement of an element.
     *
     * @param id identifier of a declared element
     * @return the declaration overridden by the resources, then by the player's file
     * @throws IllegalArgumentException if no element has this identifier
     */
    public static Placement placement(ResourceLocation id) {
        return over(defaultPlacement(id), playerLayer(id.getNamespace()).get(id.toString()));
    }

    /**
     * Placement of an element without the player's file.
     *
     * @param id identifier of a declared element
     * @return the declaration overridden by the resources
     * @throws IllegalArgumentException if no element has this identifier
     */
    public static Placement defaultPlacement(ResourceLocation id) {
        HudElement element = find(id);
        if (element == null) {
            throw new IllegalArgumentException("Unknown HUD element: " + id);
        }
        return over(element.defaults(), packLayer(id.getNamespace()).get(id.toString()));
    }

    /**
     * Saves the player's layout of a mod: only what differs from {@link #defaultPlacement}. Entries of the file about
     * unknown elements are kept.
     *
     * @param modId      identifier of the mod
     * @param placements placements by element identifier; those of other mods are ignored
     * @throws IOException if the file cannot be written
     */
    public static synchronized void save(String modId, Map<ResourceLocation, Placement> placements) throws IOException {
        Path file = playerFile(modId);
        Map<String, PartialPlacement> content = HudStore.read(file);
        for (HudElement element : elements(modId)) {
            Placement placement = placements.get(element.id());
            if (placement == null) {
                continue;
            }
            PartialPlacement changes = PartialPlacement.diff(placement, defaultPlacement(element.id()));
            if (changes.isEmpty()) {
                content.remove(element.id().toString());
            } else {
                content.put(element.id().toString(), changes);
            }
        }
        if (!content.isEmpty() || Files.exists(file)) {
            HudStore.save(file, content);
        }
        PLAYER.remove(modId);
    }

    /**
     * Writes complete placements as the default layout of a mod, in its sources.
     *
     * @param resources  resource folder of the sources, usually {@code src/main/resources}
     * @param modId      identifier of the mod
     * @param placements placements by element identifier; those of other mods are ignored
     * @return the file written
     * @throws IOException if the file cannot be written
     */
    public static Path export(Path resources, String modId, Map<ResourceLocation, Placement> placements) throws IOException {
        Map<String, PartialPlacement> content = new LinkedHashMap<>();
        for (HudElement element : elements(modId)) {
            Placement p = placements.get(element.id());
            if (p != null) {
                content.put(element.id().toString(),
                        new PartialPlacement(p.anchor(), p.x(), p.y(), p.scale(), p.model(), p.visible()));
            }
        }
        Path file = resources.resolve("assets").resolve(modId).resolve("ui").resolve("hud.json");
        HudStore.save(file, content);
        return file;
    }

    /**
     * Model of a placement.
     *
     * @param element   the element
     * @param placement its placement
     * @return the chosen model, or the default one if it does not exist
     */
    public static HudModel model(HudElement element, Placement placement) {
        return find(element, placement.model()).or(() -> find(element, element.defaults().model())).orElseThrow();
    }

    /**
     * Final scale of an element, whole in screen pixels.
     *
     * @param element   the element
     * @param placement its placement
     * @param guiHeight screen height in interface pixels
     * @param guiScale  interface scale of the player
     * @return the scale to draw at
     */
    public static float scale(HudElement element, Placement placement, int guiHeight, double guiScale) {
        float base = element.enlarge() ? HudScale.base(guiHeight, guiScale) : 1F;
        return HudScale.crisp(base * placement.scale(), guiScale);
    }

    /**
     * Rectangle an element covers on screen right now, for mods that make room for it.
     *
     * @param id      identifier of the element
     * @param screenW screen width in interface pixels
     * @param screenH screen height in interface pixels
     * @return the rectangle, empty if the element is unknown, hidden or has nothing to show
     */
    public static Optional<Box> bounds(ResourceLocation id, int screenW, int screenH) {
        Minecraft minecraft = Minecraft.getInstance();
        HudElement element = find(id);
        if (element == null || minecraft.player == null || BROKEN.contains(id)) {
            return Optional.empty();
        }
        Placement placement = placement(id);
        HudContext context = new HudContext(minecraft, minecraft.player, minecraft.getTimer().getGameTimeDeltaPartialTick(false), false);
        try {
            if (!placement.visible() || !element.shown().test(context)) {
                return Optional.empty();
            }
        } catch (RuntimeException | LinkageError e) {
            disable(id, e);
            return Optional.empty();
        }
        return layout(element, placement, context, screenW, screenH);
    }

    /**
     * Rectangle an element would cover with a given placement, whether or not it has something to show.
     *
     * @param element   the element
     * @param placement placement to try
     * @param context   what would be drawn
     * @param screenW   screen width in interface pixels
     * @param screenH   screen height in interface pixels
     * @return the rectangle, empty if the element is disabled after a failure
     */
    public static Optional<Box> layout(HudElement element, Placement placement, HudContext context, int screenW, int screenH) {
        if (BROKEN.contains(element.id())) {
            return Optional.empty();
        }
        try {
            HudModel model = model(element, placement);
            float s = scale(element, placement, screenH, context.minecraft().getWindow().getGuiScale());
            return Optional.of(HudGeometry.box(placement, model.width(context), model.height(context), screenW, screenH, s));
        } catch (RuntimeException | LinkageError e) {
            disable(element.id(), e);
            return Optional.empty();
        }
    }

    /**
     * Draws an element in a rectangle. An element whose drawing fails is disabled until resources are reloaded, and the log
     * says why once.
     *
     * @param graphics drawing surface
     * @param element  the element
     * @param model    one of its models
     * @param box      where to draw
     * @param s        final scale
     * @param context  what to draw
     */
    public static void draw(GuiGraphics graphics, HudElement element, HudModel model, Box box, float s, HudContext context) {
        if (BROKEN.contains(element.id())) {
            return;
        }
        PoseStack pose = graphics.pose();
        pose.pushPose();
        PoseStack.Pose own = pose.last();
        try {
            pose.translate(box.x(), box.y(), 0F);
            pose.scale(s, s, 1F);
            model.draw(graphics, context);
        } catch (RuntimeException | LinkageError e) {
            disable(element.id(), e);
        } finally {
            // un dessin interrompu peut laisser des matrices empilées
            for (int i = 0; i < 64 && pose.last() != own && !pose.clear(); i++) {
                pose.popPose();
            }
            pose.popPose();
            graphics.setColor(1F, 1F, 1F, 1F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    /** Draws every element that has something to show. */
    static void render(GuiGraphics graphics, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            hidden = Set.of();
            return;
        }
        // l'éditeur dessine lui-même les éléments, aux places en cours de réglage ; le jeu reste masqué comme avant lui
        if (minecraft.screen instanceof HudEditorScreen) {
            return;
        }
        HudContext context = new HudContext(minecraft, minecraft.player, partialTick, false);
        Set<String> replaced = new HashSet<>();
        for (HudElement element : all()) {
            bounds(element.id(), graphics.guiWidth(), graphics.guiHeight()).ifPresent(box -> {
                Placement placement = placement(element.id());
                draw(graphics, element, model(element, placement), box,
                        scale(element, placement, graphics.guiHeight(), minecraft.getWindow().getGuiScale()), context);
                replaced.addAll(REPLACES.getOrDefault(element.id(), Set.of()));
            });
        }
        if (!replaced.equals(hidden)) {
            hidden = Set.copyOf(replaced);
        }
    }

    /** Forgets the files read and the failures, so that both are tried again. */
    static synchronized void reload() {
        PACK.clear();
        PLAYER.clear();
        BROKEN.clear();
    }

    private static Placement over(Placement base, PartialPlacement fields) {
        return fields == null ? base : fields.over(base);
    }

    private static Optional<HudModel> find(HudElement element, String id) {
        return element.models().stream().filter(m -> m.id().equals(id)).findFirst();
    }

    private static void disable(ResourceLocation id, Throwable cause) {
        if (BROKEN.add(id)) {
            LOGGER.error("HUD element {} failed and is disabled", id, cause);
        }
    }

    private static Path playerFile(String modId) {
        return Platform.configDir().resolve("proscenium").resolve("hud").resolve(modId + ".json");
    }

    private static synchronized Map<String, PartialPlacement> playerLayer(String modId) {
        return PLAYER.computeIfAbsent(modId, id -> HudStore.read(playerFile(id)));
    }

    /** Every pack providing the file counts, the highest one last. */
    private static synchronized Map<String, PartialPlacement> packLayer(String modId) {
        return PACK.computeIfAbsent(modId, id -> {
            ResourceLocation file = ResourceLocation.fromNamespaceAndPath(id, "ui/hud.json");
            Map<String, PartialPlacement> merged = new LinkedHashMap<>();
            for (Resource resource : Minecraft.getInstance().getResourceManager().getResourceStack(file)) {
                try (InputStream in = resource.open()) {
                    HudStore.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                            .forEach((key, fields) -> merged.merge(key, fields, Hud::combine));
                } catch (IOException | IllegalArgumentException e) {
                    LOGGER.warn("Ignoring HUD layout {} of {}: {}", file, resource.sourcePackId(), e.toString());
                }
            }
            return merged;
        });
    }

    private static PartialPlacement combine(PartialPlacement below, PartialPlacement above) {
        return new PartialPlacement(above.anchor() != null ? above.anchor() : below.anchor(),
                above.x() != null ? above.x() : below.x(), above.y() != null ? above.y() : below.y(),
                above.scale() != null ? above.scale() : below.scale(), above.model() != null ? above.model() : below.model(),
                above.visible() != null ? above.visible() : below.visible());
    }
}
