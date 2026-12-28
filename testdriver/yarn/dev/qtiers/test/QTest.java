package dev.qtiers.test;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;

import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Test driver for the jar in run/mods (1.21.x, yarn names): creates a world, takes F5, settings, profile and
 * leaderboard screenshots through QTiers' own commands, then quits. Uses reflection where 1.21.x versions differ.
 */
public class QTest implements ClientModInitializer {
    /** run/qtest-readme exists: take the README screenshots (name, command, settings page) at 1600x900 instead. */
    private static final boolean README = new java.io.File("qtest-readme").exists();
    private static final List<String[]> README_SHOTS = List.of(
            new String[]{"settings", "@QTiersConfigScreen", "GENERAL"}, new String[]{"tiers", "@QTiersConfigScreen", "TIERS"},
            new String[]{"nametags", "@QTiersConfigScreen", "NAMETAGS"}, new String[]{"hud-settings", "@QTiersConfigScreen", "HUD"},
            new String[]{"theme", "@QTiersConfigScreen", "THEME"}, new String[]{"profile-screen", "qtiers qdran", null},
            new String[]{"online-players", "qtiers list", null}, new String[]{"leaderboard", "qtiers top", null},
            new String[]{"compare", "qtiers compare qdran Reflex50", null},
            // "@" = no command: open that screen, or show the opponent HUD
            new String[]{"nametag-editor", "@QTiersTagScreen", null}, new String[]{"move-hud", "@QTiersHudEditScreen", null},
            new String[]{"opponent-hud", "@", null});
    private static final List<String[]> SHOTS = README ? README_SHOTS : List.of();
    private int step = 0, ticks = 0, joined = 0;
    private Clicks clicks;
    private boolean clicked;

    @Override
    public void onInitializeClient() {
        System.out.println("QTEST loaded qtiers=" + FabricLoader.getInstance().getModContainer("qtiers")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("MISSING"));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient c) {
        ticks++;
        c.options.pauseOnLostFocus = false;
        if (c.currentScreen instanceof GameMenuScreen) c.setScreen(null);
        try {
            switch (step) {
                case 0 -> { if (ticks == 1 && (!moveToSecondScreen() || README)) c.getWindow().setWindowedSize(1600, 900);
                            if (ticks == 60) { openCreateWorld(c); next(); } }
                // the title screen can replace our screen while loading finishes (slow under parallel runs): reopen
                case 1 -> { if (ticks % 200 == 0 && !(c.currentScreen instanceof CreateWorldScreen)) openCreateWorld(c);
                            if (ticks >= 60 && c.currentScreen instanceof CreateWorldScreen) { Method m = c.currentScreen.getClass().getDeclaredMethod("createLevel"); m.setAccessible(true); m.invoke(c.currentScreen); next(); } }
                case 2 -> { if (c.player != null && joined++ == 60) shot(c, "t0-join"); // chat right after joining (update notice)
                            if (joined > 61 && c.player != null && c.currentScreen == null && ticks > 200) { c.options.setPerspective(Perspective.THIRD_PERSON_FRONT); next(); } }
                case 3 -> { if (ticks == 200) { shot(c, "t1-f5"); c.options.setPerspective(Perspective.FIRST_PERSON); next(); } }
                default -> {
                    int i = step - 4;
                    if (!README && !clicked) { if (clicks == null) clicks = new Clicks(new YarnGame(c)); clicked = clicks.tick(); ticks = 0; return; }
                    if (i >= SHOTS.size()) { if (ticks == 20) { System.out.println("QTEST DONE"); c.scheduleStop(); } return; }
                    if (ticks == 1) { run(c, SHOTS.get(i)[1], SHOTS.get(i)[2]); }
                    if (ticks == 200) { shot(c, SHOTS.get(i)[0]); c.setScreen(null); next(); }
                }
            }
        } catch (Exception e) {
            System.out.println("QTEST FAILED at step " + step + ": " + e);
            e.printStackTrace(System.out);
            c.scheduleStop();
        }
    }

    private void next() { step++; ticks = 0; }

    private static void run(MinecraftClient c, String command, String page) throws Exception {
        if (!command.startsWith("@")) c.player.networkHandler.sendChatCommand(command);
        else if (command.length() > 1) c.setScreen((net.minecraft.client.gui.screen.Screen) (page == null ? Clicks.make(command.substring(1), (Object) null) : Clicks.make(command.substring(1), null, page)));
        else Class.forName("dev.qtiers.OpponentHud").getMethod("onAttack", net.minecraft.entity.player.PlayerEntity.class).invoke(null, c.player);
    }

    /** Moves the game to a non-primary monitor (stacked by pid so 5 parallel games spread out) and hands focus back. */
    private static boolean moveToSecondScreen() {
        long w = GLFW.glfwGetCurrentContext(), primary = GLFW.glfwGetPrimaryMonitor();
        PointerBuffer monitors = GLFW.glfwGetMonitors();
        if (w == 0 || monitors == null) return false;
        for (int i = 0; i < monitors.limit(); i++) {
            long m = monitors.get(i);
            if (m == primary) continue;
            int[] x = new int[1], y = new int[1];
            GLFW.glfwGetMonitorPos(m, x, y);
            GLFWVidMode mode = GLFW.glfwGetVideoMode(m);
            int ww = Math.min(1080, mode.width()), wh = ww * 9 / 16, slot = (int) (ProcessHandle.current().pid() % 5);
            GLFW.glfwSetWindowSize(w, ww, wh);
            GLFW.glfwSetWindowPos(w, x[0], y[0] + 30 + slot * Math.max(0, (mode.height() - wh - 30) / 4));
            GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
            GLFW.glfwHideWindow(w); // hide + show without focus gives focus back to whatever the user was using
            GLFW.glfwShowWindow(w);
            return true;
        }
        return false;
    }

    private static void openCreateWorld(MinecraftClient c) throws Exception {
        for (Method m : CreateWorldScreen.class.getMethods()) {
            if ((m.getName().equals("show") || m.getName().equals("create")) && m.getParameterCount() == 2) { m.invoke(null, c, null); return; }
        }
        throw new IllegalStateException("no CreateWorldScreen.show/create");
    }

    static void shot(MinecraftClient c, String name) throws Exception {
        for (Method m : ScreenshotRecorder.class.getMethods()) {
            if (!m.getName().equals("saveScreenshot") || m.getParameterTypes()[1] != String.class) continue;
            java.util.function.Consumer<Object> done = t -> {};
            if (m.getParameterCount() == 4) m.invoke(null, c.runDirectory, name + ".png", c.getFramebuffer(), done);
            else m.invoke(null, c.runDirectory, name + ".png", c.getFramebuffer(), 1, done);
            System.out.println("QTEST shot " + name);
            return;
        }
    }
}
