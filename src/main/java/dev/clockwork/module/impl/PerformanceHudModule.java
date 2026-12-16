package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;

/** Read-only client and connection performance information. */
public final class PerformanceHudModule extends Module {
    public final Bool showFps = add(new Bool("Show FPS", true));
    public final Bool showPing = add(new Bool("Show server ping", true));
    public final Bool showMemory = add(new Bool("Show memory usage", false));
    public final Mode anchor = add(new Mode("HUD position", "Top left", "Top right", "Bottom left", "Bottom right"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    public PerformanceHudModule() {
        super("System HUD", "Displays live FPS, server ping and Java memory usage.", Category.RENDER);
    }
}
