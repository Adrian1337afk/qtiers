package dev.qtiers;

import dev.qtiers.TierProfile.Ranking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** /qtiers <player>: full-body skin render plus every tier from each site. */
public class QTiersProfileScreen extends Screen {
    /**
     * Full-body renders, tried in order (same services the Tiers mod uses). Visage goes first:
     * mc-heads sometimes serves a stale default skin with a 200, which can't be detected.
     */
    private static final List<String> SKIN_RENDERERS = List.of(
            "https://visage.surgeplay.com/full/384/%s",
            "https://mc-heads.net/body/%s/256");
    private static final AtomicInteger TEXTURE_COUNTER = new AtomicInteger();
    /** Narrower on small windows, so the buttons keep their labels. */
    private int SEARCH_W = 110;

    private enum SkinState { LOADING, LOADED, FAILED }

    private final String query;
    private final Identifier skinId = Identifier.fromNamespaceAndPath(QTiers.MOD_ID, "skin/" + TEXTURE_COUNTER.incrementAndGet());

    private volatile String displayName;
    private volatile String playerId; // uuid when known, otherwise the name
    /** Filled per site as each lookup finishes; a site in {@code failedSites} couldn't be reached. */
    private final Map<TierSource, Optional<TierProfile>> profiles = new ConcurrentHashMap<>();
    private final Set<TierSource> failedSites = ConcurrentHashMap.newKeySet();
    private volatile SkinState skinState = SkinState.LOADING;
    private int skinWidth;
    private int skinHeight;
    private boolean closed;
    private EditBox search;

    /** Screen to go back to on Done (the online players list or leaderboard); null closes to the game. */
    private final Screen parent;

    public QTiersProfileScreen(String playerName) {
        this(playerName, null);
    }

    public QTiersProfileScreen(String playerName, Screen parent) {
        super(Component.literal(playerName));
        this.parent = parent;
        this.query = playerName;
        this.displayName = playerName;
        this.playerId = playerName;
        load();
    }

    private void load() {
        Minecraft minecraft = Minecraft.getInstance();
        TierApi.resolvePlayer(query).thenAccept(resolved -> {
            resolved.ifPresent(r -> {
                playerId = r[0];
                displayName = r[1];
            });
            loadSkin(0);
        });
        TierApi.lookupEach(query).forEach((source, future) -> future.whenComplete((result, err) -> minecraft.execute(() -> {
            if (err != null) {
                failedSites.add(source);
                return;
            }
            profiles.put(source, result);
            // Use the site's capitalisation if Mojang didn't resolve the name
            if (displayName.equals(query)) {
                result.map(TierProfile::name).filter(n -> !n.isBlank()).ifPresent(n -> displayName = n);
            }
        })));
    }

    private void loadSkin(int rendererIndex) {
        if (rendererIndex >= SKIN_RENDERERS.size()) {
            skinState = SkinState.FAILED;
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        TierApi.fetchBytes(SKIN_RENDERERS.get(rendererIndex).formatted(java.net.URLEncoder.encode(playerId, java.nio.charset.StandardCharsets.UTF_8))).whenComplete((bytes, err) -> {
            if (err != null) {
                loadSkin(rendererIndex + 1);
                return;
            }
            minecraft.execute(() -> {
                if (closed) return;
                try {
                    NativeImage image = NativeImage.read(bytes);
                    skinWidth = image.getWidth();
                    skinHeight = image.getHeight();
                    minecraft.getTextureManager().registerProvider(skinId, new ExternalTextureProvider(TextureResources.from2dImage(() -> "qtiers skin", image)));
                    skinState = SkinState.LOADED;
                } catch (Exception e) {
                    QTiers.LOGGER.warn("Could not decode skin render for {}", query, e);
                    loadSkin(rendererIndex + 1);
                }
            });
        });
    }

    @Override
    protected void init() {
        int y = height - 32;
        SEARCH_W = width < 360 ? width / 6 : Math.min(110, width / 5);
        // Bottom-left search box: type a name, press Enter to look that player up
        search = addRenderableWidget(Ui.searchField(font, 12, y, SEARCH_W, search));

        int minX = 12 + SEARCH_W + 6;
        int buttonW = Math.min(90, (width - minX - 8) / 4 - 4);
        addRenderableWidget(Ui.button(minX, y, buttonW, 20, "NameMC",
                b -> ConfirmLinkScreen.confirmLinkNow(this, java.net.URI.create("https://namemc.com/profile/" + java.net.URLEncoder.encode(playerId, java.nio.charset.StandardCharsets.UTF_8)), true)));
        addRenderableWidget(Ui.button(minX + buttonW + 4, y, buttonW, 20, "Settings",
                b -> minecraft.gui.setScreen(Screens.settings(this))));
        addRenderableWidget(Ui.button(minX + 2 * (buttonW + 4), y, buttonW, 20, buttonW < 70 ? "Classic" : "Classic view", b -> {
            QTiersConfig.get().classicView = true;
            QTiersConfig.save();
            String name = query;
            Screen back = parent;
            onClose();
            minecraft.gui.setScreen(Screens.profile(name, back));
        }));
        addRenderableWidget(Ui.primary(minX + 3 * (buttonW + 4), y, buttonW, 20, Component.translatable("gui.done"), b -> onClose()));
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (searchEntered(search, input)) {
            String name = search.getValue();
            Screen back = parent;
            onClose();
            minecraft.gui.setScreen(Screens.profile(name, back));
            return true;
        }
        return super.keyPressed(input);
    }

    /** True when Enter was pressed in the search box with a name long enough to look up. */
    static boolean searchEntered(EditBox field, KeyEvent input) {
        return input.isConfirmation() && field != null && field.isFocused() && field.getValue().length() >= 3;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        int mouseX = context.mouseX(), mouseY = context.mouseY();
        Theme.smooth = true;
        Theme.Palette p = Theme.palette();
        context.fill(0, 0, width, height, p.text() == 0xFF16181D ? 0x60FFFFFF : 0x70000000);
        Ui.rect(context, 6, 4, width - 12, height - 8, 10, p.panel());
        Ui.searchBox(context, search, 12, height - 32, SEARCH_W);
        super.extractRenderState(context);
        Ui.text(context, Ui.big(displayName), 16, 14, p.text());

        int skinW = Math.max(60, width / 6);
        renderSkin(context, 10, 40, skinW, Math.max(20, height - 80));

        TierSource[] sources = TierSource.values();
        int left = 16 + skinW, cellW = (width - left - 10) / 3, cellH = (height - 74) / 2;
        Component hovered = null;
        for (int i = 0; i < sources.length; i++) {
            Component h = renderSite(context, sources[i], left + i % 3 * cellW, 34 + i / 3 * cellH, cellW - 6, cellH - 4, mouseX, mouseY);
            if (h != null) hovered = h;
        }
        if (hovered != null) context.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
        Theme.smooth = false;
    }

    /** One tier list: color bar, name, rank line, then a row per kit. Returns the tooltip under the mouse. */
    private Component renderSite(GuiGraphicsExtractor context, TierSource source, int x, int y, int w, int h,
                                 int mouseX, int mouseY) {
        Theme.Palette p = Theme.palette();
        Optional<TierProfile> profile = profiles.get(source);
        Ui.rect(context, x, y + 2, 16, 3, 1, 0xFF000000 | siteColor(source));
        Ui.text(context, Ui.title(source.displayName), x, y + 8, p.text());
        String status = failedSites.contains(source) ? "Couldn't load"
                : profile == null ? "Loading..."
                : profile.isEmpty() || !profile.get().isRanked() ? "Not ranked" : null;
        if (status != null) {
            Ui.text(context, status, x, y + 21, p.textMuted());
            return null;
        }
        String info = profile.get().summary();
        if (!profile.get().region().isEmpty()) info += " · " + profile.get().region();
        Ui.clipped(context, Component.literal(info), x, y + 21, w, p.textMuted());

        List<Ranking> kits = new java.util.ArrayList<>(profile.get().rankings().values());
        kits.sort(java.util.Comparator.comparingInt(QTiersProfileScreen::rung));
        int rows = Math.max(1, (h - 34) / 10);
        // Too many kits for one column: more columns without the kit names (hover shows them), "+N" for what still doesn't fit
        boolean tight = kits.size() > rows;
        int cols = Math.min(Math.max(1, w / 34), (kits.size() + rows - 1) / rows);
        int shown = kits.size() > rows * cols ? rows * cols - 1 : kits.size();
        int pitch = tight ? w / Math.max(1, cols) : w;
        Component hovered = null;
        for (int i = 0; i < shown; i++) {
            Ranking r = kits.get(i);
            int col = tight ? i / rows : 0, row = tight ? i % rows : i;
            int rx = x + col * pitch, ry = y + 34 + row * 10;
            String title = GameModes.get(r.mode()).title();
            context.text(font, ModeTexts.icon(source, r.mode()), rx, ry, 0xFFFFFFFF, false);
            int tier = r.retired() ? r.peakTier() : r.tier(), pos = r.retired() ? r.peakPos() : r.pos();
            Ui.text(context, r.label(), rx + 13, ry, 0xFF000000 | Ranking.tierColor(tier, pos));
            if (!tight) Ui.clipped(context, Component.literal(title), rx + 42, ry, w - 42, p.text());
            if (mouseX >= rx && mouseX < rx + pitch && mouseY >= ry - 1 && mouseY < ry + 9) {
                hovered = Component.literal(title + " · " + r.label()
                        + (r.hasHigherPeak() ? " · peak " + Ranking.tierLabel(r.peakTier(), r.peakPos()) : ""));
            }
        }
        if (shown < kits.size()) {
            Ui.text(context, "+" + (kits.size() - shown), x + shown / rows * pitch, y + 34 + shown % rows * 10, p.textMuted());
        }
        return hovered;
    }

    /** Best first; retired players count with their peak tier, as their label says. */
    private static int rung(Ranking r) {
        int tier = r.retired() ? r.peakTier() : r.tier();
        int pos = r.retired() ? r.peakPos() : r.pos();
        return (tier - 1) * 4 + pos;
    }

    /** PvPTiers' own red is too close to MCTiers' to tell them apart. */
    private static int siteColor(TierSource source) {
        return source == TierSource.PVPTIERS ? 0xF078C8 : source.color;
    }

    private void renderSkin(GuiGraphicsExtractor context, int x, int y, int w, int h) {
        int centerX = x + w / 2;
        switch (skinState) {
            case LOADING -> Ui.centered(context, Component.literal("Loading skin..."), centerX, y + h / 2, Theme.palette().textDim());
            case FAILED -> Ui.centered(context, Component.literal("Skin unavailable"), centerX, y + h / 2, 0xFFEF4444);
            case LOADED -> {
                float scale = Math.min((float) w / skinWidth, (float) h / skinHeight);
                int drawW = Math.round(skinWidth * scale);
                int drawH = Math.round(skinHeight * scale);
                context.blit(GuiPipeline.TEXTURED, skinId,
                        centerX - drawW / 2, y + (h - drawH) / 2, 0, 0, drawW, drawH, drawW, drawH);
            }
        }
    }

    /** Not removed(): that also fires when NameMC confirm / Settings open on top of this screen. */
    @Override
    public void onClose() {
        closed = true;
        if (skinState == SkinState.LOADED) minecraft.getTextureManager().release(skinId);
        minecraft.gui.setScreen(parent);
    }
}
