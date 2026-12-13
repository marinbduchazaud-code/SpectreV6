package dev.spectre.module;

public enum Category {
    COMBAT("Combat", "Combat et PvP"),
    MOVEMENT("Movement", "Déplacements"),
    RENDER("Render", "Affichage et ESP"),
    PLAYER("Player", "Utilitaires joueur"),
    WORLD("World", "Repères du monde"),
    HUD("HUD", "Éléments à l'écran");

    public final String label;
    public final String subtitle;

    Category(String label, String subtitle) {
        this.label = label;
        this.subtitle = subtitle;
    }
}
