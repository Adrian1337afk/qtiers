package dev.qtiers.test;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;


import java.lang.reflect.Method;
import java.util.List;

/** Test driver for the jar in run/mods (26.x, Mojang names). Same steps as the yarn driver. */
public class QTest implements ClientModInitializer {
    private static final List<String[]> SHOTS = List.of(
            new String[]{"t2-settings", "qtiers"}, new String[]{"t3-profile", "qtiers qdran"}, new String[]{"t4-top", "qtiers top"});
    private int step = 0, ticks = 0, joined = 0;

    @Override
    public void onInitializeClient() {
        System.out.println("QTEST loaded qtiers=" + FabricLoader.getInstance().getModContainer("qtiers")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("MISSING"));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft c) {
        ticks++;
        c.options.pauseOnLostFocus = false;
        try {
            Screen screen = screen(c);
            if (screen instanceof PauseScreen) setScreen(c, null);
            switch (step) {
                case 0 -> { if (ticks == 1 && !moveToSecondScreen(c)) c.getWindow().setWindowed(1600, 900);
                            if (ticks == 60) { CreateWorldScreen.openFresh(c, null); next(); } }
                // the title screen can replace our screen while loading finishes (slow under parallel runs): reopen
                case 1 -> { if (ticks % 200 == 0 && !(screen instanceof CreateWorldScreen)) CreateWorldScreen.openFresh(c, null);
                            if (ticks >= 60 && screen instanceof CreateWorldScreen) { Method m = CreateWorldScreen.class.getDeclaredMethod("onCreate"); m.setAccessible(true); m.invoke(screen); next(); } }
                case 2 -> { if (c.player != null && joined++ == 60) shot(c, "t0-join"); // chat right after joining (update notice)
                            if (joined > 61 && c.player != null && screen == null && ticks > 200) { c.options.setCameraType(CameraType.THIRD_PERSON_FRONT); next(); } }
                case 3 -> { if (ticks == 200) { shot(c, "t1-f5"); c.options.setCameraType(CameraType.FIRST_PERSON); next(); } }
                default -> {
                    int i = step - 4;
                    if (i >= SHOTS.size()) { if (ticks == 20) { System.out.println("QTEST DONE"); c.stop(); } return; }
                    if (ticks == 1) c.player.connection.sendCommand(SHOTS.get(i)[1]);
                    if (ticks == 200) { shot(c, SHOTS.get(i)[0]); setScreen(c, null); next(); }
                }
            }
        } catch (Exception e) {
            System.out.println("QTEST FAILED at step " + step + ": " + e);
            e.printStackTrace(System.out);
            c.stop();
        }
    }

    private void next() { step++; ticks = 0; }

    /**
     * Moves the game to a non-primary monitor (stacked by pid so 5 parallel games spread out) and hands focus back.
     * Reflection: 26.1/26.2 use GLFW, 26.3 uses SDL; each driver build only has one of them.
     */
    private static boolean moveToSecondScreen(Minecraft c) {
        try {
            long w = c.getWindow().handle();
            int slot = (int) (ProcessHandle.current().pid() % 5);
            try {
                Class<?> g = Class.forName("org.lwjgl.glfw.GLFW");
                long primary = (long) call(g, "glfwGetPrimaryMonitor");
                org.lwjgl.PointerBuffer ms = (org.lwjgl.PointerBuffer) call(g, "glfwGetMonitors");
                for (int i = 0; ms != null && i < ms.limit(); i++) {
                    long m = ms.get(i);
                    if (m == primary) continue;
                    int[] x = new int[1], y = new int[1];
                    call(g, "glfwGetMonitorPos", m, x, y);
                    Object mode = call(g, "glfwGetVideoMode", m);
                    int mw = (int) mode.getClass().getMethod("width").invoke(mode), mh = (int) mode.getClass().getMethod("height").invoke(mode);
                    int ww = Math.min(1080, mw), wh = ww * 9 / 16;
                    call(g, "glfwSetWindowSize", w, ww, wh);
                    call(g, "glfwSetWindowPos", w, x[0], y[0] + 30 + slot * Math.max(0, (mh - wh - 30) / 4));
                    call(g, "glfwSetWindowAttrib", w, 0x0002000C /* GLFW_FOCUS_ON_SHOW */, 0);
                    call(g, "glfwHideWindow", w); // hide + show without focus gives focus back to whatever the user was using
                    call(g, "glfwShowWindow", w);
                    return true;
                }
                return false;
            } catch (ClassNotFoundException noGlfw) {
                Class<?> v = Class.forName("org.lwjgl.sdl.SDLVideo"), rc = Class.forName("org.lwjgl.sdl.SDL_Rect");
                int primary = (int) call(v, "SDL_GetPrimaryDisplay");
                java.nio.IntBuffer ds = (java.nio.IntBuffer) call(v, "SDL_GetDisplays");
                for (int i = 0; ds != null && i < ds.limit(); i++) {
                    int d = ds.get(i);
                    if (d == primary) continue;
                    Object r = rc.getMethod("create").invoke(null);
                    call(v, "SDL_GetDisplayBounds", d, r);
                    int x = (int) rc.getMethod("x").invoke(r), y = (int) rc.getMethod("y").invoke(r);
                    int mw = (int) rc.getMethod("w").invoke(r), mh = (int) rc.getMethod("h").invoke(r);
                    int ww = Math.min(1080, mw), wh = ww * 9 / 16;
                    call(v, "SDL_SetWindowSize", w, ww, wh);
                    call(v, "SDL_SetWindowPosition", w, x, y + 30 + slot * Math.max(0, (mh - wh - 30) / 4));
                    call(v, "SDL_SetWindowFocusable", w, false);
                    call(v, "SDL_HideWindow", w);
                    call(v, "SDL_ShowWindow", w);
                    return true;
                }
                return false;
            }
        } catch (Throwable t) {
            System.out.println("QTEST window not moved: " + t);
            return false;
        }
    }

    /** Static method by name and argument count. */
    private static Object call(Class<?> cls, String name, Object... args) throws Exception {
        for (Method m : cls.getMethods())
            if (m.getName().equals(name) && m.getParameterCount() == args.length
                    && (args.length == 0 || !m.getParameterTypes()[args.length - 1].getName().contains("Buffer"))) return m.invoke(null, args);
        throw new NoSuchMethodException(name);
    }


    // 26.1 keeps the screen on Minecraft; 26.2+ moved it to Gui
    private static Screen screen(Minecraft c) throws Exception {
        try { return (Screen) Minecraft.class.getField("screen").get(c); }
        catch (NoSuchFieldException e) { return (Screen) c.gui.getClass().getMethod("screen").invoke(c.gui); }
    }

    private static void setScreen(Minecraft c, Screen s) throws Exception {
        try { Minecraft.class.getMethod("setScreen", Screen.class).invoke(c, s); }
        catch (NoSuchMethodException e) { c.gui.getClass().getMethod("setScreen", Screen.class).invoke(c.gui, s); }
    }

    private static void shot(Minecraft c, String name) throws Exception {
        Object target;
        try { target = Minecraft.class.getMethod("getMainRenderTarget").invoke(c); }
        catch (NoSuchMethodException e) { target = c.gameRenderer.getClass().getMethod("mainRenderTarget").invoke(c.gameRenderer); }
        Screenshot.grab(c.gameDirectory, name + ".png", (com.mojang.blaze3d.pipeline.RenderTarget) target, 1, t -> {});
        System.out.println("QTEST shot " + name);
    }
}
