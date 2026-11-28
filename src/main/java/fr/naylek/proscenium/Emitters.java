package fr.naylek.proscenium;

import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/**
 * Particles of a background layer. Nothing is stored: each frame is computed from the time, with a fixed seed so every
 * particle keeps its own phase, speed and place.
 */
final class Emitters {
    private Emitters() {}

    static final Set<String> STYLES = Set.of("rise", "fall", "drift", "twinkle", "wander", "streak");

    static void draw(GuiGraphics g, TitleTheme.Emitter emitter, double t, int k, float opacity) {
        // les carres sont groupes en un seul appel de dessin ; les images teintees sont dessinees une a une
        if (emitter.texture() == null) {
            g.drawManaged(() -> particles(g, emitter, t, k, opacity));
        } else {
            particles(g, emitter, t, k, opacity);
            g.setColor(1, 1, 1, 1);
        }
    }

    private static void particles(GuiGraphics g, TitleTheme.Emitter e, double t, int k, float opacity) {
        TitleTheme.Area area = e.area();
        float speed = e.speed() == 0 ? 1F : e.speed();
        RandomSource random = RandomSource.create(99L + area.x() * 31L + e.style().hashCode());
        for (int i = 0; i < e.count(); i++) {
            float a = random.nextFloat(), b = random.nextFloat(), c = random.nextFloat();
            int color = TitleTheme.rgb(e.colors().get(i % e.colors().size()));
            int size = Math.max(1, e.size()) * (i % 6 == 0 ? 2 : 1);
            float rate = 0.6F + 0.8F * b;
            float x, y, alpha;
            switch (e.style()) {
                case "rise", "fall" -> {
                    double p = (a + t * speed * rate / Math.max(1, area.height())) % 1.0;
                    x = (float) (area.x() + c * area.width() + Math.sin(t * 0.8 + i) * (e.style().equals("fall") ? 9 : 4));
                    y = (float) (area.y() + (e.style().equals("rise") ? 1 - p : p) * area.height());
                    alpha = (float) Math.sin(Math.PI * p);
                }
                case "drift" -> {
                    double p = (a + t * speed * rate / Math.max(1, area.width())) % 1.0;
                    x = (float) (area.x() + p * area.width());
                    y = (float) (area.y() + c * area.height() + Math.sin(t * 1.1 + i) * 3);
                    alpha = (float) Math.sin(Math.PI * p);
                }
                case "twinkle" -> {
                    x = area.x() + a * area.width();
                    y = area.y() + c * area.height();
                    alpha = (float) (0.15 + 0.85 * Math.pow(Math.max(0, Math.sin(t * speed * rate * 1.7 + i * 2.4)), 3));
                }
                case "wander" -> {
                    double s = t * speed * rate * 0.35;
                    x = (float) (area.x() + a * area.width() + Math.sin(s + i) * 18 + Math.sin(s * 2.3 + i * 5) * 7);
                    y = (float) (area.y() + c * area.height() + Math.cos(s * 1.4 + i * 3) * 12 + Math.sin(s * 3.1 + i) * 4);
                    alpha = (float) (0.2 + 0.8 * Math.pow(0.5 + 0.5 * Math.sin(t * speed * 2.1 * rate + i * 1.9), 2));
                }
                default -> {
                    streak(g, e, t, k, opacity, i, a, color, speed);
                    continue;
                }
            }
            dot(g, e, snap(x, k), snap(y, k), size, color, alpha * opacity);
        }
    }

    /** A shooting star: now and then, each trail crosses part of the area from a new starting point. */
    private static void streak(GuiGraphics g, TitleTheme.Emitter e, double t, int k, float opacity, int i, float a, int color,
            float speed) {
        double period = 3.5 + a * 7;
        double local = t + a * 31;
        double age = local % period;
        double life = 0.9;
        if (age > life) {
            return;
        }
        RandomSource random = RandomSource.create((long) (local / period) * 7919L + i);
        float startX = e.area().x() + random.nextFloat() * e.area().width();
        float startY = e.area().y() + random.nextFloat() * e.area().height();
        float fade = (float) Math.sin(Math.PI * age / life);
        for (int s = 0; s < 22; s++) {
            double at = age - s * 1.6 / speed;
            if (at < 0) {
                break;
            }
            float x = (float) (startX - at * speed);
            float y = (float) (startY + at * speed * 0.45);
            dot(g, e, snap(x, k), snap(y, k), s < 3 ? Math.max(1, e.size()) + 1 : Math.max(1, e.size()), color,
                    fade * (1 - s / 22F) * opacity);
        }
    }

    private static void dot(GuiGraphics g, TitleTheme.Emitter e, float x, float y, int size, int color, float alpha) {
        int a = (int) (Math.max(0F, Math.min(1F, alpha)) * 255);
        if (a < 4) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        if (e.texture() == null) {
            g.fill(0, 0, size, size, a << 24 | color);
        } else {
            g.setColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, a / 255F);
            g.blit(ResourceLocation.parse(e.texture()), -size / 2, -size / 2, 0, 0, size, size, size, size);
        }
        g.pose().popPose();
    }

    private static float snap(float value, int k) {
        return ParallaxBackground.snap(value, k);
    }
}
