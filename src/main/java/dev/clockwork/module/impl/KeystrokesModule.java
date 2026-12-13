package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;

/** Read-only WASD and mouse-button visualiser. */
public final class KeystrokesModule extends Module {
    public final Mode anchor = add(new Mode("HUD position", "Bottom left", "Bottom right", "Top left", "Top right"));
    public final Bool showMouse = add(new Bool("Show mouse buttons", true));

    public KeystrokesModule() {
        super("Keystrokes", "Displays movement and mouse input on the HUD.", Category.COMBAT);
    }
}
