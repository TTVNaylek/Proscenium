package fr.naylek.proscenium;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the animated background described by a {@link TitleTheme.Background}: parallax layers, animated and moving sprites,
 * swaying light beams and particles. Everything is drawn at an integer scale in screen pixels, so pixel art stays crisp at
 * any GUI scale.
 *
 * <p>It can be used on its own, for instance behind the sub-screens of the main menu. The "Panorama Scroll Speed"
 * accessibility option slows or stops the motion. Call it from the render thread only.</p>
 */
public final class ParallaxBackground {
    private ParallaxBackground() {}

    /** How fast the background catches up with the mouse, per second: lower is smoother. */
    private static final float FOLLOW = 3.5F;
    /** Pixels of artwork kept hidden on each axis, as a reserve for the parallax movement. */
    private static final int MARGIN_X = 32, MARGIN_Y = 18;
    private static float stepX, stepY, easedX, easedY;
    private static long lastFrame;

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

    /** The speed chosen in the accessibility options, from 0 (still) to 1. */
    static double motion() {
        return Minecraft.getInstance().options.panoramaSpeed().get();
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
        Window window = Minecraft.getInstance().getWindow();
        float guiScale = (float) window.getGuiScale();
        int k = Math.max(1, (int) Math.ceil(Math.max(window.getWidth() / (double) Math.max(1, art.width() - MARGIN_X),
                window.getHeight() / (double) Math.max(1, art.height() - MARGIN_Y))));
        double motion = motion();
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
            pose.pushPose();
            pose.translate(-snap(sway * layer.depth(), k), -snap(bob * layer.depth(), k), 0);
            layer(g, art, layer, t, k);
            pose.popPose();
        }
        pose.popPose();
        RenderSystem.disableBlend();
    }

    private static void layer(GuiGraphics g, TitleTheme.Background art, TitleTheme.Layer layer, double t, int k) {
        PoseStack pose = g.pose();
        TitleTheme.Drift drift = layer.drift();
        if (drift != null) {
            pose.translate(snap(drift.x() * wave(t, drift.period(), drift.phase()), k),
                    snap(drift.y() * wave(t, drift.period(), drift.phase() + 0.25F), k), 0);
        }
        TitleTheme.Sway rotation = layer.sway();
        if (rotation != null) {
            pose.translate(rotation.pivotX(), rotation.pivotY(), 0);
            pose.mulPose(Axis.ZP.rotationDegrees(rotation.degrees() * wave(t, rotation.period(), rotation.phase())));
            pose.translate(-rotation.pivotX(), -rotation.pivotY(), 0);
        }
        float alpha = layer.opacity() == null ? 1F : layer.opacity();
        TitleTheme.Pulse pulse = layer.pulse();
        if (pulse != null) {
            alpha *= 1F - pulse.amount() * (0.5F + 0.5F * wave(t, pulse.period(), pulse.phase()));
        }
        blend(layer.additive());
        if (layer.emitter() != null) {
            Emitters.draw(g, layer.emitter(), t, k, alpha);
        } else {
            g.setColor(1, 1, 1, Math.max(0F, Math.min(1F, alpha)));
            image(g, art, layer, t, k);
            g.setColor(1, 1, 1, 1);
        }
        RenderSystem.defaultBlendFunc();
    }

    /** Switches between normal and light-adding blending. */
    static void blend(boolean additive) {
        RenderSystem.enableBlend();
        if (additive) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.defaultBlendFunc();
        }
    }

    private static void image(GuiGraphics g, TitleTheme.Background art, TitleTheme.Layer layer, double t, int k) {
        ResourceLocation texture = ResourceLocation.parse(layer.texture());
        TitleTheme.Area area = layer.area();
        int w = area == null ? art.width() : area.width();
        int h = area == null ? art.height() : area.height();
        int frames = Math.max(1, layer.frames());
        int frame = (int) (t * 1000 / Math.max(1, layer.frameMillis())) % frames;
        PoseStack pose = g.pose();
        if (area != null) {
            // un sprite qui defile sort d'un cote et revient de l'autre
            float x = wrap(area.x(), layer.scrollX(), t, art.width(), w);
            float y = wrap(area.y(), layer.scrollY(), t, art.height(), h);
            pose.pushPose();
            pose.translate(snap(x, k), snap(y, k), 0);
            g.blit(texture, 0, 0, 0, frame * h, w, h, w, h * frames);
            pose.popPose();
            return;
        }
        // calque plein : en defilant, une seconde copie comble le vide laisse par la premiere
        float shiftX = tile(layer.scrollX(), t, w);
        float shiftY = tile(layer.scrollY(), t, h);
        int copiesX = layer.scrollX() == 0 ? 1 : 2;
        int copiesY = layer.scrollY() == 0 ? 1 : 2;
        for (int i = 0; i < copiesX; i++) {
            for (int j = 0; j < copiesY; j++) {
                pose.pushPose();
                pose.translate(snap(shiftX - i * w, k), snap(shiftY - j * h, k), 0);
                g.blit(texture, 0, 0, 0, frame * h, w, h, w, h * frames);
                pose.popPose();
            }
        }
    }

    private static float tile(float speed, double t, int size) {
        return speed == 0 ? 0F : (float) Math.floorMod((long) Math.floor(t * speed * 8), (long) size * 8) / 8F;
    }

    private static float wrap(int start, float speed, double t, int artSize, int size) {
        if (speed == 0) {
            return start;
        }
        double span = artSize + size;
        double moved = (start + size + t * speed) % span;
        return (float) ((moved < 0 ? moved + span : moved) - size);
    }

    static float wave(double t, float period, float phase) {
        return (float) Math.sin((t / Math.max(0.01F, period) + phase) * Math.PI * 2);
    }

    static float snap(float value, int k) {
        return Math.round(value * k) / (float) k;
    }
}
