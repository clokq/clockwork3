package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;

/** Read-only target information for the entity currently under the crosshair. */
public final class TargetHudModule extends Module {
    public final Bool showHealth = add(new Bool("Show health", true));
    public final Bool showDistance = add(new Bool("Show distance", true));
    public final Mode anchor = add(new Mode("HUD position", "Top right", "Top left", "Bottom right", "Bottom left"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    public TargetHudModule() {
        super("Target HUD", "Displays information about the entity currently under your crosshair.", Category.COMBAT);
    }
}
