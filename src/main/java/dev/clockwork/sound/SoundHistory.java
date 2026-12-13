package dev.clockwork.sound;

import java.util.ArrayDeque;
import java.util.List;

/** Bounded, short-lived positional sound history. */
public final class SoundHistory {
    private static final ArrayDeque<SoundMarker> EVENTS = new ArrayDeque<>();
    private static final int MAX_EVENTS = 128;
    private SoundHistory() {}

    public static synchronized void record(String id, String category, double x, double y, double z) {
        EVENTS.addFirst(new SoundMarker(id, category, x, y, z, System.currentTimeMillis()));
        while (EVENTS.size() > MAX_EVENTS) EVENTS.removeLast();
    }

    public static synchronized void expire(long lifetimeMillis) {
        long cutoff = System.currentTimeMillis() - Math.max(250L, lifetimeMillis);
        EVENTS.removeIf(event -> event.createdAt() < cutoff);
    }

    public static synchronized List<SoundMarker> recent() { return List.copyOf(EVENTS); }
    public static synchronized void clear() { EVENTS.clear(); }
}
