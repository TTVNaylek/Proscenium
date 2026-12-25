package fr.naylek.proscenium.moment;

import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.ProsceniumConfig;
import fr.naylek.proscenium.format.JsonFiles;
import fr.naylek.proscenium.format.Layout;
import fr.naylek.proscenium.format.MovingPart;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.format.Part;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.hud.HudContext;
import fr.naylek.proscenium.hud.HudElement;
import fr.naylek.proscenium.hud.HudModel;
import fr.naylek.proscenium.hud.HudVariables;
import fr.naylek.proscenium.mixin.GuiAccessor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Animated title cards described by files, read from {@code assets/<namespace>/proscenium/cards/} and
 * {@code config/proscenium/cards/}. A card can dress the titles of the game, and a mod shows its own with {@link #show}.
 * <p>
 * Use from the client thread.
 */
public final class TitleCards {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Start of the path of the elements, so that a card and an element of the HUD can share a name. */
    private static final String PREFIX = "card/";

    /** A file, the element that stands for it and its own cards. */
    private record Style(ResourceLocation id, CardFile file, HudElement element, CardQueue queue) {}

    /** What a card draws. */
    private record Shown(Component title, @Nullable Component subtitle, float age, float left) {}

    /** Those that name their titles first, then in alphabetical order. */
    private static volatile List<Style> styles = List.of();
    private static final Map<ResourceLocation, BooleanSupplier> COVERED = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> UNKNOWN = new HashSet<>();
    /** Title of the game being shown, and for how long. */
    private static Component gameTitle;
    private static int gameAge;

    private TitleCards() {}

    /**
     * Shows a card, after those of the same file already waiting. The current one, shown again, only stays longer. When the
     * player has turned the cards off, the texts are shown as a title of the game.
     *
     * @param card     identifier of the card: {@code yourmod:guardian} is
     *                 {@code assets/yourmod/proscenium/cards/guardian.json}
     * @param title    main text
     * @param subtitle second text, or null
     */
    public static void show(ResourceLocation card, Component title, @Nullable Component subtitle) {
        Objects.requireNonNull(title, "title");
        Style style = find(card);
        if (style == null) {
            if (UNKNOWN.add(card)) {
                LOGGER.warn("There is no valid title card {} (reported once)", card);
            }
            return;
        }
        if (!ProsceniumConfig.titleCards()) {
            Gui gui = Minecraft.getInstance().gui;
            gui.setSubtitle(subtitle == null ? Component.empty() : subtitle);
            gui.setTitle(title);
            return;
        }
        style.queue().show(new CardQueue.Card(title, subtitle));
    }

    /**
     * Keeps the cards of a file back while something else covers the screen, such as a loading overlay. To be called once,
     * when the mod starts.
     *
     * @param card      identifier of the card
     * @param condition true while the card may not be shown and its time must not pass
     */
    public static void waitWhile(ResourceLocation card, BooleanSupplier condition) {
        COVERED.put(card, Objects.requireNonNull(condition));
    }

    /**
     * Forgets the cards of a file, shown or waiting.
     *
     * @param card identifier of the card
     */
    public static void clear(ResourceLocation card) {
        Style style = find(card);
        if (style != null) {
            style.queue().clear();
        }
    }

    // ---------------------------------------------------------------------------------------- used by the library

    /**
     * Reads every file again. A wrong one only drops itself, and the log says which field and why. Used by the library.
     *
     * @param resources resources of the game
     * @return the elements to declare
     */
    public static List<HudElement> reload(ResourceManager resources) {
        List<Style> found = new ArrayList<>();
        JsonFiles.read(resources, "proscenium/cards", "cards", "Title card", (id, text) -> {
            CardFile file = CardFile.parse(text, id.getPath(), Names.of(HudVariables::exists, HudVariables::isItem));
            HudElement element = new HudElement(id.withPrefix(PREFIX), file.name(), file.placement(), file.enlarge(),
                    context -> shown(id, context.partialTick()) != null, List.of(new CardModel(id, file)));
            found.add(new Style(id, file, element, file.queue()));
        });
        found.sort(Comparator.comparing((Style s) -> !s.file().titles().precise()).thenComparing(s -> s.id().toString()));
        styles = List.copyOf(found);
        UNKNOWN.clear();
        if (!found.isEmpty()) {
            LOGGER.info("{} title card(s) read from files", found.size());
        }
        return found.stream().map(Style::element).toList();
    }

    /** Lets time pass, once per tick while the game is not paused. Used by the library. */
    public static void tick() {
        follow();
        gameAge++;
        Style busy = gameStyle();
        for (Style style : styles) {
            if (style != busy && !covered(style.id())) {
                style.queue().tick();
            }
        }
    }

    /** Forgets everything, when the player leaves the world. Used by the library. */
    public static void clearAll() {
        styles.forEach(style -> style.queue().clear());
        gameTitle = null;
    }

    /**
     * Whether the game must leave its title undrawn. Asked by the library's own hooks.
     *
     * @return true while a card shows it
     */
    public static boolean replacesTitle() {
        follow();
        Style style = gameStyle();
        var window = Minecraft.getInstance().getWindow();
        // hidden by the player, or out of order: the title of the game comes back
        return style != null
                && Hud.bounds(style.element().id(), window.getGuiScaledWidth(), window.getGuiScaledHeight()).isPresent();
    }

    /** Shows a card to the person writing it; the sample of the file when {@code title} is null. False if there is no such card. */
    static boolean preview(ResourceLocation card, @Nullable String title) {
        Style style = find(card);
        if (style == null) {
            return false;
        }
        show(card, title == null ? style.file().sampleTitle() : Component.literal(title), style.file().sampleSubtitle());
        return true;
    }

    static Collection<ResourceLocation> ids() {
        return styles.stream().map(Style::id).toList();
    }

    private static Style find(ResourceLocation id) {
        return styles.stream().filter(s -> s.id().equals(id)).findFirst().orElse(null);
    }

    private static boolean covered(ResourceLocation id) {
        BooleanSupplier condition = COVERED.get(id);
        return condition != null && condition.getAsBoolean();
    }

    private static GuiAccessor gui() {
        return (GuiAccessor) Minecraft.getInstance().gui;
    }

    /** Notices a new title of the game. The same text sent again, as some servers do every tick, does not start over. */
    private static void follow() {
        Component title = gui().proscenium$titleTime() > 0 ? gui().proscenium$title() : null;
        if (title != null && !title.equals(gameTitle)) {
            gameAge = 0;
        }
        gameTitle = title;
    }

    /** The file that dresses the current title of the game, or null. */
    private static Style gameStyle() {
        return gameTitle == null || !ProsceniumConfig.titleCards() ? null
                : styles.stream().filter(s -> s.file().titles().fits(gameTitle)).findFirst().orElse(null);
    }

    private static Shown shown(ResourceLocation id, float partialTick) {
        follow();
        Style game = gameStyle();
        if (game != null && game.id().equals(id)) {
            float left = MovingPart.departure(game.file().parts()) - (gui().proscenium$titleTime() - partialTick);
            return new Shown(gameTitle, gui().proscenium$subtitle(), gameAge + partialTick, left < 0F ? -1F : left);
        }
        Style style = find(id);
        if (style == null || style.queue().current() == null || covered(id)) {
            return null;
        }
        CardQueue.Card card = style.queue().current();
        return new Shown(card.title(), card.subtitle(), style.queue().age(partialTick), style.queue().left(partialTick));
    }

    private record CardModel(ResourceLocation card, CardFile file) implements HudModel {
        @Override
        public String id() {
            return Layout.MODEL;
        }

        @Override
        public Component name() {
            return Component.translatable("proscenium.hud.model.custom");
        }

        @Override
        public int width(HudContext context) {
            return file.width();
        }

        @Override
        public int height(HudContext context) {
            return file.height();
        }

        @Override
        public void draw(GuiGraphics graphics, HudContext context) {
            Shown shown = context.sample()
                    ? new Shown(file.sampleTitle(), file.sampleSubtitle(), MovingPart.SETTLED, -1F)
                    : shown(card, context.partialTick());
            if (shown == null) {
                return;
            }
            String title = shown.title().getString();
            String subtitle = shown.subtitle() == null ? "" : shown.subtitle().getString();
            Function<String, Object> values = variable -> switch (variable) {
                case "card:title" -> title;
                case "card:subtitle" -> subtitle;
                default -> HudVariables.read(variable, context);
            };
            MovingPart.paint(graphics, file.parts(), new Part.Frame(values, (AbstractClientPlayer) context.player(),
                    context.minecraft().font, false), shown.age(), shown.left());
        }
    }
}
