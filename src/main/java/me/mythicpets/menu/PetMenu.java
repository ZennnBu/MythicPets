package me.mythicpets.menu;

import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Map;

public final class PetMenu implements InventoryHolder {
    private final Inventory inventory;

    private PetMenu(Player player, List<PetData> owned) {
        inventory = Bukkit.createInventory(this, 54, ChatColor.DARK_PURPLE + "MythicPets • Collection");
        for (int i = 0; i < PetType.values().length; i++) {
            PetType type = PetType.values()[i];
            PetData pet = owned.stream().filter(p -> p.type() == type).findFirst().orElse(null);
            Material material = pet == null ? Material.GRAY_DYE : Material.PAPER;
            ItemStack item = new ItemStack(material);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName((pet == null ? ChatColor.RED : ChatColor.GOLD) + type.displayName());
            if (pet != null) meta.setItemModel(new org.bukkit.NamespacedKey("mythicpets", type.name().toLowerCase()));
            meta.setLore(List.of(
                    ChatColor.GRAY + (pet == null ? "Not owned" : "Level " + pet.level() + " • " + pet.xp() + " XP"),
                    ChatColor.YELLOW + type.ability(),
                    ChatColor.DARK_GRAY + type.description(),
                    pet == null ? ChatColor.RED + "Ask an admin to unlock this pet" : ChatColor.GREEN + "Click to summon"
            ));
            meta.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(player.getServer().getPluginManager().getPlugin("MythicPets"), "pet_type"),
                    org.bukkit.persistence.PersistentDataType.STRING, type.name());
            item.setItemMeta(meta);
            inventory.setItem(10 + i + (i / 4) * 2, item);
        }
        ItemStack info = new ItemStack(Material.NETHER_STAR);
        ItemMeta im = info.getItemMeta();
        im.setDisplayName(ChatColor.LIGHT_PURPLE + "MythicPets");
        im.setLore(List.of(ChatColor.GRAY + "Eight unique companions", ChatColor.GRAY + "Grow from level 1 to 100."));
        info.setItemMeta(im);
        inventory.setItem(49, info);
    }

    private static Material material(String name) {
        try { return Material.valueOf(name); } catch (IllegalArgumentException ignored) { return Material.PAPER; }
    }

    public static void open(Player player, List<PetData> owned) {
        player.openInventory(new PetMenu(player, owned).inventory);
    }

    @Override public Inventory getInventory() { return inventory; }
}
