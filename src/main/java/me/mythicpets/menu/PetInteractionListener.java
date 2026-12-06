package me.mythicpets.menu;

import me.mythicpets.MythicPets;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetManager;
import me.mythicpets.pet.PetType;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

public final class PetInteractionListener implements Listener {
    private final MythicPets plugin;
    private final PetManager pets;

    public PetInteractionListener(MythicPets plugin, PetManager pets) {
        this.plugin = plugin;
        this.pets = pets;
    }

    @EventHandler
    public void onPetInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !(event.getRightClicked() instanceof Interaction hitbox)) return;
        Player player = event.getPlayer();
        if (!player.isSneaking() || !plugin.getConfig().getBoolean("settings.shift-right-click-menu", true)) return;
        String raw = hitbox.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "pet_id"), PersistentDataType.STRING);
        if (raw == null) return;
        event.setCancelled(true);
        PetData pet = pets.active(player.getUniqueId());
        if (pet == null || !pet.id().toString().equals(raw)) {
            player.sendMessage(ChatColor.RED + "This is not your pet.");
            return;
        }
        double maxScale = plugin.getConfig().getDouble("settings.giant-max-scale", 8.0);
        double minScale = pet.type() == PetType.BASIC ? 2.0 : 2.25;
        PetInteractionMenu.open(player, pet, pet.scale(minScale, maxScale));
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PetInteractionMenu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getRawSlot() == 15) {
            pets.despawn(player.getUniqueId());
            player.closeInventory();
            player.sendMessage(ChatColor.YELLOW + "Your pet returned to its realm.");
        } else if (event.getRawSlot() == 11) {
            PetData pet = pets.active(player.getUniqueId());
            if (pet != null) {
                player.sendMessage(ChatColor.LIGHT_PURPLE + pet.type().ability()
                        + ChatColor.GRAY + ": " + pet.type().description());
            }
        }
    }

    @EventHandler
    public void preventHitboxDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Interaction interaction
                && interaction.getPersistentDataContainer().has(
                new NamespacedKey(plugin, "pet_id"), PersistentDataType.STRING)) {
            event.setCancelled(true);
        }
    }
}
