package me.mythicpets.listener;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.pet.PetManager;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PetListener implements Listener {
    private final MythicPets plugin; private final PetManager pets; private final PetRepository repository;
    public PetListener(MythicPets plugin, PetManager pets, PetRepository repository) {
        this.plugin=plugin; this.pets=pets; this.repository=repository;
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) { pets.despawn(event.getPlayer().getUniqueId()); }
    @EventHandler public void onMobDeath(EntityDeathEvent event) {
        Player killer=event.getEntity().getKiller();
        if(killer==null||!(event.getEntity() instanceof Monster))return;
        if(pets.active(killer.getUniqueId())!=null) pets.addXp(killer,plugin.getConfig().getLong("settings.combat-xp",8));
    }
}
