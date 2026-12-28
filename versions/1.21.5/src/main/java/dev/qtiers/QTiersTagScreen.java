package dev.qtiers;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.UUID;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * Settings shown on your own nametag: the tag is drawn large, and a callout on each part
 * of it changes that part. Clicking the part itself does the same as its callout.
 */
public class QTiersTagScreen extends Screen {
    private final Screen parent;

    /** The tag and where its parts are on screen, worked out in {@link #layout}. */
    private Text tag;
    private float scale;
    private int tagX, tagY, tagW, tagH, leftW, sepW, rightW, mid;
    private boolean draggingHeight;

    public QTiersTagScreen(Screen parent) {
        super(Text.literal("QTiers Settings"));
        this.parent = parent;
    }

    /** Splits the tag at the player's name: [left tiers][separator] name [separator][right tiers]. */
    private void layout() {
        UUID id = client.player != null ? client.player.getUuid() : client.getSession().getUuidOrNull();
        Text name = Text.literal(client.player != null ? client.player.getGameProfile().getName() : client.getSession().getUsername());
        tag = TierDisplay.decorate(id, name);
        List<Text> parts = tag.getSiblings();
        int at = -1;
        for (int i = 0; i < parts.size(); i++) if (parts.get(i) == name) at = i;

        int tw = textRenderer.getWidth(tag);
        // Whole screen pixels per font pixel, so the pixel font stays even
        float guiScale = (float) client.getWindow().getScaleFactor();
        scale = Math.max(1f, (float) Math.floor(Math.min(4f, (width - 40f) / (tw + 4)) * guiScale)) / guiScale;
        mid = height * 2 / 5 + 4;
        tagW = Math.round((tw + 4) * scale);
        tagH = Math.round(11 * scale);
        tagX = (width - tagW) / 2;
        tagY = mid - tagH / 2;

        // Widths in font units of the two sides, each including its separator
        int left = 0, right = 0, leftSep = 0, rightSep = 0;
        if (at == 2) {
            leftSep = textRenderer.getWidth(parts.get(1));
            left = textRenderer.getWidth(parts.get(0)) + leftSep;
        }
        if (at >= 0 && at + 2 < parts.size()) {
            rightSep = textRenderer.getWidth(parts.get(at + 1));
            right = rightSep + textRenderer.getWidth(parts.get(at + 2));
        }
        leftW = left;
        rightW = right;
        sepW = left > 0 ? leftSep : rightSep;
    }

    /** Screen x of a position measured in font units from the start of the tag. */
    private int at(float units) {
        return Math.round(tagX + (units + 2) * scale);
    }

    private int separatorX() {
        int tw = textRenderer.getWidth(tag);
        if (leftW > 0) return at(leftW - sepW / 2f);
        return rightW > 0 ? at(tw - rightW + sepW / 2f) : at(0);
    }

    private int nameX() {
        return at((leftW + textRenderer.getWidth(tag) - rightW) / 2f);
    }

    private int leftCenter() {
        return leftW > 0 ? at((leftW - sepW) / 2f) : width / 4;
    }

    private int rightCenter() {
        int tw = textRenderer.getWidth(tag);
        return rightW > 0 ? at(tw - (rightW - sepW) / 2f) : width * 3 / 4;
    }

    @Override
    protected void init() {
        layout();
        QTiersConfig c = QTiersConfig.get();
        int above = Math.max(26, tagY - 46);
        int below = tagY + tagH + 22;

        int half = width / 2 - 12;
        int leftCalloutW = calloutWidth("Left side", sites(QTiersConfig.Position.LEFT), half);
        int rightCalloutW = calloutWidth("Right side", sites(QTiersConfig.Position.RIGHT), half);
        addDrawableChild(new Callout(Math.clamp(leftCenter() - 30, 6, Math.max(6, width / 2 - 4 - leftCalloutW)), above, leftCalloutW,
                "Left side", sites(QTiersConfig.Position.LEFT), b -> open("TIERS")));
        addDrawableChild(new Callout(Math.clamp(rightCenter() - 30, width / 2 + 4, Math.max(width / 2 + 4, width - 6 - rightCalloutW)), above, rightCalloutW,
                "Right side", sites(QTiersConfig.Position.RIGHT), b -> open("TIERS")));

        String sep = c.separator.isEmpty() ? "None" : c.separator;
        int sepCalloutW = calloutWidth("Separator", sep, half);
        int sepX = Math.clamp(separatorX() - sepCalloutW / 2, 6, Math.max(6, width / 2 - sepCalloutW));
        addDrawableChild(new Callout(sepX, below, sepCalloutW, "Separator", sep, b -> nextSeparator()));

        int sliderW = Math.min(130, width / 2 - 20);
        int sliderX = Math.clamp(nameX(), sepX + sepCalloutW + 10, width - sliderW - 6);
        double opacity = c.customNametagBackground ? c.nametagOpacity / 100.0 : 0.25;
        Callout useGame = new Callout(sliderX, below + 26, sliderW, "", "Use the game's background", b -> {
            c.customNametagBackground = false;
            QTiersConfig.save();
            clearAndInit();
        });
        useGame.visible = c.customNametagBackground;
        addDrawableChild(new Slider(sliderX, below, sliderW, opacity,
                v -> "Background " + Math.round(v * 100) + "%", v -> {
            c.customNametagBackground = true;
            useGame.visible = true;
            c.nametagOpacity = (int) Math.round(v * 100);
        }));
        addDrawableChild(useGame);

        String[] labels = {"Tier lists", "General", "Opponent HUD", "Players", "Done"};
        ButtonWidget.PressAction[] actions = {
                b -> open("TIERS"), b -> open("GENERAL"), b -> open("HUD"),
                b -> client.setScreen(new QTiersLobbyScreen(this)),
                b -> close()};
        int perRow = width < 380 ? 3 : 5;
        int w = Math.min(84, (width - 16) / perRow - 4);
        int x = width / 2 - (perRow * (w + 4) - 4) / 2;
        for (int i = 0; i < labels.length; i++) {
            int bx = x + i % perRow * (w + 4), by = height - (perRow == 3 ? 52 : 28) + i / perRow * 24;
            addDrawableChild(i == labels.length - 1 ? Ui.primary(bx, by, w, 20, Text.literal(labels[i]), actions[i])
                    : Ui.button(bx, by, w, 20, labels[i], actions[i]));
        }
    }

    private int calloutWidth(String title, String value, int max) {
        boolean smooth = Theme.smooth;
        Theme.smooth = true;
        int w = Math.max(Ui.width(Text.literal(title)), Ui.width(Text.literal(value)));
        Theme.smooth = smooth;
        return Math.min(max, w + 2);
    }

    private void open(String page) {
        client.setScreen(new QTiersConfigScreen(this, page));
    }

    private void nextSeparator() {
        QTiersConfig c = QTiersConfig.get();
        int i = QTiersConfig.SEPARATORS.indexOf(c.separator);
        c.separator = QTiersConfig.SEPARATORS.get((i + 1) % QTiersConfig.SEPARATORS.size());
        QTiersConfig.save();
        clearAndInit();
    }

    /** "PvPTiers, highest kit", or "MCTiers +4, highest kit" when several sites share the side. */
    private String sites(QTiersConfig.Position position) {
        TierSource first = null;
        int n = 0;
        for (TierSource source : TierSource.values()) {
            if (QTiersConfig.get().site(source).position != position) continue;
            if (n++ == 0) first = source;
        }
        if (first == null) return "nothing";
        String mode = QTiersConfig.get().site(first).gamemode;
        String kit = GameModes.HIGHEST.equals(mode) ? "highest kit" : GameModes.get(mode).title();
        return first.displayName + (n > 1 ? " +" + (n - 1) : "") + ", " + kit;
    }

    // ------------------------------------------------------------------ mouse on the tag itself

    private boolean onRuler(double mx, double my) {
        return mx >= tagX + tagW + 2 && mx <= tagX + tagW + 16 && my >= tagY - 2 && my <= tagY + tagH + 2;
    }

    private void setHeight(double my) {
        double f = Math.clamp((tagY + tagH - my) / tagH, 0, 1);
        QTiersConfig.get().nametagHeight = Math.round(f * 20) / 20.0;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        double mx = mouseX, my = mouseY;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (onRuler(mx, my)) {
            draggingHeight = true;
            setHeight(my);
            return true;
        }
        if (my < tagY || my > tagY + tagH || mx < tagX || mx > tagX + tagW) return false;
        if (leftW > 0 && mx < at(leftW - sepW)) open("TIERS");
        else if (leftW > 0 && mx < at(leftW)) nextSeparator();
        else if (rightW > 0 && mx >= at(textRenderer.getWidth(tag) - rightW + textRenderer.getWidth(tag.getSiblings().get(tag.getSiblings().size() - 2)))) open("TIERS");
        else if (rightW > 0 && mx >= at(textRenderer.getWidth(tag) - rightW)) nextSeparator();
        else return false;
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double offsetX, double offsetY) {
        if (!draggingHeight) return super.mouseDragged(mouseX, mouseY, button, offsetX, offsetY);
        setHeight(mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingHeight) {
            draggingHeight = false;
            QTiersConfig.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!onRuler(mouseX, mouseY)) return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        QTiersConfig c = QTiersConfig.get();
        c.nametagHeight = Math.clamp(Math.round((c.nametagHeight + Math.signum(verticalAmount) * 0.05) * 20) / 20.0, 0, 1);
        QTiersConfig.save();
        return true;
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Screen.render draws the background over our panel in this version; it's drawn first in render() instead
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.renderBackground(context, mouseX, mouseY, deltaTicks);
        QTiersConfig c = QTiersConfig.get();
        // Tiers arrive a moment after the screen opens: place the callouts again when the tag changes width
        int before = tagW;
        layout();
        if (tagW != before) clearAndInit();

        Theme.smooth = true;
        Theme.Palette p = Theme.palette();
        Ui.dim(context, width, height);

        // Leader lines from each callout to its part of the tag
        int accent = Theme.accent();
        int above = Math.max(26, tagY - 46) + 22, below = tagY + tagH + 20;
        if (leftW > 0) context.fill(leftCenter(), above, leftCenter() + 1, tagY - 2, accent);
        if (rightW > 0) context.fill(rightCenter(), above, rightCenter() + 1, tagY - 2, accent);
        if (leftW > 0 || rightW > 0) context.fill(separatorX(), tagY + tagH + 2, separatorX() + 1, below, accent);
        context.fill(nameX(), tagY + tagH + 2, nameX() + 1, below, accent);

        super.render(context, mouseX, mouseY, deltaTicks);
        Ui.centered(context, Text.literal("Click a part of your tag to change it"), width / 2, 10, p.text());

        // Height ruler beside the tag, with a marker at the current height
        int rx = tagX + tagW + 6;
        context.fill(rx, tagY, rx + 1, tagY + tagH, accent);
        for (int i = 0; i <= 4; i++) {
            int ty = tagY + i * (tagH - 1) / 4;
            context.fill(rx, ty, rx + 4, ty + 1, accent);
        }
        int marker = tagY + tagH - 1 - (int) Math.round(Math.clamp(c.nametagHeight, 0, 1) * (tagH - 1));
        context.fill(rx - 1, marker - 1, rx + 7, marker + 1, p.text());
        Text h = Text.literal(String.format("height +%.2f", c.nametagHeight));
        Ui.text(context, h, Math.min(width - Ui.width(h) - 4, rx - Ui.width(h) / 2), tagY + tagH + 6, p.text());

        // The tag is a preview of the game's own, so it keeps the game's font
        int tw = textRenderer.getWidth(tag);
        context.getMatrices().push();
        context.getMatrices().translate(tagX, tagY, 0);
        context.getMatrices().scale(scale, scale, 1);
        int alpha = c.customNametagBackground ? c.nametagOpacity * 255 / 100 : 0x40;
        context.fill(0, 0, tw + 4, 11, alpha << 24);
        context.drawText(textRenderer, tag, 2, 2, 0xFFFFFFFF, true);
        context.getMatrices().pop();
        Theme.smooth = false;
    }

    @Override
    public void close() {
        QTiersConfig.save();
        client.setScreen(parent);
    }

    /** A clickable label: a heading in the accent color over its current value. */
    private static final class Callout extends ButtonWidget {
        private final String title, value;

        Callout(int x, int y, int w, String title, String value, PressAction press) {
            super(x, y, w, title.isEmpty() ? 12 : 22, net.minecraft.text.Text.literal(title.isEmpty() ? value : title + ": " + value), press, DEFAULT_NARRATION_SUPPLIER);
            this.title = title;
            this.value = value;
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
            Theme.Palette p = Theme.palette();
            int y = getY() + 1;
            if (!title.isEmpty()) {
                Ui.text(context, title, getX(), y, Theme.accent());
                y += 11;
            }
            Ui.clipped(context, net.minecraft.text.Text.literal(value), getX(), y, getWidth(), p.text());
            if (isHovered() || isFocused()) context.fill(getX(), getY() + getHeight(), getX() + getWidth(), getY() + getHeight() + 1, Theme.accent());
        }
    }

    /** A vanilla slider over 0..1, drawn as a heading over its track. */
    private static final class Slider extends SliderWidget {
        private final DoubleFunction<String> label;
        private final DoubleConsumer apply;

        Slider(int x, int y, int w, double value, DoubleFunction<String> label, DoubleConsumer apply) {
            super(x, y, w, 24, Text.literal(label.apply(value)), value);
            this.label = label;
            this.apply = apply;
        }

        @Override
        public void renderWidget(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
            Ui.text(context, getMessage(), getX(), getY() + 1, Theme.accent());
            // The same 4px inset vanilla uses to turn the mouse position into a value
            Ui.slider(context, getX() + 4, getY() + 11, getWidth() - 8, value, isHovered() || isFocused());
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(label.apply(value)));
        }

        @Override
        protected void applyValue() {
            apply.accept(value);
        }
    }
}
