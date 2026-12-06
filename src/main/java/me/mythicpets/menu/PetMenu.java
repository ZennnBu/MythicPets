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
        inventory = Bukkit.createInventory(this, 54, ChatColor.DARK_PURPLE + "✦ MythicPets Collection");
        ItemStack filler = new ItemStack(Material.PURPLE_STAINED_GLASS_PANE);
        ItemMeta fm = filler.getItemMeta(); fm.setDisplayName(" "); filler.setItemMeta(fm);
        for (int slot = 0; slot < 54; slot++) if (slot < 9 || slot > 44 || slot % 9 == 0 || slot % 9 == 8) inventory.setItem(slot, filler);
        for (int i = 0; i < PetType.values().length; i++) {
            PetType type = PetType.values()[i];
            PetData pet = owned.stream().filter(p -> p.type() == type).findFirst().orElse(null);
            PetType form = pet == null ? type : pet.form();\n            ItemStack item = new ItemStack(Material.PAPER);
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(new NamespacedKey(plugin, form.name().toLowerCase() + "_stage_" + (pet == null ? 4 : pet.evolutionStage())));
            meta.setDisplayName((pet == null ? ChatColor.GRAY : ChatColor.LIGHT_PURPLE) + "✦ " + form.displayName());
            meta.setLore(List.of(
                ChatColor.DARK_PURPLE + (pet == null ? "LOCKED • MYTHICAL CREATURE" : "OWNED • LEVEL " + pet.level()),
                ChatColor.GRAY + "Ability: " + ChatColor.AQUA + form.ability(),
                ChatColor.GRAY + "HP " + form.health() + "  ATK " + form.attack() + "  DEF " + form.defense(),
                ChatColor.DARK_GRAY + form.description(), "",
                pet == null ? ChatColor.RED + "Not unlocked" : ChatColor.GREEN + "Click to summon",
                ChatColor.YELLOW + "Shift + Right Click your pet to interact"
            ));
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "pet_type"), PersistentDataType.STRING, type.name());
            item.setItemMeta(meta);
            inventory.setItem(10 + i + (i / 4) * 2, item);
        }
        ItemStack info = new ItemStack(Material.NETHER_STAR);
        ItemMeta im = info.getItemMeta(); im.setDisplayName(ChatColor.LIGHT_PURPLE + "✧ Mythic Collection");
        im.setLore(List.of(ChatColor.GRAY + "8 mythical companions + Basic Ember", ChatColor.GRAY + "Level 1–100 • 4 evolutions • PvP XP transfer", ChatColor.GRAY + "Select a creature to summon."));
        info.setItemMeta(im); inventory.setItem(49, info);
    }
    public static void open(MythicPets plugin, Player player, List<PetData> owned) { player.openInventory(new PetMenu(plugin, player, owned).inventory); }
    @Override public Inventory getInventory() { return inventory; }
}