package dev.clockwork.module;

public enum Category {
    RENDER("Render"), PLAYER("Player"), COMBAT("Combat"), WORLD("World"), CLIENT("Client");
    public final String label;
    Category(String label) { this.label = label; }
}
