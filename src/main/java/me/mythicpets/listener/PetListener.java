package me.mythicpets.listener;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.pet.PetManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PetListener implements Listener {
    private final MythicPets plugin;
    private final PetManager pets;
    private final PetRepository repository;

    public PetListener(MythicPets plugin, PetManager pets, PetRepository repository) {
        this.plugin = plugin;
        this.pets = pets;
        this.repository = repository;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pets.despawn(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onCombat(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (pets.active(player.getUniqueId()) == null) return;
        pets.addXp(player, plugin.getConfig().getLong("settings.combat-xp", 8));
    }
}
