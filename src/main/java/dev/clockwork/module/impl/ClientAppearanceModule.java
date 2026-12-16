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
    public final Mode themePreset = add(new Mode("Interface theme", "Clockwork", "Crimson", "Ice", "Violet", "Emerald", "Custom"));
    public final Num panelOpacity = add(new Num("Panel opacity", 0.94, 0.62, 1.0, 0.01));
    public final Num backgroundDim = add(new Num("Background dim", 0.46, 0.10, 0.82, 0.01));

    // ClickGUI layout and fit controls. GUI scale is applied when the menu is reopened.
    public final Num uiScale = add(new Num("GUI scale (reopen menu)", 0.92, 0.70, 1.0, 0.01));
    public final Mode layout = add(new Mode("Layout style", "Auto", "Three panel", "Compact"));
    public final Num categoryWidth = add(new Num("Category rail width", 260, 160, 360, 2));
    public final Num moduleWidth = add(new Num("Module card width target", 280, 220, 520, 5));
    public final Mode cardSize = add(new Mode("Module row height", "Comfortable", "Compact", "Large"));
    public final Bool showDescriptions = add(new Bool("Module descriptions", true));
    public final Bool showGrid = add(new Bool("Background grid", false));
    public final Bool roundedCorners = add(new Bool("Rounded panels", true));

    // Global controls for reducing background scan work and world-render marker load.
    public final Mode performancePreset = add(new Mode("Performance preset", "Balanced", "Performance", "Quality"));
    public final Num globalEspCap = add(new Num("Global ESP marker cap", 256, 32, 1024, 32));
    public final Bool reduceGuiEffects = add(new Bool("Reduce GUI effects", false));

    public int effectiveScanDelay(int baseTicks) {
        if (performancePreset.is("Performance")) return Math.min(400, baseTicks * 2);
        if (performancePreset.is("Quality")) return Math.max(5, baseTicks / 2);
        return baseTicks;
    }

    public int effectiveChunkBudget(int baseBudget) {
        if (performancePreset.is("Performance")) return Math.max(1, (baseBudget + 1) / 2);
        if (performancePreset.is("Quality")) return Math.min(64, baseBudget + Math.max(1, baseBudget / 2));
        return baseBudget;
    }

    public int effectiveEspCap(int moduleCap) {
        int globalCap = globalEspCap.i();
        if (performancePreset.is("Performance")) globalCap = Math.max(32, globalCap / 2);
        else if (performancePreset.is("Quality")) globalCap = Math.min(2048, globalCap * 2);
        return Math.min(moduleCap, globalCap);
    }

    public ClientAppearanceModule() {
        super("Appearance", "Customise the ClickGUI, colours, HUD style and performance controls.", Category.CLIENT);
        INSTANCE = this;
    }
}
