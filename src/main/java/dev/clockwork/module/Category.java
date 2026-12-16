package dev.clockwork.module;

public enum Category {
    ALL("All"), FAVORITES("Favorites"),
    RENDER("Render"), PLAYER("Player"), COMBAT("Combat"), WORLD("World"), CLIENT("Client");
    public final String label;
    Category(String label) { this.label = label; }
}
