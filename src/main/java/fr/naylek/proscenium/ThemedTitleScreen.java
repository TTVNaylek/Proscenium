package fr.naylek.proscenium;

import com.mojang.authlib.minecraft.BanDetails;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.realmsclient.RealmsMainScreen;
import fr.naylek.proscenium.platform.Platform;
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

/**
 * A title screen entirely described by a {@link TitleTheme}: logo and button column, animated background behind.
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
    private CursorEffects effects;
    /** Début de l'entrée en scène, ou 0 si elle ne se joue pas. */
    private long introAt;
    private boolean introDecided;

    /**
     * Creates the screen.
     *
     * @param theme theme to display, usually from {@link TitleTheme#load}
     */
    public ThemedTitleScreen(TitleTheme theme) {
        super(Component.translatable("narrator.screen.title"));
        this.theme = theme;
    }

    /** Rejoue le fondu et l'entrée en scène au prochain affichage. */
    static void replayIntro() {
        faded = false;
    }

    TitleTheme theme() {
        return theme;
    }

    @Override
    protected void init() {
        if (effects == null) {
            effects = new CursorEffects(theme.cursor());
        }
        if (!introDecided) {
            introDecided = true;
            introAt = !faded && theme.layout().intro() && ParallaxBackground.motion() > 0 ? Util.getMillis() : 0L;
        }
        TitleTheme.Layout layout = theme.layout();
        TitleTheme.Logo logo = theme.logo();
        logoScale = Math.max(1, Math.min(width / 427, height / 240));
        int columnW = logo.width() * logoScale;
        int margin = Math.max(10, width * layout.columnPercent() / 100);
        columnX = switch (layout.side()) {
            case 1 -> width - columnW - margin;
            case 0 -> (width - columnW) / 2;
            default -> margin;
        };
        int blockH = logo.height() * logoScale + layout.logoGap() + (theme.buttons().size() - 1) * layout.buttonStep() + 22;
        logoY = Math.max(6, (height - 14 - blockH) / 2);

        int x = columnX + (columnW - layout.buttonWidth()) / 2;
        int y = logoY + logo.height() * logoScale + layout.logoGap();
        Component disabled = multiplayerDisabledReason();

        for (String id : theme.buttons()) {
            ThemedButton made = menuButton(id, x, y, layout.buttonWidth(), false);
            if (made != null) {
                if (introAt != 0L) {
                    // la colonne de droite entre par la droite, celle du centre monte du bas
                    int fromX = layout.side() == 1 ? width - x + 10 : layout.side() == 0 ? 0 : -(x + layout.buttonWidth() + 10);
                    made.appear(introAt + 250 + (y - logoY) * 3L, fromX, layout.side() == 0 ? height - y + 10 : 0);
                }
                y += layout.buttonStep();
                lock(made, id, disabled);
            }
        }
        List<String> icons = theme.iconButtons() == null ? List.of() : theme.iconButtons();
        for (int i = 0; i < icons.size(); i++) {
            // à l'opposé de la colonne quand elle est à droite
            int iconX = layout.side() == 1 ? 8 + i * 26 : width - 4 - (icons.size() - i) * 26;
            ThemedButton made = menuButton(icons.get(i), iconX, 8, 22, true);
            if (made != null) {
                made.setTooltip(Tooltip.create(made.getMessage()));
                if (introAt != 0L) {
                    made.appear(introAt + 700 + i * 90L, 0, -40);
                }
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
                if (!Platform.hasModList()) {
                    return null;
                }
                key = "proscenium.menu.mods";
                action = () -> Platform.modList(this).ifPresent(minecraft::setScreen);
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

        effects.light(g, mouseX, mouseY);

        // dark veil behind the column, for readability: solid under it, fading over 100 pixels towards the scenery
        int columnW = theme.logo().width() * logoScale;
        int veil = TitleTheme.rgb(theme.colors().veil());
        int strength = theme.colors().veilAlpha();
        int side = theme.layout().side();
        int reach = side == 0 ? 30 : Math.min(columnX, width - columnX - columnW) - 40;
        int left = side == -1 ? 0 : columnX - reach;
        int right = side == 1 ? width : columnX + columnW + reach;
        g.fill(left, 0, right, height, strength << 24 | veil);
        for (int i = 0; i < 20; i++) {
            int alpha = strength * (19 - i) / 20;
            if (side != -1) {
                g.fill(left - 5 - i * 5, 0, left - i * 5, height, alpha << 24 | veil);
            }
            if (side != 1) {
                g.fill(right + i * 5, 0, right + 5 + i * 5, height, alpha << 24 | veil);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        logo(g);

        if (theme.subtitleKey() != null) {
            subtitle(g, columnX + theme.logo().width() * logoScale / 2, logoY + theme.logo().height() * logoScale);
        }

        g.drawString(font, theme.brand() + " " + version(theme.modId()), 4, height - 21,
                TitleTheme.rgb(theme.colors().brandText()));
        g.drawString(font, "Minecraft " + SharedConstants.getCurrentVersion().getName() + " - " + Platform.loader(), 4, height - 11, TitleTheme.rgb(theme.colors().versionText()));

        effects.sparks(g, mouseX, mouseY);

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

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        effects.click(mouseX, mouseY);
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Logo: drops in on first display, floats, and now and then catches the light. */
    private void logo(GuiGraphics g) {
        TitleTheme.Logo logo = theme.logo();
        ResourceLocation texture = ResourceLocation.parse(logo.texture());
        double motion = ParallaxBackground.motion();
        double t = Util.getMillis() / 1000.0 % 3600.0 * motion;
        float offset = (float) (Math.sin(t * 1.4) * logo.bob() * Math.min(1, motion * 2));
        if (introAt != 0L) {
            float p = Math.max(0F, Math.min(1F, (Util.getMillis() - introAt) / 800F));
            // depasse un peu sa place puis y revient
            float back = 1F + 2.7F * (float) Math.pow(p - 1, 3) + 1.7F * (float) Math.pow(p - 1, 2);
            offset -= (1F - back) * (logoY + logo.height() * logoScale);
        }
        int w = logo.width() * logoScale;
        RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().translate(columnX, logoY + offset, 0);
        g.pose().scale(logoScale, logoScale, 1);
        g.blit(texture, 0, 0, 0, 0, logo.width(), logo.height(), logo.width(), logo.height());
        double sweep = t % 4.5 / 0.9;
        if (logo.shine() && sweep < 1) {
            int band = (int) (columnX - 30 + sweep * (w + 30));
            ParallaxBackground.blend(true);
            // trois bandes de plus en plus etroites : le reflet est plus vif au centre ; la hauteur laisse de la marge au flottement
            for (int step = 0; step < 3; step++) {
                g.enableScissor(band + step * 5, 0, band + 30 - step * 5, height);
                g.setColor(1, 1, 1, 0.28F);
                g.blit(texture, 0, 0, 0, 0, logo.width(), logo.height(), logo.width(), logo.height());
                g.disableScissor();
            }
            g.setColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
        }
        g.pose().popPose();
        RenderSystem.disableBlend();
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
        return Platform.modVersion(modId);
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
