package fr.naylek.proscenium;

import com.mojang.authlib.minecraft.BanDetails;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.realmsclient.RealmsMainScreen;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.Tooltip;
import java.util.List;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ModListScreen;

/**
 * A title screen entirely described by a {@link TitleTheme}: logo and button column on the left, animated background behind.
 * It gives access to everything the vanilla title screen offers.
 *
 * <p>Open it in place of the vanilla screen from {@code ScreenEvent.Opening}; see the README.</p>
 */
public class ThemedTitleScreen extends Screen {
    /** The fade from black only happens the first time the screen is shown in a session. */
    private static boolean faded;

    private final TitleTheme theme;
    private int logoScale;
    private int columnX;
    private int logoY;
    private long openedAt;

    /**
     * Creates the screen.
     *
     * @param theme theme to display, usually from {@link TitleTheme#load}
     */
    public ThemedTitleScreen(TitleTheme theme) {
        super(Component.translatable("narrator.screen.title"));
        this.theme = theme;
    }

    @Override
    protected void init() {
        TitleTheme.Layout layout = theme.layout();
        TitleTheme.Logo logo = theme.logo();
        logoScale = Math.max(1, Math.min(width / 427, height / 240));
        int columnW = logo.width() * logoScale;
        columnX = Math.max(10, width * layout.columnPercent() / 100);
        int blockH = logo.height() * logoScale + layout.logoGap() + (theme.buttons().size() - 1) * layout.buttonStep() + 22;
        logoY = Math.max(6, (height - 14 - blockH) / 2);

        int x = columnX + (columnW - layout.buttonWidth()) / 2;
        int y = logoY + logo.height() * logoScale + layout.logoGap();
        Component disabled = multiplayerDisabledReason();

        for (String id : theme.buttons()) {
            ThemedButton made = menuButton(id, x, y, layout.buttonWidth(), false);
            if (made != null) {
                y += layout.buttonStep();
                lock(made, id, disabled);
            }
        }
        List<String> icons = theme.iconButtons() == null ? List.of() : theme.iconButtons();
        for (int i = 0; i < icons.size(); i++) {
            ThemedButton made = menuButton(icons.get(i), width - 4 - (icons.size() - i) * 26, 8, 22, true);
            if (made != null) {
                made.setTooltip(Tooltip.create(made.getMessage()));
                lock(made, icons.get(i), disabled);
            }
        }

        Component credits = Component.translatable("title.credits");
        int creditsW = font.width(credits);
        addRenderableWidget(new PlainTextButton(width - creditsW - 3, height - 11, creditsW, 10, credits,
                b -> minecraft.setScreen(new CreditsAndAttributionScreen(this)), font));
    }

    /** The actions a theme can list; an unknown identifier is ignored (returns {@code null}). */
    private ThemedButton menuButton(String id, int x, int y, int w, boolean iconOnly) {
        String key;
        Runnable action;
        switch (id) {
            case "singleplayer" -> {
                key = "menu.singleplayer";
                action = () -> minecraft.setScreen(new SelectWorldScreen(this));
            }
            case "multiplayer" -> {
                key = "menu.multiplayer";
                action = () -> minecraft.setScreen(
                        minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this));
            }
            case "mods" -> {
                key = "fml.menu.mods";
                action = () -> minecraft.setScreen(new ModListScreen(this));
            }
            case "options" -> {
                key = "menu.options";
                action = () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options));
            }
            case "quit" -> {
                key = "menu.quit";
                action = minecraft::stop;
            }
            case "realms" -> {
                key = "menu.online";
                action = () -> minecraft.setScreen(new RealmsMainScreen(this));
            }
            case "language" -> {
                key = "options.language";
                action = () -> minecraft.setScreen(new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager()));
            }
            case "accessibility" -> {
                key = "options.accessibility";
                action = () -> minecraft.setScreen(new AccessibilityOptionsScreen(this, minecraft.options));
            }
            default -> {
                return null;
            }
        }
        return addRenderableWidget(new ThemedButton(theme, x, y, w, Component.translatable(key), id, iconOnly, action));
    }

    private static void lock(ThemedButton button, String id, Component reason) {
        if (reason != null && (id.equals("multiplayer") || id.equals("realms"))) {
            button.active = false;
            button.setTooltip(Tooltip.create(reason));
        }
    }

    private Component multiplayerDisabledReason() {
        if (minecraft.allowsMultiplayer()) {
            return null;
        }
        if (minecraft.isNameBanned()) {
            return Component.translatable("title.multiplayer.disabled.banned.name");
        }
        BanDetails ban = minecraft.multiplayerBan();
        if (ban == null) {
            return Component.translatable("title.multiplayer.disabled");
        }
        return Component.translatable(ban.expires() != null
                ? "title.multiplayer.disabled.banned.temporary" : "title.multiplayer.disabled.banned.permanent");
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        ParallaxBackground.render(g, theme.background(), width, height, mouseX * 2F / width - 1, mouseY * 2F / height - 1);

        // dark veil behind the left column, for readability
        int end = columnX * 2 + theme.logo().width() * logoScale;
        int veil = TitleTheme.rgb(theme.colors().veil());
        int strength = theme.colors().veilAlpha();
        g.fill(0, 0, end - 40, height, strength << 24 | veil);
        for (int i = 0; i < 20; i++) {
            int alpha = strength * (19 - i) / 20;
            g.fill(end - 40 + i * 5, 0, end - 35 + i * 5, height, alpha << 24 | veil);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().translate(columnX, logoY, 0);
        g.pose().scale(logoScale, logoScale, 1);
        TitleTheme.Logo logo = theme.logo();
        g.blit(ResourceLocation.parse(logo.texture()), 0, 0, 0, 0, logo.width(), logo.height(), logo.width(), logo.height());
        g.pose().popPose();
        RenderSystem.disableBlend();

        if (theme.subtitleKey() != null) {
            subtitle(g, columnX + logo.width() * logoScale / 2, logoY + logo.height() * logoScale);
        }

        g.drawString(font, theme.brand() + " " + version(theme.modId()), 4, height - 21,
                TitleTheme.rgb(theme.colors().brandText()));
        g.drawString(font, "Minecraft " + SharedConstants.getCurrentVersion().getName() + " - NeoForge "
                + version("neoforge"), 4, height - 11, TitleTheme.rgb(theme.colors().versionText()));

        if (!faded) {
            if (openedAt == 0L) {
                openedAt = Util.getMillis();
            }
            float progress = (Util.getMillis() - openedAt) / (float) Math.max(1L, theme.layout().fadeMillis());
            if (progress >= 1) {
                faded = true;
            } else {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(0, 0, width, height, (int) ((1 - progress) * 255) << 24);
                g.pose().popPose();
            }
        }
    }

    /** Letter-spaced subtitle between two rules. */
    private void subtitle(GuiGraphics g, int centerX, int y) {
        String text = Component.translatable(theme.subtitleKey()).getString();
        int[] chars = text.codePoints().toArray();
        int textW = font.width(text) + chars.length - 1;
        int x = centerX - textW / 2;
        for (int c : chars) {
            String s = Character.toString(c);
            g.drawString(font, s, x, y, TitleTheme.rgb(theme.colors().subtitle()));
            x += font.width(s) + 1;
        }
        int left = centerX - textW / 2;
        for (int x0 : new int[] {left - 26, left + textW + 5}) {
            g.fill(x0, y + 3, x0 + 20, y + 4, 0xFF000000 | TitleTheme.rgb(theme.colors().rule()));
            g.fill(x0, y + 4, x0 + 20, y + 5, 0xFF000000 | TitleTheme.rgb(theme.colors().ruleShadow()));
        }
    }

    private static String version(String modId) {
        return ModList.get().getModContainerById(modId)
                .map(mod -> mod.getModInfo().getVersion().toString()).orElse("?");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
