package fr.naylek.proscenium;

import fr.naylek.proscenium.hud.editor.HudEditorScreen;
import java.io.File;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development tool: films the showcase by itself. Started with {@code -Dproscenium.capture=<folder>}, it walks through the
 * scenes, the template export, the demonstration HUD and its editor, writes stills and frame sequences to the folder,
 * then closes the game. Does nothing without the property.
 */
final class ShowcaseCapture {
    private static final Logger LOGGER = LoggerFactory.getLogger("proscenium");
    private static final String FOLDER = System.getProperty("proscenium.capture");
    private static final String WORLD = "Proscenium Capture";
    private static boolean started;
    /** Start of the scripted mouse path, or 0 when the real mouse is used. */
    private static volatile long mouseAt;

    private ShowcaseCapture() {}

    static boolean active() {
        return FOLDER != null;
    }

    static synchronized void start() {
        if (!active() || started) {
            return;
        }
        started = true;
        Thread thread = new Thread(() -> {
            try {
                script();
            } catch (Exception e) {
                LOGGER.error("Capture failed", e);
            }
            Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }, "proscenium-capture");
        thread.setDaemon(true);
        thread.start();
    }

    /** The pointer the showcase should believe in: a slow loop while filming, the real one otherwise. */
    static int[] mouse(int width, int height, int mouseX, int mouseY) {
        long at = mouseAt;
        if (at == 0L) {
            return new int[] {mouseX, mouseY};
        }
        double t = (Util.getMillis() - at) / 1000.0;
        return new int[] {(int) (width * (0.5 + 0.38 * Math.sin(t * 0.9))), (int) (height * (0.45 + 0.30 * Math.sin(t * 1.3 + 1)))};
    }

    private static void script() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        new File(FOLDER, "screenshots").mkdirs();
        run(() -> {
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
        });
        waitFor(() -> mc.screen instanceof ThemedTitleScreen && mc.getOverlay() == null, 120);
        Thread.sleep(1500);
        if (!(mc.screen instanceof ShowcaseScreen)) {
            // a modpack's own title screen, set in the config file: one still is enough
            Thread.sleep(4000);
            still("modpack-title");
            return;
        }
        int count = call(() -> ((ShowcaseScreen) mc.screen).sceneCount());
        mouseAt = Util.getMillis();
        run(() -> ((ShowcaseScreen) mc.screen).turn(0));
        for (int i = 0; i < count; i++) {
            String name = call(() -> ((ShowcaseScreen) mc.screen).sceneName());
            // l'entrée en scène, puis la scène installée
            frames("intro-" + name, 20, 4500);
            Thread.sleep(1500);
            still("scene-" + (i + 1) + "-" + name);
            frames("loop-" + name, 15, 4000);
            if (i == 0) {
                run(() -> ((ShowcaseScreen) mc.screen).exportTemplate());
                Thread.sleep(400);
                still("template-export");
                run(() -> ((ShowcaseScreen) mc.screen).toggleDemoHud());
                Thread.sleep(400);
                still("demo-hud-installed");
            }
            run(() -> ((ShowcaseScreen) mc.screen).turn(1));
            Thread.sleep(200);
        }
        mouseAt = 0L;
        world(mc);
    }

    private static void world(Minecraft mc) throws Exception {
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
        CompletableFuture<Void> placed = server.submit(() -> {
            ServerLevel level = server.overworld();
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            var found = level.findClosestBiome3d(b -> b.is(ResourceLocation.withDefaultNamespace("cherry_grove")),
                    player.blockPosition(), 6400, 32, 64);
            BlockPos spot = found == null ? player.blockPosition() : found.getFirst();
            level.getChunk(spot);
            // un belvédère au-dessus des arbres
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, spot.getX(), spot.getZ()) + 6;
            player.teleportTo(level, spot.getX() + 0.5, y + 1, spot.getZ() + 0.5, 0F, 14F);
            for (String command : new String[] {
                    "gamerule announceAdvancements false", "gamerule naturalRegeneration false", "gamerule doDaylightCycle false", "time set 23200", "weather clear",
                    "execute at @p run fill ~-1 ~-1 ~-1 ~1 ~-1 ~1 minecraft:cherry_planks", "gamemode survival @p",
                    "item replace entity @p armor.head with minecraft:iron_helmet",
                    "item replace entity @p armor.chest with minecraft:diamond_chestplate[damage=180]",
                    "item replace entity @p armor.legs with minecraft:iron_leggings",
                    "item replace entity @p armor.feet with minecraft:golden_boots[damage=60]",
                    "item replace entity @p weapon.mainhand with minecraft:diamond_sword",
                    "item replace entity @p weapon.offhand with minecraft:shield",
                    "item replace entity @p hotbar.1 with minecraft:bow", "item replace entity @p hotbar.2 with minecraft:cooked_beef 32",
                    "item replace entity @p hotbar.3 with minecraft:torch 48", "xp set @p 17 levels"}) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
            }
        });
        placed.get();
        Thread.sleep(9000);
        for (int yaw = 0; yaw < 360; yaw += 90) {
            String turn = "execute as @p at @s run tp @s ~ ~ ~ " + yaw + " 14";
            server.submit(() -> server.getCommands().performPrefixedCommand(
                    server.createCommandSourceStack().withSuppressedOutput(), turn)).get();
            Thread.sleep(2500);
            still("hud-world-" + yaw);
        }
        frames("hud-world", 15, 3000);
        server.submit(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), "damage @p 15")).get();
        Thread.sleep(1500);
        still("hud-low-health");
        run(() -> HudEditorScreen.open(null, null));
        Thread.sleep(1200);
        still("hud-editor");
        // un clic sur un élément ouvre son panneau de réglages
        run(() -> {
            mc.screen.mouseClicked(60, mc.screen.height - 40, 0);
            mc.screen.mouseReleased(60, mc.screen.height - 40, 0);
        });
        Thread.sleep(600);
        still("hud-editor-selected");
        run(() -> mc.setScreen(null));
        Thread.sleep(500);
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

    private static <T> T call(java.util.function.Supplier<T> value) throws Exception {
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
