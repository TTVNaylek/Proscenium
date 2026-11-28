package fr.naylek.proscenium;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/**
 * Draws the animated background described by a {@link TitleTheme.Background}: parallax layers, a pulsing glow and rising
 * particles. Everything is drawn at an integer scale in screen pixels, so pixel art stays crisp at any GUI scale.
 *
 * <p>It can be used on its own, for instance behind the sub-screens of the main menu. The "Panorama Scroll Speed"
 * accessibility option dampens the motion. Call it from the render thread only.</p>
 */
public final class ParallaxBackground {
    private ParallaxBackground() {}

    /** How fast the background catches up with the mouse, per second: lower is smoother. */
    private static final float FOLLOW = 3.5F;
    private static float stepX, stepY, easedX, easedY;
    private static long lastFrame;

    /** Pixels of artwork kept hidden on each axis, as a reserve for the parallax movement. */
    private static final int MARGIN_X = 32, MARGIN_Y = 18;

    /**
     * Double low-pass filter based on real time: the background glides towards the mouse without jerks, even when the mouse
     * is shaken, and at the same pace whatever the frame rate.
     */
    private static void follow(float mouseX, float mouseY) {
        long now = Util.getMillis();
        float seconds = lastFrame == 0L ? 0F : Math.min(0.1F, (now - lastFrame) / 1000F);
        lastFrame = now;
        float k = 1F - (float) Math.exp(-FOLLOW * seconds);
        stepX += (Math.max(-1F, Math.min(1F, mouseX)) - stepX) * k;
        stepY += (Math.max(-1F, Math.min(1F, mouseY)) - stepY) * k;
        easedX += (stepX - easedX) * k;
        easedY += (stepY - easedY) * k;
    }

    /**
     * Draws the background over the whole screen.
     *
     * @param g      graphics of the current frame
     * @param art    background to draw
     * @param width  screen width in GUI pixels
     * @param height screen height in GUI pixels
     * @param mouseX horizontal mouse position mapped to [-1, 1] (left to right)
     * @param mouseY vertical mouse position mapped to [-1, 1] (top to bottom)
     */
    public static void render(GuiGraphics g, TitleTheme.Background art, int width, int height, float mouseX, float mouseY) {
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        float guiScale = (float) window.getGuiScale();
        int k = Math.max(1, (int) Math.ceil(Math.max(window.getWidth() / (double) Math.max(1, art.width() - MARGIN_X),
                window.getHeight() / (double) Math.max(1, art.height() - MARGIN_Y))));
        // the "panorama speed" accessibility option dampens our motion too
        double motion = mc.options.panoramaSpeed().get();
        double t = Util.getMillis() / 1000.0 % 3600.0 * motion;
        follow(mouseX, mouseY);
        float sway = (float) ((easedX * 9 * motion) + Math.sin(t * 0.21) * 2);
        float bob = (float) ((easedY * 5 * motion) + Math.cos(t * 0.17));

        g.fill(0, 0, width, height, 0xFF000000 | TitleTheme.rgb(art.fill()));
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(Math.floorDiv(window.getWidth() - art.width() * k, 2) / guiScale,
                Math.floorDiv(window.getHeight() - art.height() * k, 2) / guiScale, 0);
        pose.scale(k / guiScale, k / guiScale, 1);
        for (TitleTheme.Layer layer : art.layers()) {
            RenderSystem.enableBlend();
            pose.pushPose();
            pose.translate(-snap(sway * layer.depth(), k), -snap(bob * layer.depth(), k), 0);
            g.blit(ResourceLocation.parse(layer.texture()), 0, 0, 0, 0, art.width(), art.height(), art.width(), art.height());
            if (layer.effects()) {
                effects(g, art, t, k);
            }
            pose.popPose();
        }
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static void effects(GuiGraphics g, TitleTheme.Background art, double t, int k) {
        TitleTheme.Glow glow = art.glow();
        if (glow != null) {
            RenderSystem.enableBlend();
            g.setColor(1, 1, 1, (float) (0.55 + 0.25 * Math.sin(t * 1.3) + 0.08 * Math.sin(t * 3.7)));
            g.blit(ResourceLocation.parse(glow.texture()), art.focus().x() - glow.width() / 2, art.focus().y() + glow.offsetY(),
                    0, 0, glow.width(), glow.height(), glow.width(), glow.height());
            g.setColor(1, 1, 1, 1);
        }
        if (art.particles() != null) {
            g.drawManaged(() -> motes(g, art, t, k));
        }
    }

    private static float snap(float value, int k) {
        return Math.round(value * k) / (float) k;
    }

    private static void motes(GuiGraphics g, TitleTheme.Background art, double t, int k) {
        TitleTheme.Particles particles = art.particles();
        RandomSource random = RandomSource.create(99L);
        for (int i = 0; i < particles.count(); i++) {
            // fixed seed: each particle keeps its phase, speed and spread from one frame to the next
            float phase = random.nextFloat();
            float speed = 0.03F + random.nextFloat() * 0.05F;
            float spread = random.nextFloat() * 2 - 1;
            double p = (phase + t * speed) % 1.0;
            float x = (float) (art.focus().x() + spread * (30 + 90 * p) + Math.sin(t * 0.8 + i) * 4);
            float y = (float) (art.focus().y() + 4 - p * particles.rise());
            int alpha = (int) (235 * Math.sin(Math.PI * p));
            int size = i % 6 == 0 ? 2 : 1;
            int color = TitleTheme.rgb(particles.colors().get(i % particles.colors().size()));
            g.pose().pushPose();
            g.pose().translate(snap(x, k), snap(y, k), 0);
            g.fill(0, 0, size, size, alpha << 24 | color);
            g.pose().popPose();
        }
    }
}
