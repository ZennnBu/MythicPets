package me.mythicpets.menu;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetManager;
import me.mythicpets.pet.PetType;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class PetMenuListener implements Listener {
    private final MythicPets plugin;
    private final PetManager manager;
    private final PetRepository repository;
    public PetMenuListener(MythicPets plugin, PetManager manager, PetRepository repository) {
        this.plugin = plugin; this.manager = manager; this.repository = repository;
    }
    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PetMenu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getCurrentItem() == null || !event.getCurrentItem().hasItemMeta()) return;
        String raw = event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(
                new org.bukkit.NamespacedKey(plugin, "pet_type"),
                org.bukkit.persistence.PersistentDataType.STRING);
        if (raw == null) return;
        PetType type;
        try { type = PetType.valueOf(raw); } catch (IllegalArgumentException ex) { return; }
        repository.load(player.getUniqueId()).whenComplete((owned, error) -> org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
            if (error != null) { player.sendMessage(ChatColor.RED + "Pet data unavailable."); return; }
            PetData pet = owned.stream().filter(p -> p.type() == type).findFirst().orElse(null);
            if (pet == null) { player.sendMessage(ChatColor.RED + "You do not own this pet."); return; }
            player.closeInventory();
            manager.summon(player, pet);
        }));
    }
}
