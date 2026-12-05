package me.mythicpets.pet;

import java.util.Locale;

public enum PetType {
    FIRE_DRAGON("Fire Dragon", "BLAZE", "Flame Aura", "A small chance to ignite hostile mobs near its owner."),
    FROST_WOLF("Frost Wolf", "WOLF", "Frost Guard", "Grants brief resistance after taking damage."),
    PHOENIX("Phoenix", "PHOENIX", "Renewal", "Periodically restores a small amount of owner health."),
    STONE_GOLEM("Stone Golem", "IRON_GOLEM", "Stone Skin", "Provides a defensive resistance pulse."),
    SHADOW_PANTHER("Shadow Panther", "BLACK_CAT", "Shadow Step", "Briefly boosts owner movement speed."),
    THUNDER_DRAGON("Thunder Dragon", "ENDER_DRAGON", "Static Charge", "Occasionally grants a short haste pulse."),
    CELESTIAL("Celestial", "ALLAY", "Blessing", "Occasionally grants regeneration."),
    VOID_BEAST("Void Beast", "ENDERMAN", "Void Walk", "Occasionally grants slow falling.");

    private final String displayName;
    private final String icon;
    private final String ability;
    private final String description;

    PetType(String displayName, String icon, String ability, String description) {
        this.displayName = displayName;
        this.icon = icon;
        this.ability = ability;
        this.description = description;
    }

    public String displayName() { return displayName; }
    public String icon() { return icon; }
    public String ability() { return ability; }
    public String description() { return description; }

    public static PetType parse(String input) {
        String normalized = input.toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return valueOf(normalized);
    }
}
