package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Color;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;

/** Visual controls for the CLOCK CLIENT interface itself. */
public final class ClientAppearanceModule extends Module {
    public static ClientAppearanceModule INSTANCE;

    public final Color accent = add(new Color("Accent colour", 0.105f, 1.0f));
    public final Num panelOpacity = add(new Num("Panel opacity", 0.94, 0.62, 1.0, 0.01));
    public final Num backgroundDim = add(new Num("Background dim", 0.46, 0.10, 0.82, 0.01));

    // ClickGUI layout and fit controls. GUI scale is applied when the menu is reopened.
    public final Num uiScale = add(new Num("GUI scale (reopen menu)", 0.90, 0.65, 1.0, 0.01));
    public final Mode layout = add(new Mode("Layout style", "Auto", "Three panel", "Compact"));
    public final Num categoryWidth = add(new Num("Category rail width", 132, 82, 176, 2));
    public final Num moduleWidth = add(new Num("Module list width", 270, 160, 360, 5));
    public final Mode cardSize = add(new Mode("Module card size", "Comfortable", "Compact", "Large"));
    public final Bool showDescriptions = add(new Bool("Module descriptions", true));
    public final Bool showGrid = add(new Bool("Background grid", false));
    public final Bool roundedCorners = add(new Bool("Rounded panels", true));

    public ClientAppearanceModule() {
        super("Appearance", "Customise GUI scale, layout, panel widths, cards, colours and transparency.", Category.CLIENT);
        INSTANCE = this;
    }
}
