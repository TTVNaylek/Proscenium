package fr.naylek.proscenium.speech;

import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.ProsceniumConfig;
import fr.naylek.proscenium.format.JsonFiles;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.hud.HudVariables;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * Speech bubbles above characters, described by files read from {@code assets/<namespace>/proscenium/bubbles/} and
 * {@code config/proscenium/bubbles/}. The mod says who speaks and what; the file says how it looks.
 * <p>
 * Only on the client: a mod whose characters live on the server sends its own packet. Use from the client thread.
 */
public final class SpeechBubbles {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Bubbles open at once; one more closes the farthest. */
    private static final int MOST = 4;
    /** Part of the fading done in a tick. */
    private static final float FADE = 0.25F;

    /** A character speaking. */
    static final class Talk {
        final Entity speaker;
        final ResourceLocation id;
        final BubbleFile file;
        final Speech speech;
        Component name;
        Map<String, String> values;
        /** How much of it shows, from 0 to 1: it fades out when something hides the speaker. */
        private float seen;
        private float seenBefore;
        /** Whether it was drawn in the last frame. */
        private boolean drawn;

        private Talk(Entity speaker, ResourceLocation id, BubbleFile file) {
            this.speaker = speaker;
            this.id = id;
            this.file = file;
            this.speech = file.speech();
        }

        private void look(Minecraft minecraft) {
            seenBefore = seen;
            seen = Math.clamp(seen + (inSight(minecraft, speaker) ? FADE : -FADE), 0F, 1F);
        }
    }

    private static volatile Map<ResourceLocation, BubbleFile> files = Map.of();
    private static final List<Talk> TALKS = new ArrayList<>();
    private static final Set<String> REPORTED = new HashSet<>();

    private SpeechBubbles() {}

    /**
     * Makes a character say something. If it is already speaking in the same kind of bubble, the text takes the place of the
     * other. When the player has turned the bubbles off, the text is written in their chat.
     *
     * @param bubble  identifier of the bubble: {@code yourmod:smith} is
     *                {@code assets/yourmod/proscenium/bubbles/smith.json}
     * @param speaker who speaks; nothing is shown if it is too far away
     * @param name    its name, {@code bubble:name} in the file
     * @param text    what it says, as plain text; a long one is cut into pages
     */
    public static void say(ResourceLocation bubble, Entity speaker, Component name, Component text) {
        say(bubble, speaker, name, text, Map.of());
    }

    /**
     * Same as {@link #say(ResourceLocation, Entity, Component, Component)}, with more variables for the file.
     *
     * @param bubble  identifier of the bubble
     * @param speaker who speaks; nothing is shown if it is too far away
     * @param name    its name, {@code bubble:name} in the file
     * @param text    what it says, as plain text; a long one is cut into pages
     * @param values  texts of the variables the file declares under {@code values}, without {@code bubble:}; those left out
     *                keep the text given by the file
     */
    public static void say(ResourceLocation bubble, Entity speaker, Component name, Component text, Map<String, String> values) {
        Objects.requireNonNull(speaker, "speaker");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(text, "text");
        BubbleFile file = files.get(bubble);
        if (file == null) {
            reportOnce(bubble + "", "There is no valid speech bubble {}", bubble);
            return;
        }
        for (String value : values.keySet()) {
            if (!file.values().containsKey(value)) {
                reportOnce(bubble + " " + value, "Speech bubble {} does not declare the value {}", bubble, value);
            }
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !near(minecraft, speaker, file)) {
            return;
        }
        if (!ProsceniumConfig.speechBubbles()) {
            minecraft.gui.getChat().addMessage(Component.translatable("chat.type.text", name, text));
            return;
        }
        Talk talk = find(speaker);
        if (talk == null || talk.file != file) {
            TALKS.removeIf(t -> t.speaker == speaker);
            if (!makeRoom(minecraft, speaker)) {
                return;
            }
            talk = new Talk(speaker, bubble, file);
            talk.seen = talk.seenBefore = inSight(minecraft, speaker) ? 1F : 0F;
            TALKS.add(talk);
        }
        talk.name = name;
        talk.values = Map.copyOf(values);
        talk.speech.say(minecraft.font.getSplitter().splitLines(text, file.text().wrap(), Style.EMPTY).stream()
                .map(FormattedText::getString).toList());
    }

    /**
     * Goes on with what a character is saying: completes the page being written, then turns it. To be called when the player
     * clicks on the character, for instance.
     *
     * @param speaker who speaks
     * @return false when there is nothing left to show, or when it is not speaking: what comes next is up to the mod
     */
    public static boolean advance(Entity speaker) {
        Talk talk = find(speaker);
        return talk != null && talk.speech.advance();
    }

    /**
     * Takes the bubble of a character away.
     *
     * @param speaker who speaks
     */
    public static void close(Entity speaker) {
        Talk talk = find(speaker);
        if (talk != null) {
            talk.speech.close();
        }
    }

    // ---------------------------------------------------------------------------------------- used by the library

    /**
     * Reads every file again. A wrong one only drops itself, and the log says which field and why. Used by the library.
     *
     * @param resources resources of the game
     */
    public static void reload(ResourceManager resources) {
        Map<ResourceLocation, BubbleFile> found = new TreeMap<>();
        JsonFiles.read(resources, "proscenium/bubbles", "bubbles", "Speech bubble",
                (id, text) -> found.put(id, BubbleFile.parse(text, Names.of(HudVariables::exists, HudVariables::isItem))));
        files = Map.copyOf(found);
        clearAll();
        REPORTED.clear();
        if (!found.isEmpty()) {
            LOGGER.info("{} speech bubble(s) read from files", found.size());
        }
    }

    /** Lets time pass, once per tick while the game is not paused. Used by the library. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        TALKS.removeIf(talk -> {
            if (minecraft.player == null || talk.speaker.isRemoved() || talk.speaker.level() != minecraft.level
                    || !ProsceniumConfig.speechBubbles()) {
                return true;
            }
            if (!near(minecraft, talk.speaker, talk.file)) {
                talk.speech.close();
            }
            talk.look(minecraft);
            return !talk.speech.tick();
        });
    }

    /** Forgets everything, when the player leaves the world. Used by the library. */
    public static void clearAll() {
        TALKS.clear();
    }

    /**
     * Draws the bubbles, once the world is drawn. Used by the library.
     *
     * @param camera      camera of the frame
     * @param projection  projection of the world
     * @param partialTick time since the last tick
     */
    public static void render(Camera camera, Matrix4f projection, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (TALKS.isEmpty() || minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        // the nearest one last, over the others
        List<Talk> talks = TALKS.stream().filter(talk -> talk.speaker.level() == minecraft.level)
                .sorted(Comparator.comparingDouble((Talk talk) -> -talk.speaker.position().distanceToSqr(camera.getPosition()))).toList();
        BubbleRenderer.inFront(minecraft, talks.size(), rank -> {
            Talk talk = talks.get(rank);
            talk.drawn = false;
            float seen = Mth.lerp(partialTick, talk.seenBefore, talk.seen);
            try {
                talk.drawn = seen > 0F && BubbleRenderer.draw(minecraft, talk, camera, projection, seen, partialTick);
            } catch (RuntimeException e) {
                if (REPORTED.add("draw " + talk.id)) {
                    LOGGER.error("Speech bubble {} could not be drawn (reported once)", talk.id, e);
                }
            }
        });
    }

    /**
     * Whether the name the game writes above an entity gives way to its bubble. Used by the library.
     *
     * @param entity any entity
     * @return true as long as its bubble is drawn: not when a wall hides it
     */
    public static boolean hidesName(Entity entity) {
        return !TALKS.isEmpty() && ProsceniumConfig.speechBubbles() && !Minecraft.getInstance().options.hideGui
                && TALKS.stream().anyMatch(talk -> talk.speaker == entity && talk.drawn);
    }

    static Collection<ResourceLocation> ids() {
        return files.keySet();
    }

    private static Talk find(Entity speaker) {
        return TALKS.stream().filter(talk -> talk.speaker == speaker && !talk.speech.leaving()).findFirst().orElse(null);
    }

    private static boolean near(Minecraft minecraft, Entity speaker, BubbleFile file) {
        return minecraft.player.distanceToSqr(speaker) <= (double) file.distance() * file.distance();
    }

    /** Closes the farthest bubble when there are too many; false when the new speaker is the farthest. */
    private static boolean makeRoom(Minecraft minecraft, Entity speaker) {
        List<Talk> open = TALKS.stream().filter(talk -> !talk.speech.leaving()).toList();
        if (open.size() < MOST) {
            return true;
        }
        Talk farthest = Collections.max(open, Comparator.comparingDouble(talk -> minecraft.player.distanceToSqr(talk.speaker)));
        if (minecraft.player.distanceToSqr(speaker) >= minecraft.player.distanceToSqr(farthest.speaker)) {
            return false;
        }
        farthest.speech.close();
        return true;
    }

    /** Whether the camera sees the face, a side of the head or the body of an entity. Water and glass hide nothing. */
    private static boolean inSight(Minecraft minecraft, Entity speaker) {
        Vec3 from = minecraft.gameRenderer.getMainCamera().getPosition();
        Vec3 eyes = speaker.getEyePosition();
        Vec3 side = eyes.subtract(from).cross(new Vec3(0.0, 1.0, 0.0)).normalize().scale(speaker.getBbWidth() * 0.5);
        return Stream.of(eyes, eyes.add(side), eyes.subtract(side), speaker.getBoundingBox().getCenter())
                .anyMatch(to -> minecraft.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, speaker))
                        .getType() == HitResult.Type.MISS);
    }

    private static void reportOnce(String key, String message, Object... values) {
        if (REPORTED.add(key)) {
            LOGGER.warn(message + " (reported once)", values);
        }
    }
}
