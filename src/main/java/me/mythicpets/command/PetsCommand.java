package me.mythicpets.command;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.menu.PetMenu;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetManager;
import me.mythicpets.pet.PetType;
import me.mythicpets.quest.DailyQuestManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;

public final class PetsCommand implements CommandExecutor, TabCompleter {
    private final MythicPets plugin; private final PetManager manager; private final PetRepository repository; private final DailyQuestManager quests;
    public PetsCommand(MythicPets plugin, PetManager manager, PetRepository repository, DailyQuestManager quests) {
        this.plugin = plugin; this.manager = manager; this.repository = repository; this.quests = quests;
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
        if (!player.hasPermission("mythicpets.use")) { player.sendMessage(ChatColor.RED + "No permission."); return true; }
        if (args.length == 0 || args[0].equalsIgnoreCase("storage")) {
            manager.load(player, pets -> PetMenu.open(plugin, player, pets)); return true;
        }
        switch (args[0].toLowerCase()) {
            case "summon" -> {
                if (args.length < 2) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets summon <pet>"); return true; }
                PetType type = parse(args[1]);
                if (type == null) { player.sendMessage(ChatColor.RED + "Unknown pet type."); return true; }
                repository.load(player.getUniqueId()).whenComplete((pets, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) { player.sendMessage(ChatColor.RED + "Pet data unavailable."); return; }
                    pets.stream().filter(p -> p.type() == type).findFirst().ifPresentOrElse(
                            pet -> manager.summon(player, pet), () -> player.sendMessage(ChatColor.RED + "You do not own that pet."));
                }));
            }
            case "despawn" -> { manager.despawn(player.getUniqueId()); player.sendMessage(ChatColor.YELLOW + "Your pet was dismissed."); }
            case "info" -> {
                PetData pet = manager.active(player.getUniqueId());
                if (pet == null) player.sendMessage(ChatColor.RED + "No active pet.");
                else player.sendMessage(ChatColor.GOLD + pet.name() + ChatColor.GRAY + " • " + pet.type().displayName() +
                        " • Level " + pet.level() + " • " + pet.xp() + " XP • Evolution " + pet.evolutionStage());
            }
            case "rename" -> {
                if (args.length < 2) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets rename <name>"); return true; }
                PetData pet = manager.active(player.getUniqueId());
                if (pet == null) { player.sendMessage(ChatColor.RED + "Summon a pet first."); return true; }
                String name = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).replaceAll("[\\u0000-\\u001f]", "");
                if (name.isBlank() || name.length() > 24) { player.sendMessage(ChatColor.RED + "Name must be 1-24 characters."); return true; }
                pet.name(name); repository.save(pet); player.sendMessage(ChatColor.GREEN + "Pet renamed to " + name + ".");
            }
            case "abilities" -> {
                PetData pet = manager.active(player.getUniqueId());
                if (pet == null) player.sendMessage(ChatColor.RED + "Summon a pet first.");
                else player.sendMessage(ChatColor.GOLD + pet.type().ability() + ChatColor.GRAY + ": " + pet.type().description());
            }
            case "quests" -> {
                if (args.length > 1 && args[1].equalsIgnoreCase("claim")) quests.claim(player);
                else quests.show(player);
            }
            case "upgrade" -> player.sendMessage(ChatColor.YELLOW + "Earn XP through travel, combat and daily quests. Evolution milestones: 25, 50, 75 and 100.");
            case "settings" -> player.sendMessage(ChatColor.GRAY + "Pet following is enabled. Use /pets despawn to dismiss your companion.");
            default -> player.sendMessage(ChatColor.YELLOW + "Commands: /pets, summon <pet>, despawn, info, rename <name>, abilities, quests [claim], upgrade, settings, storage");
        }
        return true;
    }
    private PetType parse(String input) { try { return PetType.parse(input); } catch (IllegalArgumentException ex) { return null; } }
    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("summon","despawn","info","rename","storage","abilities","quests","upgrade","settings")
                .stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("summon")) return java.util.Arrays.stream(PetType.values())
                .map(t -> t.name().toLowerCase()).filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("quests")) return List.of("claim");
        return List.of();
    }
}
