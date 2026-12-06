package me.mythicpets.menu;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.pet.PetManager;
import me.mythicpets.pet.PetType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.UUID;

public final class PetMarketListener implements Listener {
    private final MythicPets plugin;
    private final PetRepository repository;
    private final PetManager manager;

    public PetMarketListener(MythicPets plugin, PetRepository repository, PetManager manager) {
        this.plugin = plugin;
        this.repository = repository;
        this.manager = manager;
    }

    @EventHandler
    public void onMarketClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PetMarketMenu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        if (event.getCurrentItem() == null || !event.getCurrentItem().hasItemMeta()) return;

        var pdc = event.getCurrentItem().getItemMeta().getPersistentDataContainer();
        String action = pdc.get(new NamespacedKey(plugin, "market_action"), PersistentDataType.STRING);
        String value = pdc.get(new NamespacedKey(plugin, "market_value"), PersistentDataType.STRING);
        if (action == null) return;

        switch (action) {
            case "buy" -> PetMarketMenu.openBuy(plugin, player);
            case "sell" -> repository.load(player.getUniqueId()).whenComplete((pets, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (error != null) player.sendMessage(ChatColor.RED + "Could not load your pets.");
                else PetMarketMenu.openSell(plugin, player, pets);
            }));
            case "history" -> PetMarketMenu.openHistory(plugin, player, repository);
            case "buy_select" -> {
                if (value == null) return;
                try { PetMarketMenu.openConfirmBuy(plugin, player, PetType.valueOf(value)); }
                catch (IllegalArgumentException ignored) { player.sendMessage(ChatColor.RED + "Invalid market listing."); }
            }
            case "sell_select" -> {
                if (value == null) return;
                String[] parts = value.split(":");
                if (parts.length != 2) return;
                try { PetMarketMenu.openConfirmSell(plugin, player, UUID.fromString(parts[0]), Long.parseLong(parts[1])); }
                catch (IllegalArgumentException ignored) { player.sendMessage(ChatColor.RED + "Invalid pet listing."); }
            }
            case "confirm_buy" -> {
                if (menu.selectedType() == null) return;
                player.closeInventory();
                repository.buyPet(player.getUniqueId(), menu.selectedType(), menu.price()).whenComplete((success, error) ->
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (!player.isOnline()) return;
                            if (error != null) player.sendMessage(ChatColor.RED + "Purchase failed. No coins were charged.");
                            else if (Boolean.TRUE.equals(success)) player.sendMessage(ChatColor.GREEN + "Purchased " + menu.selectedType().displayName() + " successfully!");
                            else player.sendMessage(ChatColor.RED + "Purchase blocked: insufficient coins or you already own this pet.");
                            PetMarketMenu.openMain(plugin, player, repository);
                        }));
            }
            case "confirm_sell" -> {
                if (menu.selectedPet() == null) return;
                UUID petId = menu.selectedPet();
                player.closeInventory();
                repository.sellPet(player.getUniqueId(), petId, menu.price()).whenComplete((success, error) ->
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (!player.isOnline()) return;
                            if (error != null) player.sendMessage(ChatColor.RED + "Sale failed. Your pet was not removed.");
                            else if (Boolean.TRUE.equals(success)) {
                                if (manager.active(player.getUniqueId()) != null && manager.active(player.getUniqueId()).id().equals(petId))
                                    manager.despawn(player.getUniqueId());
                                player.sendMessage(ChatColor.GREEN + "Pet sold for " + menu.price() + " Mythic Coins.");
                            } else player.sendMessage(ChatColor.RED + "Sale cancelled: this pet is no longer in your collection.");
                            PetMarketMenu.openMain(plugin, player, repository);
                        }));
            }
            case "back", "back_buy", "back_sell" -> PetMarketMenu.openMain(plugin, player, repository);
        }
    }
}
