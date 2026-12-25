package fr.naylek.proscenium.moment;

import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.ProsceniumConfig;
import fr.naylek.proscenium.format.JsonFiles;
import fr.naylek.proscenium.format.Layout;
import fr.naylek.proscenium.format.MovingPart;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.format.Part;
import fr.naylek.proscenium.hud.Anchor;
import fr.naylek.proscenium.hud.Box;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.hud.HudContext;
import fr.naylek.proscenium.hud.HudElement;
import fr.naylek.proscenium.hud.HudModel;
import fr.naylek.proscenium.hud.HudVariables;
import fr.naylek.proscenium.hud.Placement;
import fr.naylek.proscenium.mixin.BossHealthOverlayAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import org.slf4j.Logger;

/**
 * Boss bars dressed by files, read from {@code assets/<namespace>/proscenium/bossbars/} and
 * {@code config/proscenium/bossbars/}. Used by the library itself; mods have nothing to call here: they send the ordinary boss
 * bar of the game.
 */
public final class BossBars {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Start of the path of the elements, so that a bar and an element of the HUD can share a name. */
    private static final String PREFIX = "bossbar/";
    /** Distance from the {@code y} the game gives to a bar up to the top of its name. */
    private static final int ABOVE = 9;
    /** Height the game gives to a bar, name and gap included. */
    private static final int GAME_HEIGHT = 19;
    private static final int FIRST_TOP = 3;
    private static final int GAP = 4;

    /** A file and the element that stands for it, declared to the {@link Hud} when the file has a place of its own. */
    private record Style(BarFile file, HudElement element) {
        boolean inColumn() {
            return file.placement() == null;
        }
    }

    /** A bar of the game, followed until its departure is over. */
    private static final class Followed {
        private final LerpingBossEvent event;
        private final BarState state;
        private Style style;
        private int top;

        private Followed(LerpingBossEvent event) {
            this.event = event;
            state = new BarState(event.getProgress());
        }
    }

    /** The most precise first. */
    private static volatile List<Style> styles = List.of();
    private static final Map<UUID, Followed> FOLLOWED = new LinkedHashMap<>();
    /** Where the column of the bars still there ends: one that leaves is only drawn below it. */
    private static int columnEnd;

    private BossBars() {}

    /**
     * Reads every file again. A wrong one only drops itself, and the log says which field and why.
     *
     * @param resources resources of the game
     * @return the elements of the files that have a place of their own
     */
    public static List<HudElement> reload(ResourceManager resources) {
        List<Style> found = new ArrayList<>();
        JsonFiles.read(resources, "proscenium/bossbars", "bossbars", "Boss bar", (id, text) -> {
            BarFile file = BarFile.parse(text, id.getPath(), Names.of(HudVariables::exists, HudVariables::isItem));
            found.add(new Style(file, element(id.withPrefix(PREFIX), file)));
        });
        found.sort(Comparator.comparing((Style s) -> s.file().match(), BarFile.Match.PRECISION)
                .thenComparing(s -> s.element().id().toString()));
        styles = List.copyOf(found);
        if (!found.isEmpty()) {
            LOGGER.info("{} boss bar(s) read from files", found.size());
        }
        return found.stream().filter(s -> !s.inColumn()).map(Style::element).toList();
    }

    /**
     * Whether some files dress boss bars, those installed from the showcase left aside.
     *
     * @return true if there is at least one
     */
    public static boolean hasFiles() {
        return styles.stream().anyMatch(s -> !s.element().id().getPath().startsWith(PREFIX + "demo_"));
    }

    private static HudElement element(ResourceLocation id, BarFile file) {
        Placement placement = file.placement() != null ? file.placement()
                : new Placement(Anchor.TOP, 0, 0, 1F, Layout.MODEL, true);
        return new HudElement(id, file.name(), placement, file.enlarge(), context -> !using(id).isEmpty(),
                List.of(new BarModel(file, () -> using(id), id)));
    }

    /** The bars dressed by a file, in the order of the game. */
    private static List<Followed> using(ResourceLocation id) {
        return FOLLOWED.values().stream().filter(f -> f.style != null && f.style.element().id().equals(id)).toList();
    }

    private static Style styleOf(BossEvent event) {
        return !ProsceniumConfig.bossBars() ? null
                : styles.stream().filter(s -> s.file().match().fits(event)).findFirst().orElse(null);
    }

    private static Followed follow(LerpingBossEvent event) {
        Followed followed = FOLLOWED.get(event.getId());
        if (followed == null || followed.event != event) {
            followed = new Followed(event);
            FOLLOWED.put(event.getId(), followed);
        }
        followed.style = styleOf(event);
        return followed;
    }

    /** Follows the bars of the game, once per tick while it is not paused. */
    public static void tick() {
        Map<UUID, LerpingBossEvent> events =
                ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.getBossOverlay()).proscenium$events();
        int top = FIRST_TOP;
        for (LerpingBossEvent event : events.values()) {
            Followed followed = follow(event);
            top += followed.style == null ? GAME_HEIGHT
                    : followed.style.inColumn() ? followed.style.file().height() + GAP : 0;
        }
        columnEnd = top;
        for (Iterator<Followed> all = FOLLOWED.values().iterator(); all.hasNext();) {
            Followed followed = all.next();
            if (!events.containsKey(followed.event.getId())) {
                followed.state.leave();
            }
            followed.state.tick(followed.event.getProgress());
            if (followed.state.leaving() && (followed.style == null
                    || followed.state.gone(MovingPart.departure(followed.style.file().parts())))) {
                all.remove();
            }
        }
    }

    /** Forgets every bar, when the player leaves the world. */
    public static void clear() {
        FOLLOWED.clear();
    }

    /**
     * Draws a bar of the game's column if a file dresses it.
     *
     * @param graphics drawing surface
     * @param event    the bar
     * @param y        where the game would draw its bar, under the name
     * @return the height it takes in the column, 0 when it has a place elsewhere, or -1 when the game must draw it
     */
    public static int dress(GuiGraphics graphics, BossEvent event, int y) {
        if (!(event instanceof LerpingBossEvent bar) || Minecraft.getInstance().player == null) {
            return -1;
        }
        Followed followed = follow(bar);
        Style style = followed.style;
        if (style == null) {
            return -1;
        }
        if (!style.inColumn()) {
            // hidden by the player, or out of order: the bar of the game comes back
            return Hud.bounds(style.element().id(), graphics.guiWidth(), graphics.guiHeight()).isPresent() ? 0 : -1;
        }
        followed.top = y - ABOVE;
        return column(graphics, followed) ? style.file().height() + GAP : -1;
    }

    /**
     * Draws the bars of the column that are leaving: the game has already forgotten them.
     *
     * @param graphics drawing surface
     */
    public static void renderLeaving(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        for (Followed followed : FOLLOWED.values()) {
            if (followed.state.leaving() && followed.style != null && followed.style.inColumn() && followed.top >= columnEnd) {
                column(graphics, followed);
            }
        }
    }

    private static boolean column(GuiGraphics graphics, Followed followed) {
        Minecraft minecraft = Minecraft.getInstance();
        HudElement element = followed.style.element();
        BarFile file = followed.style.file();
        HudContext context = new HudContext(minecraft, minecraft.player,
                minecraft.getTimer().getGameTimeDeltaPartialTick(false), false);
        if (Hud.layout(element, element.defaults(), context, graphics.guiWidth(), graphics.guiHeight()).isEmpty()) {
            return false;
        }
        Box box = new Box((graphics.guiWidth() - file.width()) / 2, followed.top, file.width(), file.height());
        Hud.draw(graphics, element, new BarModel(file, () -> List.of(followed), null), box, 1F, context);
        return true;
    }

    /** Draws the bars it is given, one after the other away from the edge of the screen. {@code own} is null in the column. */
    private record BarModel(BarFile file, Supplier<List<Followed>> bars, ResourceLocation own) implements HudModel {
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
            if (context.sample()) {
                String name = file.match().names().stream().sorted().findFirst()
                        .map(key -> Component.translatable(key).getString()).orElseGet(() -> file.name().getString());
                paint(graphics, context, BarState.sample(), name, file.match().color() == null ? "purple" : file.match().color());
                return;
            }
            int step = file.height() + GAP;
            boolean up = own != null && Hud.placement(own).anchor().fy() == 1F;
            int offset = 0;
            for (Followed bar : bars.get()) {
                // the game stops its own column at a third of the screen
                if (offset > 0 && offset + step > graphics.guiHeight() / 3) {
                    break;
                }
                graphics.pose().pushPose();
                graphics.pose().translate(0F, up ? -offset : offset, 0F);
                paint(graphics, context, bar.state, bar.event.getName().getString(), bar.event.getColor().getName());
                graphics.pose().popPose();
                offset += step;
            }
        }

        private void paint(GuiGraphics graphics, HudContext context, BarState state, String name, String color) {
            float partial = context.sample() ? 0F : context.partialTick();
            Function<String, Object> values = variable -> switch (variable) {
                case "boss:name" -> name;
                case "boss:progress" -> (double) state.progress();
                case "boss:percent" -> (double) state.percent();
                case "boss:trail" -> (double) state.trail(partial);
                case "boss:hit" -> (double) state.hit(partial);
                case "boss:color" -> color;
                default -> HudVariables.read(variable, context);
            };
            // follows the "Distortion Effects" option of the game
            float strength = file.shake() * state.hit(partial)
                    * context.minecraft().options.screenEffectScale().get().floatValue();
            graphics.pose().pushPose();
            graphics.pose().translate(Mth.sin(state.age(partial) * 2.7F) * strength,
                    Mth.cos(state.age(partial) * 3.9F) * strength * 0.5F, 0F);
            // not "sample" for the parts: here the conditions are worth following in the editor too
            MovingPart.paint(graphics, file.parts(), new Part.Frame(values, (AbstractClientPlayer) context.player(),
                    context.minecraft().font, false), state.age(partial), state.left(partial));
            graphics.pose().popPose();
        }
    }
}
