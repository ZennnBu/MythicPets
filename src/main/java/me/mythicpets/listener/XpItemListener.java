package me.mythicpets.listener;

import me.mythicpets.MythicPets;
import me.mythicpets.pet.PetManager;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class XpItemListener implements Listener {
    private final MythicPets plugin;
    private final PetManager pets;
    private final NamespacedKey key;

    public XpItemListener(MythicPets plugin, PetManager pets) {
        this.plugin = plugin; this.pets = pets; this.key = new NamespacedKey(plugin, "xp_item");
    }

    @EventHandler(ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta()) return;
        Long amount = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.LONG);
        if (amount == null || amount <= 0) return;
        Player player = event.getPlayer();
        if (pets.active(player.getUniqueId()) == null) {
            player.sendMessage(ChatColor.RED + "Summon a pet before using this XP item.");
            return;
        }
        event.setCancelled(true);
        pets.addXp(player, amount);
        if (item.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
        else item.setAmount(item.getAmount() - 1);
        player.sendMessage(ChatColor.GREEN + "Your pet received " + amount + " XP.");
    }
}
