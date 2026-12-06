package me.mythicpets.menu;

import me.mythicpets.MythicPets;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;

public final class PetMenu implements InventoryHolder {
    private final Inventory inventory;

    private PetMenu(MythicPets plugin, Player player, List<PetData> owned) {
        inventory = Bukkit.createInventory(this, 54, ChatColor.BLACK + "✦ " + ChatColor.GOLD + "MYTHIC PETS " + ChatColor.WHITE + "✦");

        ItemStack black = pane(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int slot = 0; slot < 54; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == 5 || col == 0 || col == 8) inventory.setItem(slot, black);
        }

        ItemStack goldTrim = pane(Material.YELLOW_STAINED_GLASS_PANE, " ");
        for (int slot : new int[]{0, 4, 8, 45, 49, 53}) inventory.setItem(slot, goldTrim);

        for (int i = 0; i < PetType.values().length; i++) {
            PetType type = PetType.values()[i];
            PetData pet = owned.stream().filter(p -> p.type() == type).findFirst().orElse(null);
            PetType form = pet == null ? type : pet.form();

            ItemStack item = new ItemStack(Material.PAPER);
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(new NamespacedKey(plugin, form.name().toLowerCase() + "_stage_" + (pet == null ? 4 : pet.evolutionStage())));
            meta.setDisplayName((pet == null ? ChatColor.DARK_GRAY : ChatColor.GOLD) + "✦ " +
                    (pet == null ? form.displayName() : ChatColor.WHITE + form.displayName()));
            meta.setLore(List.of(
                    ChatColor.GOLD + (pet == null ? "LOCKED CREATURE" : "OWNED COMPANION"),
                    ChatColor.WHITE + (pet == null ? "Not yet unlocked" : "Level " + pet.level() + "  •  " + pet.xp() + " XP"),
                    ChatColor.GRAY + "Ability: " + ChatColor.WHITE + form.ability(),
                    ChatColor.GRAY + "HP " + ChatColor.WHITE + form.health() +
                            ChatColor.GRAY + "  ATK " + ChatColor.WHITE + form.attack() +
                            ChatColor.GRAY + "  DEF " + ChatColor.WHITE + form.defense(),
                    ChatColor.DARK_GRAY + form.description(),
                    "",
                    pet == null ? ChatColor.RED + "Not unlocked" : ChatColor.YELLOW + "Click to summon",
                    ChatColor.GRAY + "Shift + Right Click your pet to interact"
            ));
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "pet_type"), PersistentDataType.STRING, type.name());
            item.setItemMeta(meta);
            inventory.setItem(10 + i + (i / 4) * 2, item);
        }

        ItemStack info = new ItemStack(Material.NETHER_STAR);
        ItemMeta im = info.getItemMeta();
        im.setDisplayName(ChatColor.GOLD + "✧ " + ChatColor.WHITE + "YOUR PET COLLECTION");
        im.setLore(List.of(
                ChatColor.GRAY + "8 mythical companions + Basic Ember",
                ChatColor.GRAY + "Level 1–100  •  Evolution  •  PvP progression",
                ChatColor.YELLOW + "Select an owned creature to summon."
        ));
        info.setItemMeta(im);
        inventory.setItem(49, info);
    }

    private static ItemStack pane(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }

    public static void open(MythicPets plugin, Player player, List<PetData> owned) {
        player.openInventory(new PetMenu(plugin, player, owned).inventory);
    }

    @Override
    public Inventory getInventory() { return inventory; }
}
