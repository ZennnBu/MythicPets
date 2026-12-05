package me.mythicpets.integration;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.mythicpets.MythicPets;
import me.mythicpets.pet.PetData;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class MythicPetsExpansion extends PlaceholderExpansion {
    private final MythicPets plugin;
    public MythicPetsExpansion(MythicPets plugin) { this.plugin = plugin; }

    @Override @NotNull public String getIdentifier() { return "mythicpets"; }
    @Override @NotNull public String getAuthor() { return "Zennbu"; }
    @Override @NotNull public String getVersion() { return plugin.getDescription().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override @Nullable public String onRequest(OfflinePlayer offline, @NotNull String params) {
        if (offline == null) return "";
        var player = Bukkit.getPlayer(offline.getUniqueId());
        if (player == null) return "";
        PetData pet = plugin.pets().active(player.getUniqueId());
        if (pet == null) return params.equalsIgnoreCase("has_pet") ? "false" : "";
        return switch (params.toLowerCase()) {
            case "has_pet" -> "true";
            case "pet_name" -> pet.name();
            case "pet_type" -> pet.type().displayName();
            case "pet_level" -> String.valueOf(pet.level());
            case "pet_xp" -> String.valueOf(pet.xp());
            case "pet_ability" -> pet.type().ability();
            case "pet_evolution" -> String.valueOf(pet.evolutionStage());
            default -> null;
        };
    }
}
