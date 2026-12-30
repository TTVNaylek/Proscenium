package fr.naylek.proscenium.capture;

import com.google.gson.Gson;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.naylek.proscenium.ParallaxBackground;
import fr.naylek.proscenium.TitleScreens;
import fr.naylek.proscenium.TitleTheme;
import fr.naylek.proscenium.hud.custom.CustomHud;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.hud.editor.HudEditorScreen;
import fr.naylek.proscenium.moment.TitleCards;
import fr.naylek.proscenium.platform.Platform;
import fr.naylek.proscenium.screen.ActionSpec;
import fr.naylek.proscenium.screen.ScreenActions;
import fr.naylek.proscenium.screen.ScreenHandle;
import fr.naylek.proscenium.screen.ScreenLists;
import fr.naylek.proscenium.speech.SpeechBubbles;
import java.io.File;
import java.io.Reader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TimeSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plays through the showcase like a player would, by pressing its buttons, and writes stills, frame sequences and a report
 * to the folder given by {@code -Dproscenium.capture=<folder>}, then closes the game. It only uses what the screens expose
 * to anyone, so it lives outside the mod.
 */
public final class Capture {
    private static final Logger LOGGER = LoggerFactory.getLogger("proscenium-capture");
    private static final String FOLDER = System.getProperty("proscenium.capture");
    private static final String WORLD = "Proscenium Capture";
    private static final List<String> REPORT = new ArrayList<>();
    /** Start of the scripted pointer path, or 0 when the real pointer is left alone. */
    private static volatile long pointerAt;
    /** Title of the showcase the script expects ("5/6  Sky islands"), or null while it does not watch. */
    private static volatile String expected;
    /** Last time the script itself pressed a button. */
    private static volatile long pressedAt;

    private Capture() {}

    private record Index(List<String> scenes, List<String> demoHud) {}

    /** Starts the script on its own thread; does nothing without the property. */
    public static void start() {
        if (FOLDER == null) {
            return;
        }
        ScreenActions.register(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "note"),
                ActionSpec.none().required("text", ActionSpec.Type.TEXT).optional("times", ActionSpec.Type.NUMBER),
                c -> ACTIONS.add(c.arguments().get("text").getAsString() + " x" + c.arguments().get("times").getAsInt()));
        ScreenActions.register(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "fail"), c -> {
            throw new IllegalStateException("on purpose, for the checks");
        });
        ScreenLists.register(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "offers"),
                ScreenLists.columns().text("name").item("cost").item("result").number("left"), c -> OFFERS.stream()
                        .map(o -> ScreenLists.row(o.name()).set("name", o.name()).set("cost", new ItemStack(o.cost(), o.price()))
                                .set("result", new ItemStack(o.result())).set("left", LEFT.getOrDefault(o.name(), 2))).toList());
        ScreenLists.register(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "nothing"),
                ScreenLists.columns().text("name"), c -> List.of());
        ScreenActions.register(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "trade"), ActionSpec.none(), c -> {
            ACTIONS.add(c.screen().selected("offers"));
            LEFT.merge(c.screen().selected("offers"), 1, (left, one) -> left - one);
        });
        ScreenLists.register(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "relics"),
                ScreenLists.columns().text("name").item("icon").number("open"), c -> RELICS.stream().map(name -> ScreenLists.row(name)
                        .set("name", "The " + name).set("icon", new ItemStack(Items.AMETHYST_SHARD)).set("open", name.equals("moon") ? 0 : 1))
                        .toList());
        ScreenActions.register(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "relic"), c -> {
            ACTIONS.add(c.screen().selected("relic"));
            RELICS.clear();
        });
        Thread thread = new Thread(() -> {
            try {
                // the one of the run before would pass for this one after a crash
                Files.deleteIfExists(Path.of(FOLDER, "report.txt"));
                script();
                note("RESULT: finished");
            } catch (Throwable e) {
                LOGGER.error("Capture failed", e);
                note("RESULT: FAILED, " + e);
            }
            try {
                Files.write(Path.of(FOLDER, "report.txt"), REPORT, StandardCharsets.UTF_8);
            } catch (Exception e) {
                LOGGER.error("No report", e);
            }
            Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }, "proscenium-capture");
        thread.setDaemon(true);
        thread.start();
    }

    private static void note(String line) {
        LOGGER.info(line);
        REPORT.add(line);
    }

    private static void check(String what, boolean ok) {
        note((ok ? "ok    " : "FAIL  ") + what);
    }

    // ------------------------------------------------------------------------------------------------ script
    private static void script() throws Exception {
        new File(FOLDER, "screenshots").mkdirs();
        while (Minecraft.getInstance() == null || Minecraft.getInstance().getWindow() == null) {
            Thread.sleep(200);
        }
        Minecraft mc = Minecraft.getInstance();
        // a fresh game folder opens on the accessibility welcome, and an unfocused window would pause the world
        for (int i = 0; i < 1800 && !call(() -> mc.screen != null && mc.getOverlay() == null); i++) {
            Thread.sleep(100);
        }
        run(() -> {
            mc.options.pauseOnLostFocus = false;
            mc.options.onboardAccessibility = false;
            // its hints would stand in the corner of the pictures
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            if (!mc.screen.getClass().getName().startsWith("fr.naylek.proscenium.")) {
                mc.setScreen(new TitleScreen());
            }
        });
        waitFor(() -> mc.screen != null && mc.screen.getClass().getName().startsWith("fr.naylek.proscenium.")
                && mc.getOverlay() == null, 60);
        run(() -> {
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
        });
        Thread.sleep(1500);
        if (!mc.screen.getClass().getSimpleName().equals("ShowcaseScreen")) {
            // a modpack's own title screen, set in the config file: one still is enough
            Thread.sleep(4000);
            still("modpack-title");
            check("title screen from the config file is a " + mc.screen.getClass().getSimpleName(),
                    mc.screen.getClass().getSimpleName().equals("ThemedTitleScreen"));
            return;
        }
        if (Boolean.getBoolean("proscenium.capture.screens")) {
            enterWorld(mc);
            screens(mc);
            return;
        }
        if (Boolean.getBoolean("proscenium.capture.choices")) {
            enterWorld(mc);
            choices(mc);
            return;
        }
        if (Boolean.getBoolean("proscenium.capture.menus")) {
            menus(mc);
            enterWorld(mc);
            worldMenus(mc);
            return;
        }
        if (Boolean.getBoolean("proscenium.capture.moments")) {
            enterWorld(mc);
            moments(mc);
            return;
        }
        if (Boolean.getBoolean("proscenium.capture.speech")) {
            enterWorld(mc);
            speech(mc);
            return;
        }
        if (Boolean.getBoolean("proscenium.capture.opening")) {
            opening(mc);
            sceneries(mc);
            return;
        }
        Index index = index(mc);
        check("showcase lists " + index.scenes().size() + " scenes", index.scenes().size() == 6);
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(800);
        note("info  window is " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight()
                + (mc.getWindow().getWidth() == 1280 ? "" : " (the window manager decides its size: stills are not 1280x720)"));
        watch(mc);
        startPointer(mc);
        // one step forward and one back: the first scene plays its entrance again
        press(mc, ">");
        Thread.sleep(150);
        press(mc, "<");
        String template = text("proscenium.showcase.template");
        for (int i = 0; i < index.scenes().size(); i++) {
            String name = index.scenes().get(i);
            expect(mc, index, i);
            frames("intro-" + name, 20, 4500);
            Thread.sleep(1500);
            still("scene-" + (i + 1) + "-" + name);
            frames("loop-" + name, 15, 4000);
            cost(mc, name);
            expect(mc, index, i);
            Path pack = mc.getResourcePackDirectory().resolve("mytitle-" + name);
            deleteTree(pack);
            press(mc, template);
            Thread.sleep(300);
            check("template of " + name + " written with its theme and images",
                    Files.exists(pack.resolve("assets/mytitle/ui/title.json")) && Files.exists(pack.resolve("README.txt"))
                    && Files.exists(pack.resolve("assets/mytitle/textures/title/logo.png"))
                    && Files.exists(pack.resolve("assets/mytitle/textures/gui/sprites/title/button.png")));
            if (i == 0) {
                still("template-export");
                press(mc, text("proscenium.showcase.hud.off"));
                Thread.sleep(400);
                still("demo-hud-installed");
                check("demo HUD files are in config/proscenium/elements",
                        Files.exists(mc.gameDirectory.toPath().resolve("config/proscenium/elements/demo_vitals.json")));
            }
            expected = null;
            press(mc, ">");
            Thread.sleep(200);
        }
        vanillaCost(mc);
        menus(mc);
        smallWindow(mc, index);
        storeShots(mc, index);
        pointerAt = 0L;
        world(mc);
        // back at the menu, the demo HUD comes off again
        run(() -> {
            mc.level.disconnect();
            mc.disconnect();
            mc.setScreen(new TitleScreen());
        });
        waitFor(() -> mc.screen != null && mc.screen.getClass().getSimpleName().equals("ShowcaseScreen"), 60);
        Thread.sleep(800);
        press(mc, text("proscenium.showcase.hud.on"));
        Thread.sleep(400);
        check("demo HUD removed from the config folder",
                !Files.exists(mc.gameDirectory.toPath().resolve("config/proscenium/elements/demo_vitals.json")));
    }

    /**
     * The three column sides in a small window. The switcher is back on the first scene when this starts: the centred,
     * right and left columns are scenes 1, 3 and 5.
     */
    private static void smallWindow(Minecraft mc, Index index) throws Exception {
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 854, 480));
        Thread.sleep(800);
        if (mc.getWindow().getWidth() != 854) {
            note("skip  small window: the window manager kept " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
            return;
        }
        for (int i = 0; i < index.scenes().size(); i++) {
            expect(mc, index, i);
            if (i % 2 == 0) {
                Thread.sleep(2500);
                still("small-" + index.scenes().get(i));
            }
            expected = null;
            press(mc, ">");
            Thread.sleep(200);
        }
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(800);
    }

    /**
     * Each scene as a modpack would show it: through {@link TitleScreens#use}, so without the panel of the showcase, in a
     * full HD window when the window manager allows it. These are the pictures of the store pages.
     */
    private static void storeShots(Minecraft mc, Index index) throws Exception {
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1920, 1080));
        Thread.sleep(1200);
        note("info  store pictures at " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
        // the interface scale a player gets on a full HD screen
        run(() -> {
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
        });
        for (String name : index.scenes()) {
            TitleScreens.use(ResourceLocation.fromNamespaceAndPath("proscenium", "showcase/" + name + ".json"));
            run(() -> mc.setScreen(new TitleScreen()));
            Thread.sleep(7000);
            still("store-" + name);
        }
        TitleScreens.use(null);
        run(() -> mc.setScreen(new TitleScreen()));
        run(() -> {
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
        });
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(1500);
    }

    /** Something to do on the render thread before each picture of a film, given the seconds since its start. */
    private interface Step {
        void at(double seconds) throws Exception;
    }

    /**
     * Pictures taken at an even pace: the clock of the game moves by {@code step} ms per picture, however long a picture takes.
     * Taken by {@link #frames}, the gaps between pictures would vary. Scenes repeat every hour of that clock, so starting at a
     * given second of the hour, each run shows the same thing.
     */
    private static void film(Minecraft mc, String name, int count, int step, int second, Step first, Step each) throws Exception {
        File folder = new File(FOLDER, "screenshots/" + name);
        deleteTree(folder.toPath());
        folder.mkdirs();
        TimeSource.NanoTimeSource real = Util.timeSource;
        AtomicLong millis = new AtomicLong((System.nanoTime() / 3_600_000_000_000L + 2) * 3_600_000L + second * 1000L);
        try {
            run(() -> {
                Util.timeSource = () -> millis.get() * 1_000_000L;
                perform(first, 0);
            });
            for (int i = 0; i < count; i++) {
                String file = name + "/" + String.format("%04d", i) + ".png";
                double seconds = i * step / 1000.0;
                CompletableFuture<Void> drawn = new CompletableFuture<>();
                run(() -> {
                    perform(each, seconds);
                    // called once the frame that follows is drawn
                    RenderSystem.recordRenderCall(() -> {
                        Screenshot.grab(new File(FOLDER), file, mc.getMainRenderTarget(), message -> {});
                        millis.addAndGet(step);
                        drawn.complete(null);
                    });
                });
                drawn.get(20, TimeUnit.SECONDS);
            }
        } finally {
            run(() -> Util.timeSource = real);
        }
        // the pictures are written by another thread
        for (int i = 0; i < 100 && folder.list().length < count; i++) {
            Thread.sleep(100);
        }
        check(count + " pictures written to " + name, folder.list().length == count);
    }

    private static void perform(Step step, double seconds) {
        try {
            step.at(seconds);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** The first scene opening, for the GIF of the store pages. */
    private static void opening(Minecraft mc) throws Exception {
        Field x = MouseHandler.class.getDeclaredField("xpos");
        Field y = MouseHandler.class.getDeclaredField("ypos");
        Field faded = Class.forName("fr.naylek.proscenium.ThemedTitleScreen").getDeclaredField("faded");
        for (Field field : List.of(x, y, faded)) {
            field.setAccessible(true);
        }
        TitleScreens.use(ResourceLocation.fromNamespaceAndPath("proscenium", "showcase/festival.json"));
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(800);
        // at 14 s, the dragon flies right of the title
        film(mc, "opening", 480, 10, 14, start -> {
            // the entrance of the title and buttons plays, without the fade from black: a store shows the first picture
            faded.setBoolean(null, false);
            mc.setScreen(new TitleScreen());
            faded.setBoolean(null, true);
        }, t -> {
            // rests under the buttons, then glides up to the first one
            double glide = Math.max(0, Math.min(1, (t - 1.5) / 1.7));
            x.setDouble(mc.mouseHandler, mc.getWindow().getScreenWidth() * 0.5);
            y.setDouble(mc.mouseHandler, mc.getWindow().getScreenHeight() * (0.93 - 0.50 * glide * glide * (3 - 2 * glide)));
        });
        TitleScreens.use(null);
    }

    /** The six sceneries without their menus, two pixels of the window for one of the artwork: the banner of the store page. */
    private static void sceneries(Minecraft mc) throws Exception {
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1024, 576));
        Thread.sleep(800);
        for (String name : index(mc).scenes()) {
            TitleTheme theme = call(() -> TitleTheme.load(ResourceLocation.fromNamespaceAndPath("proscenium", "showcase/" + name + ".json")).orElseThrow());
            film(mc, "scenery-" + name, 110, 33, 14, start -> mc.setScreen(new Screen(Component.empty()) {
                @Override
                public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                    ParallaxBackground.render(graphics, theme.background(), width, height, 0, 0);
                }
            }), t -> {});
        }
        run(() -> mc.setScreen(new TitleScreen()));
    }

    private static String label(Index index, int i) {
        return Component.translatable("proscenium.showcase.scene", i + 1, index.scenes().size(),
                Component.translatable("proscenium.scene." + index.scenes().get(i))).getString();
    }

    private static String shown(Minecraft mc) throws Exception {
        return call(() -> mc.screen == null ? "" : mc.screen.getTitle().getString());
    }

    /** Checks that the showcase is on the scene the script counts on, and walks back to it if it is not. */
    private static void expect(Minecraft mc, Index index, int i) throws Exception {
        String wanted = label(index, i);
        if (!shown(mc).equals(wanted)) {
            check("showcase is on \"" + wanted + "\" (it shows \"" + shown(mc) + "\")", false);
            expected = null;
            for (int k = 0; k < index.scenes().size() && !shown(mc).equals(wanted); k++) {
                press(mc, ">");
                Thread.sleep(250);
            }
            Thread.sleep(5000);
        }
        expected = wanted;
    }

    /**
     * Watches for a scene change the script did not ask for, and says what the real mouse was doing at that moment: a
     * click of the person in front of the screen is the usual cause.
     */
    private static void watch(Minecraft mc) {
        Thread thread = new Thread(() -> {
            String reported = null;
            while (true) {
                try {
                    Thread.sleep(40);
                    String wanted = expected;
                    if (wanted == null || System.currentTimeMillis() - pressedAt < 700) {
                        reported = null;
                        continue;
                    }
                    String now = shown(mc);
                    if (!now.equals(wanted) && !now.equals(reported) && now.contains("/")) {
                        reported = now;
                        note(call(() -> {
                            long window = mc.getWindow().getWindow();
                            double[] x = new double[1];
                            double[] y = new double[1];
                            GLFW.glfwGetCursorPos(window, x, y);
                            return "FAIL  scene changed from \"" + wanted + "\" to \"" + now + "\" without the script: window focused="
                                    + (GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE) + ", real pointer at "
                                    + (int) x[0] + "," + (int) y[0] + " of " + mc.getWindow().getScreenWidth() + "x"
                                    + mc.getWindow().getScreenHeight() + ", left button down="
                                    + (GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS)
                                    + ", focused widget=" + (mc.screen.getFocused() == null ? "none" : mc.screen.getFocused().getClass().getSimpleName());
                        }));
                    }
                } catch (Exception e) {
                    return;
                }
            }
        }, "proscenium-capture-watch");
        thread.setDaemon(true);
        thread.start();
    }

    private static void deleteTree(Path folder) throws Exception {
        if (Files.exists(folder)) {
            try (var paths = Files.walk(folder)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
    }

    /** Where the player stands in the world, just above the planks. */
    private static volatile BlockPos lookout;

    /** Fills a square around the lookout, from {@code from} (negative) to its opposite, between two heights relative to it. */
    private static String around(int from, int bottom, int top, String block) {
        BlockPos p = lookout;
        return "fill " + (p.getX() + from) + " " + (p.getY() + bottom) + " " + (p.getZ() + from) + " "
                + (p.getX() - from) + " " + (p.getY() + top) + " " + (p.getZ() - from) + " " + block;
    }

    private static String stand() {
        return "tp @p " + (lookout.getX() + 0.5) + " " + lookout.getY() + " " + (lookout.getZ() + 0.5) + " 270 14";
    }

    private static IntegratedServer enterWorld(Minecraft mc) throws Exception {
        run(() -> {
            if (mc.getLevelSource().levelExists(WORLD)) {
                mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.setScreen(null));
            } else {
                LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261214L, true, false),
                        WorldPresets::createNormalWorldDimensions, mc.screen);
            }
        });
        waitFor(() -> mc.player != null && mc.level != null && mc.screen == null, 240);
        Thread.sleep(3000);
        IntegratedServer server = mc.getSingleplayerServer();
        server.submit(() -> {
            ServerLevel level = server.overworld();
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            // the seed is fixed: a cherry grove with a village and the sunrise in view, the same on each run
            BlockPos spot = new BlockPos(1659, 0, 1175);
            level.getChunk(spot);
            // a lookout above the trees, at the same height on each run: what earlier runs built does not count as ground
            BlockPos.MutableBlockPos ground = new BlockPos.MutableBlockPos(spot.getX(),
                    level.getHeight(Heightmap.Types.MOTION_BLOCKING, spot.getX(), spot.getZ()), spot.getZ());
            while (ground.getY() > level.getSeaLevel() && (level.getBlockState(ground).isAir() || level.getBlockState(ground).is(Blocks.CHERRY_PLANKS)
                    || level.getBlockState(ground).is(Blocks.GLASS) || level.getBlockState(ground).is(Blocks.WATER))) {
                ground.move(Direction.DOWN);
            }
            lookout = ground.above(7).immutable();
            player.teleportTo(level, lookout.getX() + 0.5, lookout.getY(), lookout.getZ() + 0.5, 270F, 14F);
        }).get();
        commands(server, around(-4, -1, 60, "minecraft:air"), around(-1, -1, -1, "minecraft:cherry_planks"), stand());
        commands(server, "gamerule announceAdvancements false", "gamerule naturalRegeneration false",
                "gamerule doDaylightCycle false", "time set 23200", "weather clear",
                "gamemode survival @p",
                "effect clear @p", "ride @p dismount", "kill @e[type=minecraft:horse]",
                "item replace entity @p armor.head with minecraft:iron_helmet",
                "item replace entity @p armor.chest with minecraft:diamond_chestplate[damage=180]",
                "item replace entity @p armor.legs with minecraft:iron_leggings",
                "item replace entity @p armor.feet with minecraft:golden_boots[damage=60]",
                "item replace entity @p weapon.mainhand with minecraft:diamond_sword",
                "item replace entity @p weapon.offhand with minecraft:shield",
                "item replace entity @p hotbar.1 with minecraft:bow", "item replace entity @p hotbar.2 with minecraft:cooked_beef 32",
                "item replace entity @p hotbar.3 with minecraft:torch 48", "xp set @p 17 levels", "effect give @p minecraft:instant_health 1 5");
        Thread.sleep(9000);
        return server;
    }

    private static void world(Minecraft mc) throws Exception {
        IntegratedServer server = enterWorld(mc);
        still("hud-world");
        frames("hud-world", 15, 3000);

        commands(server, "effect give @p minecraft:speed 600 1", "effect give @p minecraft:haste 600 0");
        Thread.sleep(1500);
        still("hud-effects");
        commands(server, "effect clear @p");

        // a new item in hand: the demo panel names it, the game's name above the hotbar must stay hidden
        run(() -> mc.player.getInventory().selected = 1);
        Thread.sleep(500);
        still("hud-item-name");
        run(() -> mc.player.getInventory().selected = 0);
        Thread.sleep(2500);

        // under water: the demo breath gauge, without the bubbles of the game
        commands(server, around(-2, -1, 3, "minecraft:glass hollow"), around(-1, 0, 2, "minecraft:water"));
        Thread.sleep(4000);
        still("hud-underwater");
        // the player floated: the tank is removed from where it was built, not from where the player is
        commands(server, around(-2, -1, 3, "minecraft:air"), around(-1, -1, -1, "minecraft:cherry_planks"), stand());
        Thread.sleep(2500);

        // one element standing in for every part of the vanilla HUD, on a horse: nothing of the game's HUD may be left
        Path all = mc.gameDirectory.toPath().resolve("config/proscenium/elements/demo_zz_everything.json");
        Files.writeString(all, """
                {"version": 1, "name": "Everything", "anchor": "top", "y": 60, "width": 200, "height": 10,
                 "replaces": ["health", "armor", "food", "air", "experience", "mount_health", "effects", "item_name", "hotbar"],
                 "parts": [{"type": "text", "text": "this element replaces the whole vanilla HUD", "color": "FFE060"}]}
                """);
        run(() -> CustomHud.reload(mc.getResourceManager()));
        commands(server, "execute at @p run summon minecraft:horse ~ ~ ~ {Tame:1b}",
                "ride @p mount @e[type=minecraft:horse,limit=1,sort=nearest]", "effect give @p minecraft:speed 600 1");
        Thread.sleep(2500);
        still("hud-everything-replaced");
        Files.delete(all);
        run(() -> CustomHud.reload(mc.getResourceManager()));
        Thread.sleep(1500);
        still("hud-on-horse");
        commands(server, "ride @p dismount", "kill @e[type=minecraft:horse]", "effect clear @p", stand());
        Thread.sleep(1000);

        commands(server, "damage @p 15");
        Thread.sleep(1500);
        still("hud-low-health");

        run(() -> HudEditorScreen.open(null, null));
        Thread.sleep(1200);
        still("hud-editor");
        // a click on the vitals opens their panel; "Hide" then "Save" must bring the hearts of the game back
        run(() -> {
            mc.screen.mouseClicked(60, mc.screen.height - 40, 0);
            mc.screen.mouseReleased(60, mc.screen.height - 40, 0);
        });
        Thread.sleep(600);
        still("hud-editor-selected");
        press(mc, text("proscenium.hud.hide"));
        Thread.sleep(300);
        press(mc, text("proscenium.hud.save"));
        Thread.sleep(300);
        run(() -> mc.setScreen(null));
        Thread.sleep(1500);
        still("hud-vitals-hidden");
        // and shown again, so that the next run starts from the same layout
        run(() -> HudEditorScreen.open(null, null));
        Thread.sleep(800);
        run(() -> {
            mc.screen.mouseClicked(60, mc.screen.height - 40, 0);
            mc.screen.mouseReleased(60, mc.screen.height - 40, 0);
        });
        Thread.sleep(400);
        press(mc, text("proscenium.hud.show"));
        Thread.sleep(300);
        press(mc, text("proscenium.hud.save"));
        Thread.sleep(300);
        run(() -> mc.setScreen(null));
        Thread.sleep(800);
        screens(mc);
        moments(mc);
        demoHud(mc, false);
        speech(mc);
        demoHud(mc, true);
        worldMenus(mc);
    }

    /** Puts the demo HUD aside, for the pictures it would cover, then back. */
    private static void demoHud(Minecraft mc, boolean shown) throws Exception {
        Path elements = mc.gameDirectory.toPath().resolve("config/proscenium/elements");
        Path aside = elements.resolveSibling("elements-aside");
        if (Files.exists(shown ? aside : elements)) {
            deleteTree(shown ? elements : aside);
            Files.move(shown ? aside : elements, shown ? elements : aside);
        }
        run(() -> {
            CustomHud.reload(mc.getResourceManager());
            mc.gui.getChat().clearMessages(false);
        });
        Thread.sleep(300);
    }

    // ------------------------------------------------------------------------------------------------ boss bars and cards
    private static ResourceLocation custom(String path) {
        return ResourceLocation.fromNamespaceAndPath("custom", path);
    }

    /** Whether an element of the HUD has something to show. */
    private static boolean there(Minecraft mc, String element) throws Exception {
        return call(() -> Hud.bounds(custom(element), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight())
                .isPresent());
    }

    /** Files of this part only, next to the demonstration ones of the showcase. */
    private static void moments(Minecraft mc) throws Exception {
        IntegratedServer server = mc.getSingleplayerServer();
        Path config = mc.gameDirectory.toPath().resolve("config/proscenium");
        Map<Path, String> files = new java.util.LinkedHashMap<>();
        for (String demo : List.of("bossbars/every_boss", "cards/every_title")) {
            String text;
            try (var in = mc.getResourceManager().open(ResourceLocation.fromNamespaceAndPath("proscenium", "showcase/" + demo + ".json"))) {
                text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            files.put(config.resolve(demo.replace("/", "/demo_") + ".json"), text);
            if (demo.startsWith("bossbars")) {
                String own = "\"anchor\": \"bottom\",\\s*\"y\": -52,";
                // the bars of the column; what is neither red nor named stays the game's
                files.put(config.resolve("bossbars/demo_every_boss.json"),
                        text.replaceFirst(own, "\"match\": { \"color\": \"red\" },"));
                files.put(config.resolve("bossbars/demo_own_place.json"), text.replaceFirst("\"anchor\"", "\"match\": { \"name\": \"Keeper\" }, \"anchor\""));
            } else {
                files.put(config.resolve("cards/demo_guardian.json"),
                        text.replace("\"titles\": true,", "").replace("\"y\": -56,", "\"y\": 40,"));
            }
        }
        files.put(config.resolve("bossbars/demo_wrong.json"), "{\"version\":1,\"width\":9,\"height\":9,\"y\":4,\"parts\":[]}");
        for (var file : files.entrySet()) {
            Files.createDirectories(file.getKey().getParent());
            Files.writeString(file.getKey(), file.getValue());
        }
        run(() -> CustomHud.reload(mc.getResourceManager()));

        double before = frameCost(mc, null);
        commands(server, "bossbar add check:column \"Ancient Warden\"", "bossbar set check:column color red",
                "bossbar set check:column players @a", "bossbar set check:column value 100");
        frames("bar-enter", 20, 1600);
        still("bar-column");
        double with = frameCost(mc, null);
        note(String.format(Locale.ROOT, "cost  a dressed boss bar: %.3f ms per frame (%.3f without)", with, before));
        commands(server, "bossbar set check:column value 55");
        frames("bar-hit", 20, 1800);
        commands(server, "bossbar set check:column visible false", "bossbar add check:keeper \"Keeper\"",
                "bossbar set check:keeper players @a", "bossbar set check:keeper value 62",
                "title @a subtitle \"The river is lit for you\"", "title @a title \"Lantern Night\"");
        Thread.sleep(2000);
        commands(server, "bossbar set check:keeper value 40");
        Thread.sleep(450);
        still("moments-both");
        commands(server, "title @a clear", "bossbar set check:column visible true");
        commands(server, "bossbar add check:game \"Nobody dresses me\"", "bossbar set check:game players @a",
                "bossbar set check:game value 70",
                "bossbar add check:second \"A second warden with a name far too long for the width of its bar\"",
                "bossbar set check:second color red", "bossbar set check:second players @a", "bossbar set check:second value 80");
        Thread.sleep(1800);
        still("bar-four");
        check("a bar with an anchor is an element of the HUD", there(mc, "bossbar/demo_own_place"));
        check("a wrong boss bar file only drops itself", !there(mc, "bossbar/demo_wrong"));
        setting("bossBars", false);
        Thread.sleep(300);
        still("bar-off");
        check("bossBars = false gives the bars back to the game", !there(mc, "bossbar/demo_own_place"));
        setting("bossBars", true);
        commands(server, "bossbar remove check:game", "bossbar remove check:second", "bossbar remove check:keeper");
        Thread.sleep(1500);
        check("a bar that is gone leaves its place", !there(mc, "bossbar/demo_own_place"));
        commands(server, "bossbar remove check:column");
        frames("bar-leave", 20, 900);
        still("bar-gone");
        // a real boss: its name is a translation key, whatever the language
        Files.writeString(config.resolve("bossbars/demo_own_place.json"), files.get(config.resolve("bossbars/demo_own_place.json"))
                .replace("Keeper", "entity.minecraft.wither"));
        run(() -> CustomHud.reload(mc.getResourceManager()));
        commands(server, "difficulty easy", "execute at @p run summon minecraft:wither ~20 ~2 ~ {NoAI:1b}");
        Thread.sleep(2500);
        check("the wither is known by its key", there(mc, "bossbar/demo_own_place"));
        still("bar-wither");
        commands(server, "tp @e[type=minecraft:wither] ~ -200 ~", "kill @e[type=minecraft:wither]", "difficulty peaceful");
        Thread.sleep(1500);

        // the titles of the game
        commands(server, "title @a times 10 50 15", "title @a subtitle \"The river is lit for you\"",
                "title @a title \"Lantern Night\"");
        frames("card-enter", 20, 1300);
        check("a title of the game becomes a card", there(mc, "card/demo_every_title") && call(TitleCards::replacesTitle));
        still("card-title");
        note(String.format(Locale.ROOT, "cost  a title card: %.3f ms per frame", frameCost(mc, null)));
        frames("card-leave", 20, 2600);
        check("the card goes away with the title", !there(mc, "card/demo_every_title"));
        commands(server, "title @a subtitle \"\"", "title @a title \"First\"");
        Thread.sleep(700);
        commands(server, "title @a title \"A second title, much longer than the first one and than the card\"");
        Thread.sleep(1000);
        still("card-second");
        commands(server, "title @a clear");
        Thread.sleep(200);
        check("/title clear removes the card", !there(mc, "card/demo_every_title"));
        commands(server, "title @a reset");
        // the cards of a mod
        run(() -> {
            TitleCards.show(custom("demo_guardian"), Component.literal("The Warden"), Component.literal("Keeper of the gate"));
            TitleCards.show(custom("demo_guardian"), Component.literal("And then"), null);
            TitleCards.show(custom("nothing_here"), Component.literal("?"), null);
        });
        Thread.sleep(1800);
        check("a mod shows its card", there(mc, "card/demo_guardian") && !call(TitleCards::replacesTitle));
        still("card-java");
        Thread.sleep(4500);
        check("the next card follows", there(mc, "card/demo_guardian"));
        still("card-java-next");
        run(() -> TitleCards.clear(custom("demo_guardian")));
        check("a mod takes its cards away", !there(mc, "card/demo_guardian"));
        run(() -> mc.player.connection.sendCommand("proscenium card custom:demo_guardian From the command"));
        Thread.sleep(1200);
        still("card-command");
        run(() -> TitleCards.clear(custom("demo_guardian")));
        setting("titleCards", false);
        run(() -> TitleCards.show(custom("demo_guardian"), Component.literal("The Warden"), Component.literal("Keeper of the gate")));
        Thread.sleep(900);
        check("titleCards = false gives the titles back to the game", !call(TitleCards::replacesTitle)
                && !there(mc, "card/demo_guardian"));
        still("card-off");
        setting("titleCards", true);
        commands(server, "title @a clear");

        run(() -> HudEditorScreen.open(null, null));
        Thread.sleep(1200);
        still("moments-editor");
        run(() -> mc.setScreen(null));
        for (Path file : files.keySet()) {
            Files.deleteIfExists(file);
        }
        run(() -> CustomHud.reload(mc.getResourceManager()));
    }

    // ------------------------------------------------------------------------------------------------ themed menus
    /** Border of the pause panel and of the tooltips of the first scene: its "rule" colour. */
    private static final int RULE = 0xFFA84C;

    /** The menus reached from the title screen, in the colours of the first scene, then left to the game. */
    private static void menus(Minecraft mc) throws Exception {
        Screen title = mc.screen;
        Supplier<Screen> options = () -> new OptionsScreen(title, mc.options);
        menu(mc, "options", options.get());
        cost(mc, "options");
        menu(mc, "worlds", new SelectWorldScreen(title));
        menu(mc, "video", new VideoSettingsScreen(title, mc, mc.options));
        menu(mc, "servers", new JoinMultiplayerScreen(title));
        run(() -> CreateWorldScreen.openFresh(mc, title));
        waitFor(() -> mc.screen instanceof CreateWorldScreen, 60);
        Thread.sleep(600);
        still("menu-create-world");
        run(() -> ((CreateWorldScreen) mc.screen).popScreen());
        Platform.modList(title).ifPresent(list -> {
            try {
                menu(mc, "mods", list);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        setting("themedMenus", false);
        menu(mc, "options-off", options.get());
        cost(mc, "options-off");
        setting("themedMenus", true);
        run(() -> mc.setScreen(title));
        Thread.sleep(300);
    }

    private static void menu(Minecraft mc, String name, Screen screen) throws Exception {
        run(() -> mc.setScreen(screen));
        Thread.sleep(700);
        still("menu-" + name);
    }

    /** The menus of a game in progress: pause, options over the world, tooltips and death. */
    private static void worldMenus(Minecraft mc) throws Exception {
        menu(mc, "pause", new PauseScreen(true));
        check("the pause menu has the panel of the scene", panelBorder(mc) == RULE);
        setting("themedMenus", false);
        Thread.sleep(200);
        still("menu-pause-off");
        check("themedMenus = false gives it back to the game", panelBorder(mc) != RULE);
        setting("themedMenus", true);
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 854, 480));
        Thread.sleep(600);
        still("menu-pause-small");
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(600);
        menu(mc, "options-world", new OptionsScreen(new PauseScreen(true), mc.options));
        run(() -> mc.setScreen(new InventoryScreen(mc.player)));
        Thread.sleep(300);
        // the sword, first slot of the hotbar
        point(mc, (mc.screen.width - 176) / 2.0 + 16, (mc.screen.height - 166) / 2.0 + 150);
        still("menu-tooltip");
        setting("themedTooltips", false);
        Thread.sleep(200);
        still("menu-tooltip-off");
        setting("themedTooltips", true);
        run(() -> mc.setScreen(null));
        commands(mc.getSingleplayerServer(), "gamerule keepInventory true", "kill @p");
        waitFor(() -> mc.screen instanceof DeathScreen, 20);
        Thread.sleep(1500);
        still("menu-death");
        run(() -> mc.player.respawn());
        waitFor(() -> mc.screen == null, 20);
    }

    /** Colour of the screen where the left border of the pause panel stands. */
    private static int panelBorder(Minecraft mc) throws Exception {
        return call(() -> {
            int left = mc.screen.children().stream().filter(c -> c instanceof AbstractButton).mapToInt(c -> ((AbstractButton) c).getX())
                    .min().orElseThrow() - 12;
            int scale = (int) mc.getWindow().getGuiScale();
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                int abgr = image.getPixelRGBA(left * scale, mc.screen.height / 3 * scale);
                return (abgr & 0xFF) << 16 | abgr & 0xFF00 | abgr >> 16 & 0xFF;
            }
        });
    }

    /** Changes a setting of the library for the time of the run: a field on Fabric, a value of the config file on NeoForge. */
    private static void setting(String name, boolean value) throws Exception {
        Class<?> config = Class.forName("fr.naylek.proscenium.ProsceniumConfig");
        for (Field field : config.getDeclaredFields()) {
            if (!field.getName().replace("_", "").equalsIgnoreCase(name)) {
                continue;
            }
            field.setAccessible(true);
            if (field.getType() == boolean.class) {
                field.setBoolean(null, value);
            } else {
                Object setting = field.get(null);
                setting.getClass().getMethod("set", Object.class).invoke(setting, value);
            }
            return;
        }
        throw new IllegalStateException("no setting " + name);
    }

    // ------------------------------------------------------------------------------------------------ speech bubbles
    /** The villager carrying this name, on the client. */
    private static net.minecraft.world.entity.Entity speaker(Minecraft mc, String name) {
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity.hasCustomName() && entity.getCustomName().getString().equals(name)) {
                return entity;
            }
        }
        throw new IllegalStateException("nobody is called " + name);
    }

    private static void say(Minecraft mc, String bubble, String name, String text) throws Exception {
        run(() -> SpeechBubbles.say(custom(bubble), speaker(mc, name), Component.literal(name), Component.literal(text)));
    }

    /** Lines of the chat of the player. */
    @SuppressWarnings("unchecked")
    private static int chatLines(Minecraft mc) throws Exception {
        Field lines = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
        lines.setAccessible(true);
        return call(() -> {
            try {
                return ((List<Object>) lines.get(mc.gui.getChat())).size();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static void speech(Minecraft mc) throws Exception {
        IntegratedServer server = mc.getSingleplayerServer();
        Path config = mc.gameDirectory.toPath().resolve("config/proscenium/bubbles");
        Files.createDirectories(config);
        Map<Path, String> files = Map.of(config.resolve("demo_plain.json"), "{\"version\":1,\"text\":{\"bottom\":9}}",
                config.resolve("demo_wrong.json"), "{\"version\":1,\"text\":{},\"speed\":-1}",
                config.resolve("demo_smith.json"), """
                {"version": 1, "minWidth": 170,
                 "text": {"x": 12, "y": 30, "right": 12, "bottom": 18, "wrap": 170, "lines": 3, "color": "F4E7C8"},
                 "frame": {"texture": "minecraft:textures/gui/sprites/toast/advancement.png",
                           "textureWidth": 160, "textureHeight": 32, "border": 4},
                 "tail": {"texture": "proscenium_capture:textures/tail.png", "width": 15, "height": 11, "overlap": 3},
                 "values": {"job": "Smith"},
                 "parts": [
                   {"type": "item", "x": 9, "y": 7, "item": "minecraft:anvil"},
                   {"type": "text", "x": 19, "y": 15, "text": "x2"},
                   {"type": "text", "x": 38, "y": 12, "text": "{bubble:name}, {bubble:job}", "color": "FFD25A"},
                   {"type": "bar", "anchor": "top_right", "x": -40, "y": 13, "width": 30, "height": 5, "value": "bubble:page",
                    "max": "bubble:pages", "color": "4FD8B0", "background": "100C08"},
                   {"type": "item", "anchor": "top_right", "x": -62, "y": 7, "item": "minecraft:diamond_sword"},
                   {"type": "text", "anchor": "bottom_right", "x": -10, "y": -13, "align": "right", "text": "{bubble:page}/{bubble:pages}",
                    "color": "CDB183", "when": {"var": "bubble:done", "is": 1}}
                 ]}
                """);
        for (var file : files.entrySet()) {
            Files.writeString(file.getKey(), file.getValue());
        }
        run(() -> SpeechBubbles.reload(mc.getResourceManager()));
        BlockPos p = lookout;
        String z = " " + (p.getZ() + 0.5);
        String villager = "summon minecraft:villager ";
        String still = " {NoAI:1b,NoGravity:1b,Invulnerable:1b,Rotation:[90f,0f],CustomName:'\"%s\"'}";
        commands(server, "kill @e[type=minecraft:villager]", around(-10, -1, 6, "minecraft:air"),
                around(-1, -1, -1, "minecraft:cherry_planks"), "tp @p " + (p.getX() + 0.5) + " " + p.getY() + z + " 270 0",
                villager + (p.getX() + 3.5) + " " + p.getY() + z + still.formatted("Durin"),
                villager + (p.getX() + 6.5) + " " + p.getY() + " " + (p.getZ() + 4.5) + still.formatted("Ada"));
        Thread.sleep(1500);

        String words = "The river froze last night, all the way to the mill. Take the old bridge, and keep a torch in your hand: "
                + "what sleeps under the ice does not like the light. And if you meet my brother, tell him that the forge is still warm.";
        // the same anvil in the hotbar, to compare its light
        commands(server, "item replace entity @p hotbar.4 with minecraft:anvil 2");
        double before = frameTime(mc);
        check("a name shows while nothing is said", !call(() -> SpeechBubbles.hidesName(speaker(mc, "Durin"))));
        say(mc, "demo_smith", "Durin", words);
        frames("bubble-enter", 20, 900);
        still("bubble-typing");
        run(() -> SpeechBubbles.advance(speaker(mc, "Durin")));
        Thread.sleep(300);
        run(() -> mc.getToasts().clear());
        still("bubble-near");
        check("the bubble hides the name of its speaker only", call(() -> SpeechBubbles.hidesName(speaker(mc, "Durin"))
                && !SpeechBubbles.hidesName(speaker(mc, "Ada"))));
        note(String.format(Locale.ROOT, "cost  a speech bubble: %.3f ms per frame (%.3f without)", frameTime(mc), before));
        check("a click turns the page", call(() -> SpeechBubbles.advance(speaker(mc, "Durin"))));
        run(() -> SpeechBubbles.advance(speaker(mc, "Durin")));
        say(mc, "demo_plain", "Ada", "I heard that.");
        Thread.sleep(900);
        run(() -> mc.getToasts().clear());
        still("bubble-two");
        check("the last page has nothing after it", !call(() -> {
            boolean more = true;
            for (int i = 0; i < 9 && more; i++) {
                more = SpeechBubbles.advance(speaker(mc, "Durin"));
            }
            return more;
        }));
        run(() -> mc.options.hideGui = true);
        Thread.sleep(300);
        still("bubble-f1");
        check("F1 leaves the name to the game", !call(() -> SpeechBubbles.hidesName(speaker(mc, "Durin"))));
        run(() -> mc.options.hideGui = false);
        // what hides the speaker hides the bubble, and only that
        String wall = "fill " + (p.getX() + 1) + " " + p.getY() + " " + (p.getZ() - 2) + " " + (p.getX() + 1) + " " + (p.getY() + 4) + " " + (p.getZ() + 2);
        String ceiling = "fill " + p.getX() + " " + (p.getY() + 2) + " " + (p.getZ() - 2) + " " + (p.getX() + 5) + " " + (p.getY() + 2) + " " + (p.getZ() + 2);
        commands(server, wall + " minecraft:blue_stained_glass");
        say(mc, "demo_smith", "Durin", "Glass does not hide what I say.");
        Thread.sleep(1500);
        still("bubble-glass");
        check("a bubble shows behind glass", call(() -> SpeechBubbles.hidesName(speaker(mc, "Durin"))));
        commands(server, wall + " minecraft:stone");
        Thread.sleep(800);
        still("bubble-wall");
        check("a wall hides the bubble and leaves the name to the game", !call(() -> SpeechBubbles.hidesName(speaker(mc, "Durin"))));
        commands(server, wall + " minecraft:air", ceiling + " minecraft:stone");
        say(mc, "demo_smith", "Durin", "The ceiling is low in here.");
        Thread.sleep(1500);
        still("bubble-ceiling");
        run(() -> {
            // in the same frame: the surfaces of this mode are made by the reload
            mc.options.graphicsMode().set(net.minecraft.client.GraphicsStatus.FABULOUS);
            mc.levelRenderer.allChanged();
        });
        Thread.sleep(2500);
        say(mc, "demo_smith", "Durin", "The ceiling is low in here.");
        Thread.sleep(1500);
        still("bubble-fabulous");
        check("a bubble shows in fabulous graphics", call(() -> SpeechBubbles.hidesName(speaker(mc, "Durin"))));
        run(() -> {
            mc.options.graphicsMode().set(net.minecraft.client.GraphicsStatus.FANCY);
            mc.levelRenderer.allChanged();
        });
        commands(server, ceiling + " minecraft:air",
                "tp @e[type=minecraft:villager,name=Durin] " + (p.getX() + 11.5) + " " + p.getY() + z);
        Thread.sleep(800);
        say(mc, "demo_smith", "Durin", "I am much farther away now.");
        Thread.sleep(1500);
        still("bubble-far");
        commands(server, "tp @e[type=minecraft:villager,name=Durin] " + (p.getX() + 2.1) + " " + p.getY() + z);
        Thread.sleep(800);
        say(mc, "demo_smith", "Durin", "And now, right under your nose.");
        Thread.sleep(1500);
        still("bubble-close");
        check("somebody is aimed at", call(() -> mc.crosshairPickEntity != null));
        run(() -> SpeechBubbles.close(speaker(mc, "Durin")));
        Thread.sleep(500);
        still("bubble-closed");
        check("the name is back once the bubble is closed", !call(() -> SpeechBubbles.hidesName(speaker(mc, "Durin"))));
        check("a closed bubble has nothing to say", !call(() -> SpeechBubbles.advance(speaker(mc, "Durin"))));
        run(() -> mc.player.connection.sendCommand("proscenium bubble custom:demo_smith From the command"));
        Thread.sleep(200);
        check("the command makes the one aimed at speak", call(() -> SpeechBubbles.advance(speaker(mc, "Durin"))));
        Thread.sleep(600);
        still("bubble-command");
        run(() -> SpeechBubbles.close(speaker(mc, "Durin")));
        Thread.sleep(500);
        int lines = chatLines(mc);
        say(mc, "demo_wrong", "Durin", "Nobody reads this.");
        check("a wrong file only drops itself", !call(() -> SpeechBubbles.advance(speaker(mc, "Durin"))) && chatLines(mc) == lines);
        setting("speechBubbles", false);
        say(mc, "demo_smith", "Durin", "In the chat, then.");
        Thread.sleep(400);
        check("speechBubbles = false writes in the chat", chatLines(mc) == lines + 1
                && !call(() -> SpeechBubbles.advance(speaker(mc, "Durin")) || SpeechBubbles.hidesName(speaker(mc, "Durin"))));
        still("bubble-off");
        setting("speechBubbles", true);
        say(mc, "demo_smith", "Durin", "Farewell.");
        commands(server, "tp @e[type=minecraft:villager] ~ -300 ~", "kill @e[type=minecraft:villager]");
        Thread.sleep(1500);
        still("bubble-gone");
        for (Path file : files.keySet()) {
            Files.deleteIfExists(file);
        }
        run(() -> SpeechBubbles.reload(mc.getResourceManager()));
        commands(server, "item replace entity @p hotbar.4 with minecraft:air", stand());
    }

    /** Median time of the bubbles alone, drawn again over the last frame. */
    private static double frameTime(Minecraft mc) throws Exception {
        return call(() -> {
            double[] millis = new double[240];
            var camera = mc.gameRenderer.getMainCamera();
            var projection = mc.gameRenderer.getProjectionMatrix(70.0);
            // the matrices of the world, as during the frame
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(projection, com.mojang.blaze3d.vertex.VertexSorting.DISTANCE_TO_ORIGIN);
            var view = RenderSystem.getModelViewStack();
            view.pushMatrix();
            view.identity().rotate(camera.rotation().conjugate(new org.joml.Quaternionf()));
            RenderSystem.applyModelViewMatrix();
            mc.getMainRenderTarget().bindWrite(true);
            for (int i = 0; i < millis.length; i++) {
                GL11.glFinish();
                long start = System.nanoTime();
                SpeechBubbles.render(camera, projection, 0F);
                GL11.glFinish();
                millis[i] = (System.nanoTime() - start) / 1_000_000.0;
            }
            mc.getMainRenderTarget().unbindWrite();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            Arrays.sort(millis);
            return millis[millis.length / 2];
        });
    }

    // ------------------------------------------------------------------------------------------------ JSON screens
    /** What the test action was given. */
    private static final List<String> ACTIONS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** The example screens of the documentation and one made for the checks, used with the keyboard and the mouse. */
    private static void screens(Minecraft mc) throws Exception {
        run(() -> mc.player.connection.sendCommand("proscenium screen open example:camp"));
        Thread.sleep(900);
        check("/proscenium screen open shows the camp", shown(mc).equals("Camp"));
        still("screen-camp");
        press(mc, "Write a message");
        Thread.sleep(300);
        check("open_screen shows the second screen", shown(mc).equals("Message"));
        still("screen-letter-empty");
        press(mc, "Send");
        check("a disabled button does nothing", shown(mc).equals("Message"));
        run(() -> {
            int left = (mc.screen.width - 240) / 2;
            int top = (mc.screen.height - 110) / 2;
            mc.screen.mouseClicked(left + 40, top + 36, 0);
            mc.screen.mouseReleased(left + 40, top + 36, 0);
            "warms up by the fire".chars().forEach(c -> mc.screen.charTyped((char) c, 0));
        });
        Thread.sleep(400);
        still("screen-letter");
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1200, 720));
        Thread.sleep(600);
        check("the typed text survives a resize", labels(mc).contains("warms up by the fire"));
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(600);
        press(mc, text("gui.back"));
        Thread.sleep(200);
        check("back returns to the camp", shown(mc).equals("Camp"));
        press(mc, "Guide");
        Thread.sleep(300);
        check("link asks first", mc.screen.getClass().getSimpleName().equals("ConfirmLinkScreen"));
        still("screen-link");
        press(mc, text("gui.no"));
        Thread.sleep(200);
        check("refusing the link returns to the camp", shown(mc).equals("Camp"));
        press(mc, "Leave");
        Thread.sleep(200);
        check("close leaves the screen", call(() -> mc.screen == null));

        run(() -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.k")));
        Thread.sleep(300);
        check("the key K opens the camp", shown(mc).equals("Camp"));
        press(mc, "Write a message");
        Thread.sleep(200);
        run(() -> {
            mc.screen.mouseClicked((mc.screen.width - 240) / 2 + 40, (mc.screen.height - 110) / 2 + 36, 0);
            "warms up by the fire".chars().forEach(c -> mc.screen.charTyped((char) c, 0));
        });
        press(mc, "Send");
        Thread.sleep(800);
        check("command then close", call(() -> mc.screen == null));
        still("screen-message-sent");

        // a panel wider than the window: drawn at half its size, and still clicked where it is drawn
        run(() -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.j")));
        Thread.sleep(500);
        check("the key J opens the checks", shown(mc).equals("Checks"));
        still("screen-checks");
        ACTIONS.clear();
        check("a click outside of the buttons does nothing", !click(mc, 5, 5) && ACTIONS.isEmpty());
        click(mc, 70, 70);
        check("a mod action gets its arguments " + ACTIONS, ACTIONS.equals(List.of("got {health} x2")));
        click(mc, 70, 142);
        click(mc, 70, 118);
        check("hidden and disabled buttons do nothing", shown(mc).equals("Checks"));
        click(mc, 70, 94);
        check("a failed action stops the next ones", shown(mc).equals("Checks"));
        run(() -> mc.getDebugOverlay().toggleOverlay());
        Thread.sleep(300);
        still("screen-outlines");
        run(() -> mc.getDebugOverlay().toggleOverlay());
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0));
        check("escape closes", call(() -> mc.screen == null));
        check("a file with a wrong argument is refused",
                !call(() -> ScreenActions.open(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "broken"))));
        shop(mc);
        demoHud(mc, false);
        choices(mc);
        demoHud(mc, true);
    }

    private static final List<String> RELICS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** A choice written in a file, then one given by a mod followed by a second step. */
    private static void choices(Minecraft mc) throws Exception {
        ResourceLocation path = ResourceLocation.fromNamespaceAndPath("example", "path");
        run(() -> {
            ScreenActions.open(path);
            mc.screen.keyPressed(GLFW.GLFW_KEY_1, 0, 0);
        });
        Thread.sleep(200);
        still("choice-arriving");
        Thread.sleep(800);
        check("a card cannot be picked while it arrives", shown(mc).equals("Choose your path"));
        still("choice");
        double cardX = mc.screen.width / 2.0;
        double cardY = mc.screen.height / 2.0 - 45;
        point(mc, cardX, cardY);
        point(mc, cardX, cardY + 20);
        Thread.sleep(200);
        still("choice-hover");
        check("the card pointed at is the selected one", call(() -> ((ScreenHandle) mc.screen).selected("path")).equals("scout"));
        point(mc, cardX, cardY);
        still("choice-tooltip");
        cost(mc, "the choice screen");
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 520, 320));
        Thread.sleep(600);
        still("choice-small");
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(600);
        run(() -> {
            mc.screen.mouseClicked(cardX, cardY + 40, 0);
            mc.screen.mouseReleased(cardX, cardY + 40, 0);
        });
        Thread.sleep(200);
        still("choice-picked");
        check("the screen waits for the cards to leave", shown(mc).equals("Choose your path"));
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0));
        check("escape does not drop the choice", shown(mc).equals("Choose your path"));
        Thread.sleep(800);
        check("a click picks a card, then its actions run", call(() -> mc.screen == null));
        run(() -> ScreenActions.open(path));
        Thread.sleep(1000);
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_3, 0, 0));
        Thread.sleep(1000);
        check("the key 3 picks the third card", call(() -> mc.screen == null));

        ACTIONS.clear();
        RELICS.addAll(List.of("sun", "moon", "star"));
        run(() -> ScreenActions.open(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "relics")));
        Thread.sleep(800);
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_2, 0, 0));
        Thread.sleep(200);
        check("a card that is not allowed cannot be picked", ACTIONS.isEmpty());
        // Tab, then the arrows
        run(() -> mc.setLastInputType(net.minecraft.client.InputType.KEYBOARD_TAB));
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_TAB, 0, 0));
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_END, 0, 0));
        Thread.sleep(300);
        still("choice-mod-keyboard");
        run(() -> {
            mc.screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
            mc.screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
        });
        Thread.sleep(300);
        check("the keyboard picks a card once " + ACTIONS, ACTIONS.equals(List.of("star")));
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0));
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0));
        Thread.sleep(200);
        check("a key held down does not pick again " + ACTIONS, ACTIONS.equals(List.of("star")));
        still("choice-second-step");
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_KP_2, 0, 0));
        Thread.sleep(200);
        check("the second row takes over " + ACTIONS, ACTIONS.equals(List.of("star", "drop x1")) && call(() -> mc.screen == null));
    }

    private record Offer(String name, Item cost, int price, Item result) {}

    private static final List<Offer> OFFERS = new java.util.concurrent.CopyOnWriteArrayList<>(List.of(
            new Offer("Lantern", Items.IRON_NUGGET, 8, Items.LANTERN), new Offer("Hot soup", Items.CARROT, 3, Items.RABBIT_STEW),
            new Offer("Warm boots", Items.LEATHER, 6, Items.LEATHER_BOOTS), new Offer("Spyglass", Items.AMETHYST_SHARD, 5, Items.SPYGLASS),
            new Offer("Rope", Items.STRING, 9, Items.LEAD), new Offer("Compass", Items.REDSTONE, 4, Items.COMPASS),
            new Offer("Snowshoes", Items.STICK, 12, Items.IRON_BOOTS), new Offer("Old map", Items.EMERALD, 7, Items.FILLED_MAP)));
    private static final java.util.Map<String, Integer> LEFT = new java.util.concurrent.ConcurrentHashMap<>(java.util.Map.of("Spyglass", 0));

    /** A shop: a list with a detail of the selected row, used with the mouse, the wheel, the scroll bar and the keyboard. */
    private static void shop(Minecraft mc) throws Exception {
        ACTIONS.clear();
        run(() -> ScreenActions.open(ResourceLocation.fromNamespaceAndPath("proscenium_capture", "shop")));
        Thread.sleep(500);
        check("the shop opens on its first row", shown(mc).equals("Shop") && chosen(mc).equals("Lantern"));
        still("screen-shop");
        at(mc, 60, 60);
        check("a click selects a row", chosen(mc).equals("Hot soup"));
        press(mc, "Trade");
        Thread.sleep(150);
        press(mc, "Trade");
        Thread.sleep(150);
        press(mc, "Trade");
        check("the action gets the selected row, and the button follows it " + ACTIONS, ACTIONS.equals(List.of("Hot soup", "Hot soup")));
        Offer moved = new Offer("Candle", Items.COPPER_INGOT, 1, Items.CANDLE);
        OFFERS.addFirst(moved);
        Thread.sleep(150);
        check("the selection follows its row when one is added above", chosen(mc).equals("Hot soup"));
        OFFERS.remove(moved);
        Thread.sleep(150);
        run(() -> mc.screen.mouseScrolled(left(mc) + 60, top(mc) + 60, 0, -2));
        at(mc, 60, 60);
        check("the wheel scrolls two rows", chosen(mc).equals("Spyglass"));
        still("screen-shop-sold-out");
        run(() -> {
            mc.screen.mouseClicked(left(mc) + 148, top(mc) + 60, 0);
            mc.screen.mouseDragged(left(mc) + 148, top(mc) + 200, 0, 0, 140);
            mc.screen.mouseReleased(left(mc) + 148, top(mc) + 200, 0);
        });
        at(mc, 60, 125);
        check("the scroll bar goes to the end", chosen(mc).equals("Old map"));
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_HOME, 0, 0));
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0));
        run(() -> mc.screen.keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0));
        check("Home then Down twice", chosen(mc).equals("Warm boots"));
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1200, 720));
        Thread.sleep(600);
        check("the selection survives a resize", chosen(mc).equals("Warm boots"));
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(600);
        point(mc, left(mc) + 170, top(mc) + 42);
        still("screen-shop-tooltip");
        // smaller than the panel: the clipping of the rows has to follow
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 520, 320));
        Thread.sleep(600);
        still("screen-shop-small");
        run(() -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720));
        Thread.sleep(600);
        press(mc, "Leave");
        check("the shop closes", call(() -> mc.screen == null));
    }

    private static double left(Minecraft mc) {
        return (mc.screen.width - 300) / 2.0;
    }

    private static double top(Minecraft mc) {
        return (mc.screen.height - 176) / 2.0;
    }

    /** Clicks a point of the panel of the shop. */
    private static void at(Minecraft mc, int x, int y) throws Exception {
        run(() -> {
            mc.screen.mouseClicked(left(mc) + x, top(mc) + y, 0);
            mc.screen.mouseReleased(left(mc) + x, top(mc) + y, 0);
        });
        Thread.sleep(150);
    }

    private static String chosen(Minecraft mc) throws Exception {
        return call(() -> mc.screen instanceof ScreenHandle handle ? handle.selected("offers") : "");
    }

    /** Puts the pointer the game believes in at a point of the interface. */
    private static void point(Minecraft mc, double x, double y) throws Exception {
        run(() -> {
            try {
                Field xpos = MouseHandler.class.getDeclaredField("xpos");
                Field ypos = MouseHandler.class.getDeclaredField("ypos");
                xpos.setAccessible(true);
                ypos.setAccessible(true);
                xpos.setDouble(mc.mouseHandler, x * mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
                ypos.setDouble(mc.mouseHandler, y * mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        Thread.sleep(200);
    }

    /** Clicks a point of the panel of the "checks" screen, given in the coordinates of its file. */
    private static boolean click(Minecraft mc, int x, int y) throws Exception {
        return call(() -> {
            double left = mc.screen.width - 3 - 350;
            double top = mc.screen.height - 3 - 100;
            Screen screen = mc.screen;
            boolean used = screen.mouseClicked(left + x / 2.0, top + y / 2.0, 0);
            screen.mouseReleased(left + x / 2.0, top + y / 2.0, 0);
            return used;
        });
    }

    private static List<String> labels(Minecraft mc) throws Exception {
        return call(() -> mc.screen.children().stream().map(c -> c instanceof net.minecraft.client.gui.components.EditBox box
                ? box.getValue() : c instanceof AbstractButton button ? button.getMessage().getString() : "").toList());
    }

    // ------------------------------------------------------------------------------------------------ measures
    /**
     * Cost of one frame of a screen: the game caps menus at 60 FPS, so the frame rate says nothing. The screen is drawn
     * 240 more times in a row, each time waiting for the graphics card to finish, and the median is kept.
     */
    /** Drawing of a screen, or of the whole HUD without one. */
    private static double frameCost(Minecraft mc, Screen screen) throws Exception {
        return call(() -> {
            double[] millis = new double[240];
            for (int i = 0; i < millis.length; i++) {
                GL11.glFinish();
                long start = System.nanoTime();
                GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
                if (screen == null) {
                    mc.gui.render(graphics, mc.getTimer());
                } else {
                    screen.render(graphics, screen.width / 3 + i % 40, screen.height / 2, 0F);
                }
                graphics.flush();
                RenderSystem.disableScissor();
                GL11.glFinish();
                millis[i] = (System.nanoTime() - start) / 1_000_000.0;
            }
            Arrays.sort(millis);
            return millis[millis.length / 2];
        });
    }

    private static void cost(Minecraft mc, String name) throws Exception {
        double ms = frameCost(mc, mc.screen);
        note(String.format(Locale.ROOT, "cost  %-10s %.3f ms per frame at %dx%d (%.0f frames per second if uncapped)", name, ms,
                mc.getWindow().getWidth(), mc.getWindow().getHeight(), 1000 / ms));
    }

    /** The vanilla title screen, drawn the same way, as the reference. It is never shown. */
    private static void vanillaCost(Minecraft mc) {
        try {
            TitleScreen vanilla = new TitleScreen(false);
            run(() -> vanilla.init(mc, mc.screen.width, mc.screen.height));
            frameCost(mc, vanilla);
            double ms = frameCost(mc, vanilla);
            note(String.format(Locale.ROOT, "cost  %-10s %.3f ms per frame (the vanilla title screen, for reference)", "vanilla", ms));
        } catch (Throwable e) {
            note("cost  vanilla   not measured: " + e);
        }
    }

    // ------------------------------------------------------------------------------------------------ helpers
    private static Index index(Minecraft mc) throws Exception {
        var resource = mc.getResourceManager().getResourceOrThrow(ResourceLocation.fromNamespaceAndPath("proscenium", "showcase/scenes.json"));
        try (Reader reader = resource.openAsReader()) {
            return new Gson().fromJson(reader, Index.class);
        }
    }

    private static String text(String key) {
        return Component.translatable(key).getString();
    }

    /** Presses the button of the current screen that carries this label, as a click would. */
    private static void press(Minecraft mc, String label) throws Exception {
        pressedAt = System.currentTimeMillis();
        boolean found = call(() -> {
            for (GuiEventListener child : List.copyOf(mc.screen.children())) {
                if (child instanceof AbstractButton button && button.getMessage().getString().equals(label)) {
                    if (!button.active) {
                        return true;
                    }
                    button.onPress();
                    return true;
                }
            }
            return false;
        });
        if (!found) {
            check("button \"" + label + "\" found on " + mc.screen.getClass().getSimpleName(), false);
        }
    }

    private static void commands(IntegratedServer server, String... lines) throws Exception {
        server.submit(() -> {
            for (String line : lines) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
            }
        }).get();
    }

    /** Moves the pointer the game believes in along a slow loop, so that the parallax shows in the frames. */
    private static void startPointer(Minecraft mc) {
        try {
            Field x = MouseHandler.class.getDeclaredField("xpos");
            Field y = MouseHandler.class.getDeclaredField("ypos");
            x.setAccessible(true);
            y.setAccessible(true);
            pointerAt = System.currentTimeMillis();
            Thread thread = new Thread(() -> {
                while (pointerAt != 0L) {
                    double t = (System.currentTimeMillis() - pointerAt) / 1000.0;
                    mc.execute(() -> {
                        try {
                            x.setDouble(mc.mouseHandler, mc.getWindow().getScreenWidth() * (0.5 + 0.38 * Math.sin(t * 0.9)));
                            y.setDouble(mc.mouseHandler, mc.getWindow().getScreenHeight() * (0.45 + 0.30 * Math.sin(t * 1.3 + 1)));
                        } catch (IllegalAccessException ignored) {
                            pointerAt = 0L;
                        }
                    });
                    try {
                        Thread.sleep(16);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }, "proscenium-capture-pointer");
            thread.setDaemon(true);
            thread.start();
        } catch (ReflectiveOperationException | RuntimeException e) {
            note("pointer not scripted: " + e);
        }
    }

    private interface Check {
        boolean ok();
    }

    private static void waitFor(Check check, int seconds) throws Exception {
        for (int i = 0; i < seconds * 10; i++) {
            if (call(check::ok)) {
                return;
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("timed out");
    }

    private static void run(Runnable action) throws Exception {
        Minecraft.getInstance().submit(action).get();
    }

    private static <T> T call(Supplier<T> value) throws Exception {
        return Minecraft.getInstance().submit(value).get();
    }

    private static void still(String name) throws Exception {
        grab(name + ".png");
        LOGGER.info("captured {}", name);
    }

    private static void frames(String name, int fps, int millis) throws Exception {
        new File(FOLDER, "screenshots/" + name).mkdirs();
        long start = System.currentTimeMillis();
        for (int i = 0; ; i++) {
            long due = start + i * 1000L / fps;
            if (due - start >= millis) {
                break;
            }
            long wait = due - System.currentTimeMillis();
            if (wait > 0) {
                Thread.sleep(wait);
            }
            grab(name + "/" + String.format("%04d", i) + ".png");
        }
    }

    private static void grab(String file) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        run(() -> Screenshot.grab(new File(FOLDER), file, mc.getMainRenderTarget(), message -> {}));
    }
}
