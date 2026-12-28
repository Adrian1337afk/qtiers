package dev.qtiers;

import net.minecraft.client.gui.screens.Screen;

/** Which screen to open. "Classic view" only swaps the player profile for the pre-1.6.1 one. */
public final class Screens {
    private Screens() {}

    public static Screen settings(Screen parent) {
        return new QTiersConfigScreen(parent, "GENERAL");
    }

    public static Screen profile(String name, Screen parent) {
        return QTiersConfig.get().classicView ? new ClassicProfileScreen(name, parent) : new QTiersProfileScreen(name, parent);
    }
}
