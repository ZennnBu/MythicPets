package me.mythicpets.api;

import me.mythicpets.MythicPets;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetType;
import org.bukkit.entity.Player;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Public integration facade for other plugins. */
public final class MythicPetsAPI {
    private final MythicPets plugin;
    public MythicPetsAPI(MythicPets plugin) { this.plugin = plugin; }

    public CompletableFuture<List<PetData>> getPets(UUID owner) {
        return plugin.getRepository().load(owner);
    }

    public CompletableFuture<PetData> givePet(UUID owner, PetType type) {
        return plugin.getRepository().create(owner, type);
    }

    public PetData getActivePet(UUID owner) {
        return plugin.pets().active(owner);
    }

    public void addExperience(Player player, long amount) {
        plugin.pets().addXp(player, amount);
    }
}
