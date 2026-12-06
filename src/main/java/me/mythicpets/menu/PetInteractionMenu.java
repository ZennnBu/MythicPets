package me.mythicpets.menu;

import me.mythicpets.pet.PetData;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Locale;

public final class PetInteractionMenu implements InventoryHolder {
    private final Inventory inventory;

    private PetInteractionMenu(PetData pet, double scale) {
        inventory = Bukkit.createInventory(this, 27, ChatColor.DARK_PURPLE + "✦ " + pet.name());
        put(11, Material.NETHER_STAR, ChatColor.LIGHT_PURPLE + "Pet Abilities",
                ChatColor.GRAY + pet.type().ability(), ChatColor.DARK_GRAY + pet.type().description());
        put(13, Material.PAPER, ChatColor.GOLD + pet.type().displayName(),
                ChatColor.GRAY + "Level: " + pet.level() + " / 100",
                ChatColor.GRAY + "Evolution: " + (pet.evolutionStage() + 1) + " / 5",
                ChatColor.GRAY + "Scale: " + String.format(Locale.US, "%.1f", scale) + "x");
        put(15, Material.BARRIER, ChatColor.RED + "Despawn Pet",
                ChatColor.GRAY + "Dismiss your companion");
    }

    private void put(int slot, Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(List.of(lore));
        item.setItemMeta(meta);
        inventory.setItem(slot, item);
    }

    public static void open(Player player, PetData pet, double scale) {
        player.openInventory(new PetInteractionMenu(pet, scale).inventory);
    }

    @Override public Inventory getInventory() { return inventory; }
}
