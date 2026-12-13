package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;

/** Read-only durability display for equipped armour. */
public final class ArmorHudModule extends Module {
    public final Mode anchor = add(new Mode("HUD position", "Bottom right", "Bottom left", "Top right", "Top left"));
    public final Bool showEmpty = add(new Bool("Show empty slots", false));
    public final Num opacity = add(new Num("HUD opacity", 0.86, 0.35, 1.0, 0.01));

    public ArmorHudModule() {
        super("Armor HUD", "Displays equipped armour durability without changing equipment.", Category.COMBAT);
    }
}
