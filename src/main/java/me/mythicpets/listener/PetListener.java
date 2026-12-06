package me.mythicpets.listener;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.data.PvpKillResult;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class PetListener implements Listener {
    private final MythicPets plugin;
    private final PetManager pets;
    private final PetRepository repository;

    public PetListener(MythicPets plugin, PetManager pets, PetRepository repository) {
        this.plugin=plugin; this.pets=pets; this.repository=repository;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        repository.ensureBasicPet(player.getUniqueId()).thenAccept(created -> {
            if (!created) return;
            repository.load(player.getUniqueId()).whenComplete((owned, error) ->
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (error != null || !player.isOnline() || owned == null) return;
                        owned.stream().filter(p -> p.type() == me.mythicpets.pet.PetType.BASIC).findFirst()
                                .ifPresent(pet -> pets.summon(player, pet));
                    }));
        }).exceptionally(error -> {
            plugin.getLogger().warning("Could not provision starter pet for " + player.getName() + ": " + error.getMessage());
            return null;
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pets.despawn(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Monster)) return;
        Player killer=event.getEntity().getKiller();
        if(killer==null)return;
        if(pets.active(killer.getUniqueId())!=null)
            pets.addXp(killer,plugin.getConfig().getLong("settings.combat-xp",8));
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) return;

        int required = Math.max(2, plugin.getConfig().getInt("settings.pvp-kills-required", 5));
        long cooldown = Math.max(0, plugin.getConfig().getLong("settings.pvp-kill-cooldown-seconds", 15)) * 1000L;
        repository.recordPvpKill(killer.getUniqueId(), victim.getUniqueId(), required, cooldown)
                .whenComplete((result, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) {
                        plugin.getLogger().warning("Could not record PvP pet progression: " + error.getMessage());
                        return;
                    }
                    if (!killer.isOnline()) return;
                    if (result.onCooldown()) {
                        killer.sendMessage(ChatColor.GRAY + "MythicPets: wait before this opponent can count again.");
                        return;
                    }
                    if (!result.completed()) {
                        killer.sendMessage(ChatColor.YELLOW + "MythicPets PvP progress vs " + victim.getName()
                                + ": " + result.kills() + "/" + required);
                        return;
                    }

                    pets.despawn(victim.getUniqueId());
                    pets.refreshActive(killer);
                    killer.sendMessage(ChatColor.GOLD + "PET HUNT COMPLETE! " + ChatColor.GREEN
                            + "You received " + result.transferredXp() + " XP from " + victim.getName() + "'s pet.");
                    if (victim.isOnline()) {
                        victim.sendMessage(ChatColor.RED + "Your pet was reset to the shared Basic Ember after 5 defeats by "
                                + killer.getName() + ".");
                    }
                }));
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            repository.ensureBasicPet(player.getUniqueId()).thenCompose(ignored -> repository.load(player.getUniqueId()))
                    .whenComplete((owned, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (error != null || !player.isOnline() || owned == null || owned.isEmpty()) return;
                        PetData selected = owned.stream()
                                .max(java.util.Comparator.comparingInt(PetData::level).thenComparingLong(PetData::xp))
                                .orElse(null);
                        if (selected != null) pets.summon(player, selected);
                    }));
        }, 1L);
    }
}
