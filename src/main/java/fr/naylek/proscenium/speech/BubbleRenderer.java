package fr.naylek.proscenium.speech;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.naylek.proscenium.format.Motion;
import fr.naylek.proscenium.format.Part;
import fr.naylek.proscenium.hud.HudContext;
import fr.naylek.proscenium.hud.HudVariables;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Draws a bubble in the world, facing the camera, the tip of its tail above the head of the speaker. Nothing cuts it, neither the
 * speaker nor a low ceiling, water or glass: whether it shows at all is decided by {@link SpeechBubbles}.
 */
final class BubbleRenderer {
    /** Blocks between the head and the tip of the tail. */
    private static final double ABOVE_HEAD = 0.45;
    /** Distance under which the bubble keeps its size on screen. */
    private static final double NEAR = 3.5;
    /** Part of the distance beyond {@link #NEAR} made up for: 0 shrinks like an object, 1 keeps the size. */
    private static final double FAR_GROWTH = 0.15;
    /** Distance between two layers, in pixels of the bubble: enough not to flicker. */
    private static final float LAYER = 0.05F;
    /** The game draws items 150 pixels in front of the interface, which has no perspective: flattened here. */
    private static final float ITEM_DEPTH = 0.002F;
    /** From one part to the next: more than an item comes forward. */
    private static final float PART_LAYER = 0.5F;

    private static final int PLAIN_PANEL = 0xF0141118;
    private static final int PLAIN_BORDER = 0xFF5A5166;
    private static final int PLAIN_TAIL = 6;

    private BubbleRenderer() {}

    /** The drawing surface of the interface, on a plane of the world: whatever is drawn comes a little in front of the rest. */
    private static final class Surface extends GuiGraphics {
        Surface(Minecraft minecraft) {
            super(minecraft, minecraft.renderBuffers().bufferSource());
        }

        /** Sends what waits, and brings what follows forward until the next {@code popPose}. */
        void layer(float step) {
            flush();
            pose().translate(0F, 0F, step);
        }

        @Override
        public void fill(RenderType type, int x1, int y1, int x2, int y2, int z, int color) {
            super.fill(type, x1, y1, x2, y2, z, color);
            pose().translate(0F, 0F, LAYER);
        }

        @Override
        public void renderItem(ItemStack stack, int x, int y) {
            flat(() -> super.renderItem(stack, x, y));
        }

        @Override
        public void renderItemDecorations(Font font, ItemStack stack, int x, int y, String text) {
            flat(() -> super.renderItemDecorations(font, stack, x, y, text));
        }

        private void flat(Runnable draw) {
            pose().pushPose();
            pose().scale(1F, 1F, ITEM_DEPTH);
            // lit as in the interface, whatever the camera looks at
            pose().last().normal().identity();
            // the interface has these lights on before it draws a block; here the ones of the world are
            Lighting.setupFor3DItems();
            draw.run();
            flush();
            pose().popPose();
        }
    }

    /** Draws several bubbles over the world, each one over those before it. */
    static void inFront(Minecraft minecraft, int count, IntConsumer draw) {
        // in "Fabulous" graphics, particles have a surface of their own, which would show the world through a bubble
        int surface = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        minecraft.getMainRenderTarget().bindWrite(false);
        // a slice of the nearest depths for each; the nearest thing of the world stands behind
        double slice = 0.5 / count;
        try {
            for (int i = 0; i < count; i++) {
                GL11.glDepthRange((count - 1 - i) * slice, (count - i) * slice);
                draw.accept(i);
            }
        } finally {
            GL11.glDepthRange(0.0, 1.0);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, surface);
        }
    }

    /**
     * Draws a bubble.
     *
     * @param seen how much of it shows, from 0 to 1
     * @return false if there was nothing to draw yet, or no longer
     */
    static boolean draw(Minecraft minecraft, SpeechBubbles.Talk talk, Camera camera, Matrix4f projection, float seen, float partialTick) {
        BubbleFile file = talk.file;
        Speech speech = talk.speech;
        Motion.State state = file.enter().entering(speech.age(partialTick));
        if (speech.leaving()) {
            state = state.and(file.leave().leaving(speech.left(partialTick)));
        }
        if (state.empty()) {
            return false;
        }
        Part.Frame frame = new Part.Frame(values(minecraft, talk, partialTick), minecraft.player, minecraft.font, false);
        int width = width(file, speech, frame);
        int lines = speech.pages().stream().mapToInt(List::size).max().orElse(1);
        int height = file.text().y() + lines * file.text().lineHeight() + file.text().bottom();
        int tail = file.tail() != null ? file.tail().height() - file.tail().overlap() : file.frame() == null ? PLAIN_TAIL : 0;

        Surface g = new Surface(minecraft);
        PoseStack pose = g.pose();
        pose.pushPose();
        place(pose, talk.speaker, camera, projection, minecraft.getWindow().getHeight(), height + tail, partialTick);
        pose.translate(state.x(), state.y(), 0F);
        pose.scale(state.scale(), state.scale(), 1F);
        pose.translate(-width / 2F, -height - tail, 0F);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1F, 1F, 1F, state.opacity() * seen);
        // the fog of lava or of blindness would take the text and leave the panel
        float fog = RenderSystem.getShaderFogStart();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        try {
            frame(g, file, width, height);
            g.layer(LAYER);
            tail(g, file, width, height);
            g.layer(LAYER);
            for (BubbleFile.Placed placed : file.parts()) {
                Part part = placed.part();
                if (part.when().test(frame.values())) {
                    pose.pushPose();
                    pose.translate((int) (placed.anchor().fx() * width) + part.x(), (int) (placed.anchor().fy() * height) + part.y(), 0F);
                    part.drawing().draw(g, frame);
                    pose.popPose();
                    g.layer(PART_LAYER);
                }
            }
            int y = file.text().y();
            for (String line : speech.shown(partialTick)) {
                g.drawString(minecraft.font, line, file.text().x(), y, file.text().color(), file.text().shadow());
                y += file.text().lineHeight();
            }
            g.flush();
        } finally {
            RenderSystem.setShaderFogStart(fog);
            g.setColor(1F, 1F, 1F, 1F);
            RenderSystem.disableBlend();
            pose.popPose();
            // items bring the lights of the interface with them
            if (minecraft.level.effects().constantAmbientLight()) {
                Lighting.setupNetherLevel();
            } else {
                Lighting.setupLevel();
            }
        }
        return true;
    }

    private static Function<String, Object> values(Minecraft minecraft, SpeechBubbles.Talk talk, float partialTick) {
        HudContext context = new HudContext(minecraft, minecraft.player, partialTick, false);
        return variable -> {
            if (!variable.startsWith(BubbleFile.PREFIX)) {
                return HudVariables.read(variable, context);
            }
            String name = variable.substring(BubbleFile.PREFIX.length());
            return switch (name) {
                case "name" -> talk.name.getString();
                case "page" -> (double) talk.speech.page();
                case "pages" -> (double) talk.speech.pages().size();
                case "done" -> talk.speech.done() ? 1.0 : 0.0;
                default -> talk.values.containsKey(name) ? talk.values.get(name) : talk.file.values().get(name).getString();
            };
        };
    }

    /** The longest line of every page, so that the bubble does not change from one to the next, and the parts on the left. */
    private static int width(BubbleFile file, Speech speech, Part.Frame frame) {
        int width = file.minWidth();
        for (List<String> page : speech.pages()) {
            for (String line : page) {
                width = Math.max(width, file.text().x() + frame.font().width(line) + file.text().right());
            }
        }
        for (BubbleFile.Placed placed : file.parts()) {
            if (placed.anchor().fx() == 0F && placed.part().when().test(frame.values())) {
                Part.Span span = placed.part().span().apply(frame);
                width = Math.max(width, placed.part().x() + (int) Math.ceil(span.left() + span.width()) + file.text().right());
            }
        }
        return width;
    }

    /** Puts the origin on the tip of the tail, one unit being one pixel of the bubble, y downwards and z towards the camera. */
    private static void place(PoseStack pose, Entity speaker, Camera camera, Matrix4f projection, int windowHeight, int total,
            float partialTick) {
        Vec3 offset = speaker.getPosition(partialTick).add(0.0, speaker.getBbHeight() + ABOVE_HEAD, 0.0).subtract(camera.getPosition());
        float halfView = 1F / projection.m11();
        int screen = Math.max(1, windowHeight);
        float pixels = Math.max(2F, screen / 390F);
        float scale = (float) Math.min(offset.length(), NEAR + (offset.length() - NEAR) * FAR_GROWTH) * 2F * halfView * pixels / screen;

        // up close the head leaves the screen: the bubble comes down just enough to stay readable
        Vector3f look = camera.getLookVector();
        Vector3f up = camera.getUpVector();
        double depth = offset.x * look.x() + offset.y * look.y() + offset.z * look.z();
        if (depth > 0.5) {
            double top = offset.x * up.x() + offset.y * up.y() + offset.z * up.z() + (total + 5) * scale;
            double excess = top - depth * halfView * 0.94;
            if (excess > 0.0) {
                offset = offset.add(0.0, -Math.min(excess / Math.max(0.5F, up.y()), speaker.getBbHeight() * 0.55), 0.0);
            }
        }
        // drawn one block away, smaller: it looks the same, and its layers stand well apart in the depth buffer
        float closer = 1F / (float) Math.max(0.1, offset.length());
        pose.translate(offset.x * closer, offset.y * closer, offset.z * closer);
        pose.mulPose(camera.rotation());
        pose.scale(scale * closer, -scale * closer, scale * closer);
    }

    private static void frame(GuiGraphics g, BubbleFile file, int width, int height) {
        BubbleFile.Frame f = file.frame();
        if (f == null) {
            g.fill(1, 1, width - 1, height - 1, PLAIN_PANEL);
            g.renderOutline(0, 0, width, height, PLAIN_BORDER);
            return;
        }
        int[] fromX = {0, f.left(), f.width() - f.right(), f.width()};
        int[] fromY = {0, f.top(), f.height() - f.bottom(), f.height()};
        int[] toX = {0, f.left(), width - f.right(), width};
        int[] toY = {0, f.top(), height - f.bottom(), height};
        // one draw for all the pieces: a small texture makes hundreds of them
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                tiled(buffer, g.pose().last().pose(), f, fromX[column], fromY[row], fromX[column + 1] - fromX[column], fromY[row + 1] - fromY[row],
                        toX[column], toY[row], toX[column + 1], toY[row + 1]);
            }
        }
        RenderSystem.setShaderTexture(0, f.texture());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }

    /** Fills a rectangle by repeating a piece of the texture: stretched, its pixels would no longer be square. */
    private static void tiled(BufferBuilder buffer, Matrix4f pose, BubbleFile.Frame f, int u, int v, int w, int h, int left, int top,
            int right, int bottom) {
        if (w <= 0 || h <= 0) {
            return;
        }
        for (int y = top; y < bottom; y += h) {
            for (int x = left; x < right; x += w) {
                int endX = Math.min(x + w, right);
                int endY = Math.min(y + h, bottom);
                float u0 = (float) u / f.width();
                float v0 = (float) v / f.height();
                float u1 = (float) (u + endX - x) / f.width();
                float v1 = (float) (v + endY - y) / f.height();
                buffer.addVertex(pose, x, y, 0F).setUv(u0, v0);
                buffer.addVertex(pose, x, endY, 0F).setUv(u0, v1);
                buffer.addVertex(pose, endX, endY, 0F).setUv(u1, v1);
                buffer.addVertex(pose, endX, y, 0F).setUv(u1, v0);
            }
        }
    }

    private static void tail(GuiGraphics g, BubbleFile file, int width, int height) {
        BubbleFile.Tail tail = file.tail();
        if (tail != null) {
            // the plain panel turns it off once drawn
            RenderSystem.enableBlend();
            g.blit(tail.texture(), width / 2 - tail.width() / 2, height - tail.overlap(), 0, 0, tail.width(), tail.height(),
                    tail.width(), tail.height());
        } else if (file.frame() == null) {
            for (int i = 0; i < PLAIN_TAIL; i++) {
                int half = PLAIN_TAIL - i;
                g.fill(width / 2 - half, height + i - 1, width / 2 + half, height + i, PLAIN_BORDER);
                if (half > 1) {
                    g.fill(width / 2 - half + 1, height + i - 1, width / 2 + half - 1, height + i, PLAIN_PANEL | 0xFF000000);
                }
            }
        }
    }
}
