package dev.qtiers.test;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** 1.21.x side of {@link Clicks}. Reflection where 1.21.9 changed the input methods. */
record YarnGame(MinecraftClient c) implements Clicks.Game {
    @Override public Object screen() { return c.currentScreen; }
    @Override public void open(Object screen) { c.setScreen((Screen) screen); }
    @Override public void command(String command) { c.player.networkHandler.sendChatCommand(command); }
    @Override public void shot(String name) throws Exception { QTest.shot(c, name); }
    @Override public void thirdPerson(boolean on) { c.options.setPerspective(on ? Perspective.THIRD_PERSON_FRONT : Perspective.FIRST_PERSON); }

    @Override
    public List<Clicks.Widget> widgets() {
        List<Clicks.Widget> list = new ArrayList<>();
        for (var e : c.currentScreen.children())
            if (e instanceof ClickableWidget w) list.add(new Clicks.Widget(w.getMessage().getString(), w.getX(), w.getY(), w.getWidth(), w.getHeight()));
        return list;
    }

    private double wx(double x) { return x * c.getWindow().getWidth() / c.getWindow().getScaledWidth(); }
    private double wy(double y) { return y * c.getWindow().getHeight() / c.getWindow().getScaledHeight(); }

    @Override
    public void button(double x, double y, boolean down) throws Exception {
        for (String n : new String[]{"x", "y"}) {
            Field f = c.mouse.getClass().getDeclaredField(n);
            f.setAccessible(true);
            f.setDouble(c.mouse, n.equals("x") ? wx(x) : wy(y));
        }
        int action = down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE;
        Method m = method(c.mouse.getClass(), "onMouseButton");
        if (m.getParameterCount() == 4) m.invoke(c.mouse, c.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT, action, 0);
        else m.invoke(c.mouse, c.getWindow().getHandle(), m.getParameterTypes()[1].getConstructor(int.class, int.class).newInstance(GLFW.GLFW_MOUSE_BUTTON_LEFT, 0), action);
    }

    @Override
    public void move(double x, double y) throws Exception {
        // the test window has no focus, and Minecraft drops drags then
        Field f = MinecraftClient.class.getDeclaredField("windowFocused");
        f.setAccessible(true);
        f.setBoolean(c, true);
        method(c.mouse.getClass(), "onCursorPos").invoke(c.mouse, c.getWindow().getHandle(), wx(x), wy(y));
    }

    @Override
    public void enter() throws Exception {
        for (Method m : c.currentScreen.getClass().getMethods()) {
            if (!m.getName().equals("keyPressed") || m.isBridge()) continue;
            if (m.getParameterCount() == 3) m.invoke(c.currentScreen, GLFW.GLFW_KEY_ENTER, 0, 0);
            else m.invoke(c.currentScreen, m.getParameterTypes()[0].getConstructor(int.class, int.class, int.class).newInstance(GLFW.GLFW_KEY_ENTER, 0, 0));
            return;
        }
        throw new NoSuchMethodException("keyPressed");
    }

    private static Method method(Class<?> cls, String name) throws NoSuchMethodException {
        for (Method m : cls.getDeclaredMethods()) if (m.getName().equals(name)) { m.setAccessible(true); return m; }
        throw new NoSuchMethodException(name);
    }
}
