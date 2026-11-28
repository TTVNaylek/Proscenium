package fr.naylek.proscenium.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
import net.neoforged.fml.loading.FMLPaths;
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
    private static final Map<String, Map<String, PartialPlacement>> PACK = new LinkedHashMap<>();
    private static final Map<String, Map<String, PartialPlacement>> PLAYER = new LinkedHashMap<>();
    private static final Set<ResourceLocation> BROKEN = new HashSet<>();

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
     * Mods having declared elements.
     *
     * @return their identifiers, in order of declaration
     */
    public static List<String> mods() {
        return elements.keySet().stream().map(ResourceLocation::getNamespace).distinct().toList();
    }

    /**
     * Elements of a mod.
     *
     * @param modId identifier of the mod
     * @return its elements, in order of declaration
     */
    public static List<HudElement> elements(String modId) {
        return new ArrayList<>(elements.values()).stream().filter(e -> e.id().getNamespace().equals(modId)).toList();
    }

    /**
     * Current placement of an element.
     *
     * @param id identifier of a declared element
     * @return the declaration overridden by the resources, then by the player's file
     * @throws IllegalArgumentException if no element has this identifier
     */
    public static Placement placement(ResourceLocation id) {
        HudElement element = elements.get(id);
        if (element == null) {
            throw new IllegalArgumentException("Unknown HUD element: " + id);
        }
        Placement result = element.defaults();
        for (Map<String, PartialPlacement> layer : List.of(packLayer(id.getNamespace()), playerLayer(id.getNamespace()))) {
            PartialPlacement fields = layer.get(id.toString());
            if (fields != null) {
                result = fields.over(result);
            }
        }
        return result;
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
        HudElement element = elements.get(id);
        if (element == null || minecraft.player == null || BROKEN.contains(id)) {
            return Optional.empty();
        }
        Placement placement = placement(id);
        HudContext context = new HudContext(minecraft, minecraft.player, minecraft.getTimer().getGameTimeDeltaPartialTick(false), false);
        try {
            if (!placement.visible() || !element.shown().test(context)) {
                return Optional.empty();
            }
            HudModel model = model(element, placement);
            float s = scale(element, placement, screenH, minecraft.getWindow().getGuiScale());
            return Optional.of(HudGeometry.box(placement, model.width(context), model.height(context), screenW, screenH, s));
        } catch (RuntimeException | LinkageError e) {
            disable(id, e);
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
            return;
        }
        HudContext context = new HudContext(minecraft, minecraft.player, partialTick, false);
        for (HudElement element : elements.values()) {
            bounds(element.id(), graphics.guiWidth(), graphics.guiHeight()).ifPresent(box -> {
                Placement placement = placement(element.id());
                draw(graphics, element, model(element, placement), box,
                        scale(element, placement, graphics.guiHeight(), minecraft.getWindow().getGuiScale()), context);
            });
        }
    }

    /** Forgets the files read and the failures, so that both are tried again. */
    static synchronized void reload() {
        PACK.clear();
        PLAYER.clear();
        BROKEN.clear();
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
        return FMLPaths.CONFIGDIR.get().resolve("proscenium").resolve("hud").resolve(modId + ".json");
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
