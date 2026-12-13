package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;

/** Lightweight live player-session information overlay. */
public final class SessionHudModule extends Module {
    public final Bool showCoordinates = add(new Bool("Show coordinates", true));
    public final Bool showDirection = add(new Bool("Show facing direction", true));
    public final Bool showSpeed = add(new Bool("Show movement speed", true));
    public final Mode anchor = add(new Mode("HUD position", "Top left", "Top right", "Bottom left", "Bottom right"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    public SessionHudModule() {
        super("Session HUD", "Live coordinates, compass direction and horizontal movement speed.", Category.PLAYER);
    }
}
