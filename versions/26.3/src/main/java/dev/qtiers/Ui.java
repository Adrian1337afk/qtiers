package dev.qtiers;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

/** Drawing helpers for the themed QTiers screens: rounded panels, switches, sliders and buttons. */
public final class Ui {
    private Ui() {}

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static int inset(int r, int row) {
        double dy = r - row - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    /** Filled rectangle with rounded corners. */
    public static void rect(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            c.fill(x, y, x + w, y + h, color);
            return;
        }
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            c.fill(x + in, y + i, x + w - in, y + i + 1, color);
            c.fill(x + in, y + h - 1 - i, x + w - in, y + h - i, color);
        }
    }

    /** One-pixel rounded outline. */
    public static void outline(GuiGraphicsExtractor c, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        c.fill(x + r, y, x + w - r, y + 1, color);
        c.fill(x + r, y + h - 1, x + w - r, y + h, color);
        c.fill(x, y + r, x + 1, y + h - r, color);
        c.fill(x + w - 1, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int from = inset(r, i);
            int to = Math.max(from + 1, i == 0 ? r : inset(r, i - 1));
            c.fill(x + from, y + i, x + to, y + i + 1, color);
            c.fill(x + w - to, y + i, x + w - from, y + i + 1, color);
            c.fill(x + from, y + h - 1 - i, x + to, y + h - i, color);
            c.fill(x + w - to, y + h - 1 - i, x + w - from, y + h - i, color);
        }
    }

    /** Theme text: no shadow, like a modern UI; colors from styled parts of the text win. */
    public static void text(GuiGraphicsExtractor c, Component text, int x, int y, int color) {
        c.text(font(), text, x, y, color, false);
    }

    public static void text(GuiGraphicsExtractor c, String text, int x, int y, int color) {
        c.text(font(), text, x, y, color, false);
    }

    public static void centered(GuiGraphicsExtractor c, Component text, int cx, int y, int color) {
        c.text(font(), text, cx - font().width(text) / 2, y, color, false);
    }

    /** Text cut with "…" to fit {@code maxWidth}. */
    public static void clipped(GuiGraphicsExtractor c, Component text, int x, int y, int maxWidth, int color) {
        Font f = font();
        if (f.width(text) <= maxWidth) {
            text(c, text, x, y, color);
        } else {
            String s = f.plainSubstrByWidth(text.getString(), Math.max(0, maxWidth - f.width("…"))) + "…";
            text(c, Component.literal(s).setStyle(text.getStyle()), x, y, color);
        }
    }

    /** On/off switch, 22x12. {@code t} runs from 0 (off) to 1 (on) so it can animate. */
    public static void toggle(GuiGraphicsExtractor c, int x, int y, float t, boolean hovered) {
        Theme.Palette p = Theme.palette();
        int track = Theme.mix(hovered ? Theme.mix(p.control(), p.text(), 0.12f) : p.control(), Theme.accent(), t);
        rect(c, x, y, 22, 12, 6, track);
        int knobX = x + 2 + Math.round(10 * t);
        rect(c, knobX, y + 2, 8, 8, 4, 0xFFFFFFFF);
    }

    /** Slider track with the filled part in the accent color and a round knob. */
    public static void slider(GuiGraphicsExtractor c, int x, int y, int w, double fraction, boolean active) {
        Theme.Palette p = Theme.palette();
        int filled = (int) Math.round(w * Math.max(0, Math.min(1, fraction)));
        rect(c, x, y + 4, w, 4, 2, p.control());
        rect(c, x, y + 4, Math.max(4, filled), 4, 2, Theme.accent());
        int knob = Math.max(x, Math.min(x + w - 10, x + filled - 5));
        rect(c, knob, y + 1, 10, 10, 5, active ? Theme.mix(0xFFFFFFFF, Theme.accent(), 0.25f) : 0xFFFFFFFF);
    }

    /** Button body: accent-filled when primary, card colored otherwise. */
    public static void button(GuiGraphicsExtractor c, int x, int y, int w, int h, Component label, boolean hovered, boolean active, boolean primary) {
        Theme.Palette p = Theme.palette();
        int bg;
        int fg;
        if (primary) {
            bg = hovered ? Theme.mix(Theme.accent(), 0xFFFFFFFF, 0.15f) : Theme.accent();
            fg = Theme.onAccent();
        } else {
            bg = hovered ? Theme.mix(p.control(), p.text(), 0.12f) : p.control();
            fg = p.text();
        }
        if (!active) {
            bg = Theme.alpha(bg, 0x80);
            fg = p.textMuted();
        }
        rect(c, x, y, w, h, Theme.radius(), bg);
        Font f = font();
        int tw = f.width(label);
        if (tw > w - 6) {
            clipped(c, label, x + 3, y + (h - 8) / 2, w - 6, fg);
        } else {
            text(c, label, x + (w - tw) / 2, y + (h - 8) / 2, fg);
        }
    }

    /** A vanilla button drawn in the theme, so screens keep keyboard navigation and narration. */
    public static final class ThemedButton extends Button {
        private final boolean primary;

        public ThemedButton(int x, int y, int w, int h, net.minecraft.network.chat.Component message, OnPress onPress, boolean primary) {
            super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
            this.primary = primary;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
            button(context, getX(), getY(), getWidth(), getHeight(), getMessage(), isHoveredOrFocused(), active, primary);
        }
    }

    public static ThemedButton button(int x, int y, int w, int h, String label, Button.OnPress onPress) {
        return new ThemedButton(x, y, w, h, net.minecraft.network.chat.Component.literal(label), onPress, false);
    }

    public static ThemedButton primary(int x, int y, int w, int h, Component label, Button.OnPress onPress) {
        return new ThemedButton(x, y, w, h, label, onPress, true);
    }

    /** Search box without vanilla's frame; draw {@link #searchBox} behind it. */
    public static EditBox searchField(Font tr, int x, int y, int w, EditBox previous) {
        EditBox field = new EditBox(tr, x + 16, y + 6, w - 20, 10, Component.literal("Search player"));
        field.setBordered(false);
        field.setMaxLength(16);
        field.setTextColor(Theme.palette().text());
        if (previous != null) field.setValue(previous.getValue());
        return field;
    }

    /** Rounded frame and magnifier glyph for a {@link #searchField} placed at the same x, y, w (height 20). */
    public static void searchBox(GuiGraphicsExtractor c, EditBox field, int x, int y, int w) {
        Theme.Palette p = Theme.palette();
        boolean focused = field.isFocused();
        rect(c, x, y, w, 20, Theme.radius(), p.card());
        outline(c, x, y, w, 20, Theme.radius(), focused ? Theme.accent() : p.border());
        text(c, Component.literal("⌕").withStyle(ChatFormatting.BOLD), x + 5, y + 6, p.textMuted());
        // Own placeholder: vanilla's is drawn with a shadow, which looks wrong on the light style
        if (field.getValue().isEmpty() && !focused) text(c, "Search player...", x + 16, y + 6, p.textMuted());
    }

    /** Panel behind a whole screen: rounded, bordered, with a header strip. */
    public static void window(GuiGraphicsExtractor c, int x, int y, int w, int h, Component title) {
        Theme.Palette p = Theme.palette();
        rect(c, x, y, w, h, Theme.radius() + 2, p.panel());
        outline(c, x, y, w, h, Theme.radius() + 2, p.border());
        centered(c, title.copy().withStyle(ChatFormatting.BOLD), x + w / 2, y + 8, p.text());
        c.fill(x + w / 2 - 12, y + 19, x + w / 2 + 12, y + 20, Theme.accent());
    }
}
