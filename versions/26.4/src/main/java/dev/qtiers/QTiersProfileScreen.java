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
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;

import java.util.Comparator;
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
    private static final int SEARCH_W = 110;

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
        // Bottom-left search box: type a name, press Enter to look that player up
        search = addRenderableWidget(Ui.searchField(font, 12, y, SEARCH_W, search));

        // Buttons stay centred unless that would cover the search box; then they shrink to fit beside it
        int buttonW = 100;
        int startX = width / 2 - 154;
        int minX = 12 + SEARCH_W + 6;
        if (startX < minX) {
            buttonW = Math.min(100, (width - minX - 10 - 8) / 3);
            startX = minX;
        }
        addRenderableWidget(Ui.button(startX, y, buttonW, 20, "NameMC",
                b -> ConfirmLinkScreen.confirmLinkNow(this, java.net.URI.create("https://namemc.com/profile/" + java.net.URLEncoder.encode(playerId, java.nio.charset.StandardCharsets.UTF_8)), true)));
        addRenderableWidget(Ui.primary(startX + buttonW + 4, y, buttonW, 20, Component.translatable("gui.done"), b -> onClose()));
        addRenderableWidget(Ui.button(startX + 2 * (buttonW + 4), y, buttonW, 20, "Settings",
                b -> minecraft.gui.setScreen(new QTiersConfigScreen(this))));
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (searchEntered(search, input)) {
            String name = search.getValue();
            Screen back = parent;
            onClose();
            minecraft.gui.setScreen(new QTiersProfileScreen(name, back));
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
        float deltaTicks = context.partialTicks();
        Ui.window(context, 4, 4, width - 8, height - 8, Component.literal(displayName));
        Ui.searchBox(context, search, 12, height - 32, SEARCH_W);
        super.extractRenderState(context);

        // Like the Tiers mod: skin on top in the middle, the sites side by side below it
        int top = 26;
        int bottom = height - 40;
        int skinH = Math.max(40, (bottom - top) / 4);
        renderSkin(context, width / 2 - skinH / 2, top, skinH, skinH);

        TierSource[] sources = TierSource.values();
        int cols = sources.length > 6 ? 4 : Math.min(3, sources.length);
        int rows = (sources.length + cols - 1) / cols;
        int gridY = top + skinH + 6;
        int cellW = (width - 24) / cols;
        int cellH = (bottom - gridY) / rows;
        for (int i = 0; i < sources.length; i++) {
            renderPanel(context, sources[i], 12 + (i % cols) * cellW, gridY + (i / cols) * cellH, cellW, cellH - 4, mouseX, mouseY);
        }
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

    /** One site: name, summary line, then a grid of mode icons with the tier (and higher peak) under each. */
    private void renderPanel(GuiGraphicsExtractor context, TierSource source, int x, int y, int w, int h, int mouseX, int mouseY) {
        Theme.Palette pal = Theme.palette();
        int cx = x + w / 2;
        Ui.rect(context, x + 2, y, w - 4, h, Theme.radius(), pal.card());
        Ui.centered(context, Component.literal(source.displayName).withStyle(s -> s.withColor(source.color).withBold(true)), cx, y + 4, pal.text());

        Component status = null;
        int statusColor = pal.textMuted();
        Optional<TierProfile> profile = profiles.get(source);
        if (failedSites.contains(source)) {
            status = Component.literal("Couldn't load");
            statusColor = 0xFFEF4444;
        } else if (profile == null) {
            status = Component.literal("Loading...");
            statusColor = pal.textDim();
        } else if (profile.isEmpty() || !profile.get().isRanked()) {
            status = Component.literal("Not ranked");
        }
        if (status != null) {
            Ui.centered(context, status, cx, y + 16, statusColor);
            return;
        }

        TierProfile p = profile.get();
        String stats = p.summary();
        // Narrow panels: drop trailing parts like the points total rather than overflow
        while (font.width(stats) > w - 10 && stats.contains(" · ")) stats = stats.substring(0, stats.lastIndexOf(" · "));
        if (!p.region().isEmpty() && font.width(stats + " · " + p.region()) <= w - 10) stats += " · " + p.region();
        Ui.centered(context, Component.literal(stats), cx, y + 16, pal.textDim());

        List<Ranking> rankings = p.rankings().values().stream().sorted(Comparator.comparingInt(Ranking::score)).toList();
        int slotW = 24;
        int perRow = Math.max(1, Math.min(rankings.size(), (w - 8) / slotW));
        int gridTop = y + 28;
        int rowsNeeded = (rankings.size() + perRow - 1) / perRow;
        // Big icons only when every ranking still fits with them
        int iconScale = rowsNeeded * 28 <= y + h - gridTop ? 2 : 1;
        int slotH = 9 * iconScale + 10;
        int slots = perRow * Math.max(1, (y + h - gridTop) / slotH);
        int hidden = 0;
        if (rankings.size() > slots) {
            // Keep the best; the last slot says how many are left out
            hidden = rankings.size() - (slots - 1);
            rankings = rankings.subList(0, slots - 1);
        }
        int total = rankings.size() + (hidden > 0 ? 1 : 0);

        Component hovered = null;
        for (int i = 0; i < total; i++) {
            int rowCount = Math.min(perRow, total - (i / perRow) * perRow);
            int sx = cx - rowCount * slotW / 2 + (i % perRow) * slotW;
            int sy = gridTop + (i / perRow) * slotH;
            int scx = sx + slotW / 2;
            int labelY = sy + 9 * iconScale + 1;
            if (i == rankings.size()) {
                Ui.centered(context, Component.literal("+" + hidden), scx, labelY, pal.textMuted());
                break;
            }
            Ranking r = rankings.get(i);

            Component icon = ModeTexts.icon(source, r.mode());
            context.pose().pushMatrix();
            context.pose().translate(scx - font.width(icon) * iconScale / 2f, sy);
            context.pose().scale(iconScale, iconScale);
            context.text(font, icon, 0, 0, 0xFFFFFFFF, false);
            context.pose().popMatrix();

            Component label = Component.literal(r.label()).withStyle(s -> s.withColor(r.color()));
            // A higher peak gets an arrow here and the full peak in the tooltip
            if (r.hasHigherPeak()) label = label.copy().append(Component.literal("↑").withStyle(ChatFormatting.DARK_GRAY));
            Ui.centered(context, label, scx, labelY, pal.text());
            if (mouseX >= sx && mouseX < sx + slotW && mouseY >= sy && mouseY < sy + slotH) {
                hovered = Component.literal(GameModes.get(r.mode()).title() + (r.hasHigherPeak()
                        ? " · peak " + Ranking.tierLabel(r.peakTier(), r.peakPos()) : ""));
            }
        }
        if (hovered != null) context.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
    }

    /** Not removed(): that also fires when NameMC confirm / Settings open on top of this screen. */
    @Override
    public void onClose() {
        closed = true;
        if (skinState == SkinState.LOADED) minecraft.getTextureManager().release(skinId);
        minecraft.gui.setScreen(parent);
    }
}
