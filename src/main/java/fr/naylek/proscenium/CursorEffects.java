package fr.naylek.proscenium;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** Light around the pointer, sparks trailing behind it and bursts on click. */
final class CursorEffects {
    private static final int MAX = 300;

    private static final class Spark {
        float x, y, vx, vy, age;
        final float life;
        final int color;

        Spark(float x, float y, float vx, float vy, float life, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.life = life;
            this.color = color;
        }
    }

    private final TitleTheme.Cursor cursor;
    private final List<Spark> sparks = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private float lastX = Float.NaN, lastY, travelled;
    private long lastFrame;

    CursorEffects(TitleTheme.Cursor cursor) {
        this.cursor = cursor;
    }

    /** Drawn between the background and the widgets. */
    void light(GuiGraphics g, int mouseX, int mouseY) {
        if (cursor == null || cursor.light() == null) {
            return;
        }
        int size = Math.max(8, cursor.lightSize());
        int color = TitleTheme.rgb(cursor.tint());
        ParallaxBackground.blend(true);
        g.setColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 0.5F);
        g.blit(ResourceLocation.parse(cursor.light()), mouseX - size / 2, mouseY - size / 2, 0, 0, size, size, size, size);
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    void click(double x, double y) {
        if (cursor == null || cursor.burst() == null || ParallaxBackground.motion() == 0) {
            return;
        }
        for (int i = 0; i < 36 && sparks.size() < MAX; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            float speed = 25 + random.nextFloat() * 95;
            sparks.add(new Spark((float) x, (float) y, (float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed - 20,
                    0.5F + random.nextFloat() * 0.6F, pick(cursor.burst())));
        }
    }

    /** Drawn above the widgets. */
    void sparks(GuiGraphics g, int mouseX, int mouseY) {
        long now = Util.getMillis();
        float seconds = lastFrame == 0L ? 0F : Math.min(0.05F, (now - lastFrame) / 1000F);
        lastFrame = now;
        if (cursor == null || ParallaxBackground.motion() == 0) {
            return;
        }
        if (cursor.trail() != null && !Float.isNaN(lastX)) {
            travelled += (float) Math.hypot(mouseX - lastX, mouseY - lastY);
            // une etincelle tous les quatre pixels parcourus
            for (int i = 0; travelled >= 4 && i < 8 && sparks.size() < MAX; i++, travelled -= 4) {
                sparks.add(new Spark(mouseX + random.nextFloat() * 6 - 3, mouseY + random.nextFloat() * 6 - 3,
                        random.nextFloat() * 16 - 8, random.nextFloat() * 16 - 4, 0.4F + random.nextFloat() * 0.6F,
                        pick(cursor.trail())));
            }
            travelled = Math.min(travelled, 4);
        }
        lastX = mouseX;
        lastY = mouseY;
        g.pose().pushPose();
        g.pose().translate(0, 0, 100);
        g.drawManaged(() -> {
            for (Iterator<Spark> it = sparks.iterator(); it.hasNext();) {
                Spark s = it.next();
                s.age += seconds;
                if (s.age >= s.life) {
                    it.remove();
                    continue;
                }
                s.vy += 55 * seconds;
                s.x += s.vx * seconds;
                s.y += s.vy * seconds;
                float left = 1 - s.age / s.life;
                int size = left > 0.55F ? 2 : 1;
                g.fill(Math.round(s.x), Math.round(s.y), Math.round(s.x) + size, Math.round(s.y) + size,
                        (int) (255 * left) << 24 | s.color);
            }
        });
        g.pose().popPose();
    }

    private int pick(List<String> colors) {
        return TitleTheme.rgb(colors.get(random.nextInt(colors.size())));
    }
}
