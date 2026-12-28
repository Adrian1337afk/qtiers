package dev.qtiers.test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Clicks every control on every QTiers screen through the game's own mouse handler and checks that each click did
 * something (config changed, or the right screen opened). Prints "QTEST ok/BAD ..." and saves screenshots.
 * Reaches QTiers by reflection only, so both drivers (yarn and mojang names) share it.
 */
final class Clicks {
    record Widget(String label, int x, int y, int w, int h) {}

    /** What differs between Minecraft versions. Coordinates are GUI pixels. */
    interface Game {
        Object screen() throws Exception;
        void open(Object screen) throws Exception;
        List<Widget> widgets() throws Exception;
        void button(double x, double y, boolean down) throws Exception;
        void move(double x, double y) throws Exception;
        void enter() throws Exception;
        void command(String command) throws Exception;
        void shot(String name) throws Exception;
        void thirdPerson(boolean on);
    }

    interface Act { void run() throws Exception; }
    private record Step(int delay, String name, Act act) {}

    private final Game g;
    private final List<Step> queue = new ArrayList<>();
    /** Steps added while a step runs go in front of the rest. */
    private List<Step> added = new ArrayList<>();
    private int ticks, ok, bad;

    Clicks(Game g) {
        this.g = g;
        nametags();
        for (String page : List.of("GENERAL", "TIERS", "NAMETAGS", "HUD", "THEME")) page(page);
        editor();
        profile();
        lists();
        queue.addAll(added);
        added = new ArrayList<>();
    }

    /** One game tick; true when everything ran. */
    boolean tick() {
        if (queue.isEmpty()) {
            System.out.println("QTEST CLICKS ok=" + ok + " bad=" + bad);
            return true;
        }
        if (++ticks < queue.getFirst().delay) return false;
        ticks = 0;
        Step s = queue.removeFirst();
        try {
            s.act.run();
        } catch (Throwable t) {
            check(s.name + " threw " + t, false);
            t.printStackTrace(System.out);
        }
        queue.addAll(0, added);
        added = new ArrayList<>();
        return false;
    }

    private void at(int wait, String name, Act act) { added.add(new Step(wait, name, act)); }

    private void check(String what, boolean good) {
        if (good) ok++; else bad++;
        System.out.println("QTEST " + (good ? "ok  " : "BAD ") + what);
    }

    private void click(double x, double y) throws Exception { g.button(x, y, true); g.button(x, y, false); }

    /** Clicks, then checks a tick later that the QTiers config is different. */
    private void changes(String what, double x, double y) throws Exception {
        String before = config();
        click(x, y);
        at(2, what, () -> check(what, !before.equals(config())));
    }

    /** Clicks, then checks that this screen (simple class name, optionally :PAGE) is open. */
    private void opens(String what, double x, double y, String screen) throws Exception {
        click(x, y);
        at(3, what, () -> { String now = where(); check(what + " -> " + now, now.equals(screen)); });
    }

    private void widget(String label, String screen) throws Exception {
        for (Widget w : g.widgets()) if (w.label.startsWith(label)) {
            double x = w.x + w.w / 2.0, y = w.y + w.h / 2.0;
            if (screen == null) changes("button " + label, x, y); else opens("button " + label, x, y, screen);
            return;
        }
        check("button " + label + " missing on " + where(), false);
    }

    // ------------------------------------------------------------------ the screens

    private void nametags() {
        for (int opacity : new int[]{100, 0}) {
            at(5, "f5", () -> { g.thirdPerson(true); set("customNametagBackground", true); set("nametagOpacity", opacity); });
            at(20, "f5", () -> g.shot("t1-f5-opacity" + opacity));
        }
        at(5, "f5", () -> { set("customNametagBackground", false); g.thirdPerson(false); });
    }

    private void page(String page) {
        at(3, page, () -> { g.open(null); g.command("qtiers"); });
        at(10, page, () -> {
            check("/qtiers -> " + where(), where().equals("QTiersConfigScreen:GENERAL"));
            Object s = g.screen();
            int i = List.of("GENERAL", "TIERS", "NAMETAGS", "HUD", "THEME").indexOf(page);
            opens("sidebar " + page, num(s, "px") + 30, num(s, "py") + 40 + i * 22 + 10, "QTiersConfigScreen:" + page);
        });
        at(15, page, () -> { g.shot("t2-" + page.toLowerCase()); });
        at(2, page, () -> { int n = ((List<?>) get(g.screen(), "options")).size(); for (int i = 0; i < n; i++) { int k = i; at(1, page, () -> option(page, k)); } });
        at(3, page, () -> {
            Object s = g.screen();
            double y = num(s, "py") + num(s, "ph") - 8 - 44 + 10;
            opens("sidebar Online players", num(s, "px") + 30, y, "QTiersLobbyScreen");
            at(2, page, () -> widget("Done", "QTiersConfigScreen:" + page));
            at(2, page, () -> opens("sidebar Leaderboards", num(g.screen(), "px") + 30, y + 22, "QTiersLeaderboardScreen"));
            at(2, page, () -> widget("Done", "QTiersConfigScreen:" + page));
        });
        if (page.equals("GENERAL")) search("QTiersConfigScreen");
    }

    private void option(String page, int index) throws Exception {
        Object s = g.screen();
        List<?> options = (List<?>) get(s, "options");
        Object o = options.get(index);
        String kind = o.getClass().getSimpleName(), what = page + " / " + get(o, "label");
        if (kind.equals("Header") || kind.endsWith("Preview")) return;
        int top = 0;
        for (int i = 0; i < index; i++) top += (int) call(options.get(i), "height") + 4;
        double scroll = Math.max(0, Math.min(top - 20, (int) call(s, "maxScroll")));
        set(s, "scroll", scroll);
        set(s, "scrollTarget", scroll);
        int h = (int) call(o, "height"), w = (int) call(s, "optionWidth");
        double x = num(s, "vx"), y = num(s, "vy") - Math.round(scroll) + top, mid = y + h / 2.0, right = x + w;
        switch (kind) {
            case "Toggle" -> { changes(what, right - 20, mid); at(1, what, () -> changes(what + " back", right - 20, mid)); }
            case "Choice" -> { changes(what, right - 20, mid); at(1, what, () -> { if (page.equals("THEME")) g.shot("t2-theme-midnight"); changes(what + " again", right - 20, mid); });
                if (page.equals("THEME")) at(5, what, () -> g.shot("t2-theme-light")); }
            case "SiteRow" -> { double mode = num(o, "MODE_W"), pos = num(o, "POS_W");
                changes(what + " mode", right - 20, y + 13); at(1, what, () -> changes(what + " position", right - 10 - mode - 4 - pos + 8, y + 13)); }
            case "Slider" -> { double track = num(o, "TRACK_W"), tx = right - 12 - track;
                changes(what, tx + track * 0.8, mid); at(1, what, () -> changes(what + " back", tx + track * 0.3, middle(s, index)));
                at(1, what, () -> { double m = middle(s, index); String before = config(); g.button(tx + track * 0.3, m, true); drag(tx + track * 0.5, m, tx + track * 0.6, m, what + " drag", before); }); }
            case "Colors" -> { int n = ((int[]) get(o, "presets")).length, step = num(o, "SIZE") + num(o, "SPACING");
                double first = right - 10 - n * step + num(o, "SPACING") + 6;
                for (int i = n - 1; i >= 0; i--) { double cx = first + i * step; String name = what + " " + i; at(1, name, () -> changes(name, cx, mid)); } }
            case "Action" -> action(page, what, right - 10 - 32, mid);
            default -> check(what + ": no click for " + kind, false);
        }
    }

    /** Where the option is now: the HUD preview above grows with the scale. */
    private static double middle(Object screen, int index) throws Exception {
        List<?> options = (List<?>) get(screen, "options");
        double y = num(screen, "vy") - Math.round(((Number) get(screen, "scroll")).doubleValue());
        for (int i = 0; i < index; i++) y += (int) call(options.get(i), "height") + 4;
        return y + (int) call(options.get(index), "height") / 2.0;
    }

    private void action(String page, String what, double x, double y) throws Exception {
        String target = what.contains("Online") ? "QTiersLobbyScreen" : what.contains("Leader") ? "QTiersLeaderboardScreen"
                : what.contains("editor") ? "QTiersTagScreen" : what.contains("Position") ? "QTiersHudEditScreen" : null;
        if (what.contains("Refresh")) { opens(what, x, y, "QTiersConfigScreen:" + page); return; }
        if (target == null) { changes(what, x, y); return; }
        opens(what, x, y, target);
        if (target.equals("QTiersHudEditScreen")) {
            at(5, what, () -> g.shot("t3-hud-edit"));
            at(1, what, () -> { String before = config(); g.button(20, 20, true); drag(120, 60, 140, 70, "HUD box drag", before); });
            at(2, what, () -> widget("Reset", null));
        }
        at(2, what, () -> widget("Done", "QTiersConfigScreen:" + page));
    }

    /** Two moves (the game skips the first after opening a screen), then release and compare. */
    private void drag(double x1, double y1, double x2, double y2, String what, String before) {
        at(2, what, () -> g.move(x1, y1));
        at(2, what, () -> g.move(x2, y2));
        at(2, what, () -> g.button(x2, y2, false));
        at(1, what, () -> check(what, !before.equals(config())));
    }

    private void editor() {
        Act fresh = () -> g.open(make("QTiersTagScreen", make("QTiersConfigScreen", null, "NAMETAGS")));
        // default sites again, so the tag has tiers and a separator to click
        at(1, "editor", () -> {
            Class<?> c = Class.forName("dev.qtiers.QTiersConfig");
            Field f = c.getDeclaredField("instance");
            f.setAccessible(true);
            f.set(null, c.getConstructor().newInstance());
        });
        at(3, "editor", fresh);
        at(15, "editor", () -> g.shot("t3-editor"));
        at(1, "editor", () -> changes("editor tag separator", (int) call(g.screen(), "separatorX"), num(g.screen(), "mid")));
        at(2, "editor", () -> { Object s = g.screen(); changes("editor height ruler", num(s, "tagX") + num(s, "tagW") + 8, num(s, "tagY") + 2); });
        at(2, "editor", () -> widget("Separator", null));
        at(2, "editor", () -> widget("Background", null));
        at(2, "editor", () -> widget("Use the game", null));
        String[][] links = {{"Left side", "QTiersConfigScreen:TIERS"}, {"Right side", "QTiersConfigScreen:TIERS"}, {"Tier lists", "QTiersConfigScreen:TIERS"},
                {"General", "QTiersConfigScreen:GENERAL"}, {"Opponent HUD", "QTiersConfigScreen:HUD"}, {"Players", "QTiersLobbyScreen"}, {"Done", "QTiersConfigScreen:NAMETAGS"}};
        for (String[] l : links) { at(2, l[0], fresh); at(3, l[0], () -> widget(l[0], l[1])); }
    }

    private void profile() {
        at(3, "profile", () -> { g.open(null); g.command("qtiers qdran"); });
        at(100, "profile", () -> g.shot("t4-profile"));
        at(1, "profile", () -> widget("Classic", "ClassicProfileScreen"));
        at(60, "profile", () -> g.shot("t4-classic"));
        at(1, "profile", () -> widget("New style", "QTiersProfileScreen"));
        at(3, "profile", () -> widget("Settings", "QTiersConfigScreen:GENERAL"));
        at(3, "profile", () -> g.open(make("QTiersProfileScreen", "qdran", null)));
        at(3, "profile", () -> { for (Widget w : g.widgets()) if (w.label.equals("NameMC")) click(w.x + 5, w.y + 5); });
        at(3, "profile", () -> { check("button NameMC -> " + where(), !where().startsWith("QTiers")); g.open(make("QTiersProfileScreen", "qdran", null)); });
        search("QTiersProfileScreen");
        at(3, "profile", () -> g.open(make("QTiersProfileScreen", "qdran", null)));
        at(3, "profile", () -> widget("Done", "none"));
    }

    private void search(String screen) {
        at(3, "search", () -> {
            Object field = get(g.screen(), "search");
            for (Widget w : g.widgets()) if (w.label.isEmpty() || w.label.toLowerCase().contains("search")) { click(w.x + 8, w.y + w.h / 2.0); break; }
            for (String n : new String[]{"setText", "setValue"}) try { field.getClass().getMethod(n, String.class).invoke(field, "Nouuur_"); } catch (NoSuchMethodException e) { /* other names */ }
            g.enter();
        });
        at(3, "search", () -> check("search on " + screen + " -> " + where() + " " + get(g.screen(), "query"),
                where().equals("QTiersProfileScreen") && "Nouuur_".equals(get(g.screen(), "query"))));
    }

    private void lists() {
        at(3, "list", () -> { g.open(null); g.command("qtiers list"); });
        at(25, "list", () -> { g.shot("t5-players"); row("players row"); });
        at(5, "top", () -> { g.open(null); g.command("qtiers top"); });
        at(80, "top", () -> { g.shot("t5-top"); row("leaderboard row"); });
        at(3, "top", () -> { g.open(null); g.command("qtiers top"); });
        for (String b : new String[]{"Mode", "Site", "Site", "Site"}) at(10, "top", () -> {
            Object s = g.screen(); String before = get(s, "site") + "/" + get(s, "mode");
            for (Widget w : g.widgets()) if (w.label.startsWith(b)) { click(w.x + 20, w.y + 10); break; }
            at(3, "top", () -> { String now = get(s, "site") + "/" + get(s, "mode"); check("leaderboard " + b + " " + before + " -> " + now, !now.equals(before)); });
        });
        at(80, "top", () -> g.shot("t5-top-minemen"));
        at(1, "top", () -> widget("Done", "none"));
        at(3, "compare", () -> g.command("qtiers compare qdran Nouuur_"));
        at(100, "compare", () -> { check("/qtiers compare -> " + where(), where().equals("QTiersCompareScreen")); g.shot("t5-compare"); });
        at(1, "compare", () -> widget("Done", "none"));
    }

    private void row(String what) throws Exception {
        Object s = g.screen();
        opens(what, (int) call(s, "listX") + 40, (int) call(s, "listTop") + 6, "QTiersProfileScreen");
    }

    // ------------------------------------------------------------------ reflection

    private String where() throws Exception {
        Object s = g.screen();
        if (s == null) return "none";
        try { return s.getClass().getSimpleName() + ":" + get(s, "page"); } catch (NoSuchFieldException e) { return s.getClass().getSimpleName(); }
    }

    private static Object configObject() throws Exception { return Class.forName("dev.qtiers.QTiersConfig").getMethod("get").invoke(null); }
    private static void set(String field, Object value) throws Exception { set(configObject(), field, value); }

    private static String config() throws Exception {
        Object c = configObject();
        StringBuilder b = new StringBuilder();
        for (Field f : c.getClass().getFields()) if (!f.getName().equals("sites")) b.append(f.getName()).append('=').append(f.get(c)).append(' ');
        for (Map.Entry<?, ?> e : ((Map<?, ?>) c.getClass().getField("sites").get(c)).entrySet())
            b.append(e.getKey()).append(get(e.getValue(), "position")).append(get(e.getValue(), "gamemode")).append(' ');
        return b.toString();
    }

    static Object make(String name, Object... args) throws Exception {
        for (Constructor<?> k : Class.forName("dev.qtiers." + name).getConstructors()) if (k.getParameterCount() == args.length) return k.newInstance(args);
        throw new NoSuchMethodException(name);
    }

    private static Field field(Object o, String name) throws NoSuchFieldException {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) try {
            Field f = k.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) { /* look in the superclass */ }
        throw new NoSuchFieldException(name);
    }

    private static Object get(Object o, String name) throws Exception { return field(o, name).get(o); }
    private static int num(Object o, String name) throws Exception { return ((Number) get(o, name)).intValue(); }
    private static void set(Object o, String name, Object value) throws Exception { field(o, name).set(o, value); }

    private static Object call(Object o, String name) throws Exception {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) try {
            Method m = k.getDeclaredMethod(name);
            m.setAccessible(true);
            return m.invoke(o);
        } catch (NoSuchMethodException e) { /* look in the superclass */ }
        throw new NoSuchMethodException(name);
    }
}
