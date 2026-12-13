package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;
import java.util.ArrayDeque;
import java.util.Deque;

/** Informational combat HUD. Counts entity-attack callbacks; never performs attacks. */
public final class CombatHudModule extends Module {
    private static final Deque<Long> RECENT_HITS = new ArrayDeque<>();
    public final Bool showCooldown = add(new Bool("Attack cooldown", true));
    public final Bool showHitRate = add(new Bool("Hits per second", true));
    public final Mode anchor = add(new Mode("HUD position", "Top right", "Top left", "Bottom right", "Bottom left"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    public CombatHudModule() {
        super("Combat HUD", "Shows vanilla attack cooldown and entity hits per second.", Category.COMBAT);
    }

    public static synchronized void recordHit() {
        long now = System.currentTimeMillis();
        RECENT_HITS.addLast(now);
        prune(now);
    }

    public static synchronized int hitsPerSecond() {
        long now = System.currentTimeMillis();
        prune(now);
        return RECENT_HITS.size();
    }

    private static void prune(long now) {
        while (!RECENT_HITS.isEmpty() && now - RECENT_HITS.peekFirst() > 1000L) {
            RECENT_HITS.removeFirst();
        }
    }
}
