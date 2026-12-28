package dev.qtiers;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Drag the opponent HUD to where you want it. Shows your own tiers as a preview. */
public class QTiersHudEditScreen extends Screen {
    private final @Nullable Screen parent;
    private boolean dragging;
    /** Where inside the box it was grabbed, so it doesn't jump to the cursor. */
    private double grabX, grabY;

    public QTiersHudEditScreen(@Nullable Screen parent) {
        super(Component.literal("Move opponent HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int y = height - 28;
        addRenderableWidget(Ui.button(width / 2 - 102, y, 100, 20, "Reset", b -> {
            QTiersConfig.get().opponentHudX = 0;
            QTiersConfig.get().opponentHudY = 0;
        }));
        addRenderableWidget(Ui.primary(width / 2 + 2, y, 100, 20, Component.translatable("gui.done"), b -> onClose()));
    }

    private OpponentHud.Box previewBox() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) return OpponentHud.build(minecraft.player.getUUID(), minecraft.player.getGameProfile().name());
        return OpponentHud.build(new UUID(0, 0), "Opponent");
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context) {
        int mouseX = context.mouseX(), mouseY = context.mouseY();
        float deltaTicks = context.partialTicks();
        // Keep the game visible in a world so the HUD can be placed against it
        if (minecraft == null || minecraft.level == null) super.extractBackground(context);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        int mouseX = context.mouseX(), mouseY = context.mouseY();
        float deltaTicks = context.partialTicks();
        Theme.smooth = true;
        super.extractRenderState(context);
        // The HUD itself is drawn as it looks in game
        Theme.smooth = false;
        OpponentHud.Box box = previewBox();
        int[] pos = OpponentHud.position(box, width, height);
        OpponentHud.draw(context, box, pos[0], pos[1]);
        boolean hover = dragging || inside(box, pos, mouseX, mouseY);
        Ui.outline(context, pos[0] - 2, pos[1] - 2, OpponentHud.scaledWidth(box) + 4, OpponentHud.scaledHeight(box) + 4,
                Theme.radius() + 2, hover ? Theme.accent() : 0x80FFFFFF);
        Theme.smooth = true;
        Component hint = Component.literal("Drag the box to move the opponent HUD");
        int hintW = Ui.width(hint) + 16;
        Ui.rect(context, (width - hintW) / 2, height - 47, hintW, 16, 8, Theme.palette().panel());
        Ui.centered(context, hint, width / 2, height - 43, Theme.palette().text());
        Theme.smooth = false;
    }

    private static boolean inside(OpponentHud.Box box, int[] pos, double mx, double my) {
        return mx >= pos[0] && mx < pos[0] + OpponentHud.scaledWidth(box) && my >= pos[1] && my < pos[1] + OpponentHud.scaledHeight(box);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        OpponentHud.Box box = previewBox();
        int[] pos = OpponentHud.position(box, width, height);
        if (click.isLeftMouse() && inside(box, pos, click.x(), click.y())) {
            dragging = true;
            grabX = click.x() - pos[0];
            grabY = click.y() - pos[1];
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double offsetX, double offsetY) {
        if (!dragging) return super.mouseDragged(click, offsetX, offsetY);
        OpponentHud.Box box = previewBox();
        int freeX = Math.max(1, width - OpponentHud.scaledWidth(box) - 2 * OpponentHud.MARGIN);
        int freeY = Math.max(1, height - OpponentHud.scaledHeight(box) - 2 * OpponentHud.MARGIN);
        QTiersConfig config = QTiersConfig.get();
        config.opponentHudX = OpponentHud.clamp((click.x() - grabX - OpponentHud.MARGIN) / freeX);
        config.opponentHudY = OpponentHud.clamp((click.y() - grabY - OpponentHud.MARGIN) / freeY);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (dragging) {
            dragging = false;
            QTiersConfig.save();
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public void onClose() {
        QTiersConfig.save();
        Minecraft.getInstance().gui.setScreen(parent);
    }
}
