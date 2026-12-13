package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Color;
import dev.clockwork.setting.Settings.Num;

/** Visual controls for the CLOCK CLIENT interface itself. */
public final class ClientAppearanceModule extends Module {
    public static ClientAppearanceModule INSTANCE;

    public final Color accent = add(new Color("Accent colour", 0.105f, 1.0f));
    public final Num panelOpacity = add(new Num("Panel opacity", 0.94, 0.62, 1.0, 0.01));
    public final Num backgroundDim = add(new Num("Background dim", 0.46, 0.10, 0.82, 0.01));

    public ClientAppearanceModule() {
        super("Appearance", "Customise the ClickGUI colours and transparency.", Category.CLIENT);
        INSTANCE = this;
    }
}
