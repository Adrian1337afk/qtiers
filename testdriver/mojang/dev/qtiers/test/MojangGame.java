package dev.qtiers.test;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** 26.x side of {@link Clicks}. MOUSE_BUTTON_LEFT is 0 up to 26.2 (GLFW) and 1 from 26.3 (SDL). */
record MojangGame(Minecraft c) implements Clicks.Game {
    @Override public Object screen() throws Exception { return QTest.screen(c); }
    @Override public void open(Object screen) throws Exception { QTest.setScreen(c, (Screen) screen); }
    @Override public void command(String command) { c.player.connection.sendCommand(command); }
    @Override public void shot(String name) throws Exception { QTest.shot(c, name); }
    @Override public void thirdPerson(boolean on) { c.options.setCameraType(on ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON); }

    @Override
    public List<Clicks.Widget> widgets() throws Exception {
        List<Clicks.Widget> list = new ArrayList<>();
        for (var e : QTest.screen(c).children())
            if (e instanceof AbstractWidget w) list.add(new Clicks.Widget(w.getMessage().getString(), w.getX(), w.getY(), w.getWidth(), w.getHeight()));
        return list;
    }

    private double wx(double x) { return x * c.getWindow().getScreenWidth() / c.getWindow().getGuiScaledWidth(); }
    private double wy(double y) { return y * c.getWindow().getScreenHeight() / c.getWindow().getGuiScaledHeight(); }

    @Override
    public void button(double x, double y, boolean down) throws Exception {
        for (String n : new String[]{"xpos", "ypos"}) {
            Field f = c.mouseHandler.getClass().getDeclaredField(n);
            f.setAccessible(true);
            f.setDouble(c.mouseHandler, n.equals("xpos") ? wx(x) : wy(y));
        }
        method("onButton").invoke(c.mouseHandler, c.getWindow().handle(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0),
                down ? InputConstants.PRESS : InputConstants.RELEASE);
    }

    @Override
    public void move(double x, double y) throws Exception {
        // the test window may have no focus, and Minecraft drops drags then
        Field f = c.getWindow().getClass().getDeclaredField("focused");
        f.setAccessible(true);
        f.setBoolean(c.getWindow(), true);
        Method m = method("onMove");
        long w = c.getWindow().handle();
        if (m.getParameterCount() == 3) m.invoke(c.mouseHandler, w, wx(x), wy(y));
        else m.invoke(c.mouseHandler, w, wx(x), wy(y), 1.0, 1.0);
    }

    @Override
    public void enter() throws Exception {
        // 26.4 added a fourth argument (key repeat)
        var k = KeyEvent.class.getConstructors()[0];
        QTest.screen(c).keyPressed((KeyEvent) (k.getParameterCount() == 3 ? k.newInstance(InputConstants.KEY_RETURN, 0, 0) : k.newInstance(InputConstants.KEY_RETURN, 0, 0, false)));
    }

    private Method method(String name) throws NoSuchMethodException {
        for (Method m : c.mouseHandler.getClass().getDeclaredMethods()) if (m.getName().equals(name)) { m.setAccessible(true); return m; }
        throw new NoSuchMethodException(name);
    }
}
