package dev.qtiers;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

/** Drag the opponent HUD to where you want it. Shows your own tiers as a preview. */
public class QTiersHudEditScreen extends Screen {
    private final @Nullable Screen parent;
    private boolean dragging;
    /** Where inside the box it was grabbed, so it doesn't jump to the cursor. */
    private double grabX, grabY;

    public QTiersHudEditScreen(@Nullable Screen parent) {
        super(Text.literal("Move opponent HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int y = height - 28;
        addDrawableChild(Ui.button(width / 2 - 102, y, 100, 20, "Reset", b -> {
            QTiersConfig.get().opponentHudX = 0;
            QTiersConfig.get().opponentHudY = 0;
        }));
        addDrawableChild(Ui.primary(width / 2 + 2, y, 100, 20, Text.translatable("gui.done"), b -> close()));
    }

    private OpponentHud.Box previewBox() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) return OpponentHud.build(client.player.getUuid(), client.player.getGameProfile().getName());
        return OpponentHud.build(new UUID(0, 0), "Opponent");
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // Keep the game visible in a world so the HUD can be placed against it
        if (client == null || client.world == null) super.renderBackground(context, mouseX, mouseY, deltaTicks);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        Theme.smooth = true;
        super.render(context, mouseX, mouseY, deltaTicks);
        // The HUD itself is drawn as it looks in game
        Theme.smooth = false;
        OpponentHud.Box box = previewBox();
        int[] pos = OpponentHud.position(box, width, height);
        OpponentHud.draw(context, box, pos[0], pos[1]);
        boolean hover = dragging || inside(box, pos, mouseX, mouseY);
        Ui.outline(context, pos[0] - 2, pos[1] - 2, OpponentHud.scaledWidth(box) + 4, OpponentHud.scaledHeight(box) + 4,
                Theme.radius() + 2, hover ? Theme.accent() : 0x80FFFFFF);
        Theme.smooth = true;
        Text hint = Text.literal("Drag the box to move the opponent HUD");
        int hintW = Ui.width(hint) + 16;
        Ui.rect(context, (width - hintW) / 2, height - 47, hintW, 16, 8, Theme.palette().panel());
        Ui.centered(context, hint, width / 2, height - 43, Theme.palette().text());
        Theme.smooth = false;
    }

    private static boolean inside(OpponentHud.Box box, int[] pos, double mx, double my) {
        return mx >= pos[0] && mx < pos[0] + OpponentHud.scaledWidth(box) && my >= pos[1] && my < pos[1] + OpponentHud.scaledHeight(box);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        OpponentHud.Box box = previewBox();
        int[] pos = OpponentHud.position(box, width, height);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && inside(box, pos, mouseX, mouseY)) {
            dragging = true;
            grabX = mouseX - pos[0];
            grabY = mouseY - pos[1];
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double offsetX, double offsetY) {
        if (!dragging) return super.mouseDragged(mouseX, mouseY, button, offsetX, offsetY);
        OpponentHud.Box box = previewBox();
        int freeX = Math.max(1, width - OpponentHud.scaledWidth(box) - 2 * OpponentHud.MARGIN);
        int freeY = Math.max(1, height - OpponentHud.scaledHeight(box) - 2 * OpponentHud.MARGIN);
        QTiersConfig config = QTiersConfig.get();
        config.opponentHudX = OpponentHud.clamp((mouseX - grabX - OpponentHud.MARGIN) / freeX);
        config.opponentHudY = OpponentHud.clamp((mouseY - grabY - OpponentHud.MARGIN) / freeY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging) {
            dragging = false;
            QTiersConfig.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        QTiersConfig.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
