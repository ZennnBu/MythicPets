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
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.OfflinePlayer;

import java.util.*;

public final class PetsCommand implements CommandExecutor, TabCompleter {
    private final MythicPets plugin;
    private final PetManager manager;
    private final PetRepository repository;
    private final DailyQuestManager quests;

    public PetsCommand(MythicPets plugin, PetManager manager, PetRepository repository, DailyQuestManager quests) {
        this.plugin = plugin; this.manager = manager; this.repository = repository; this.quests = quests;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        if (args[0].equalsIgnoreCase("all")) {
            if (!sender.hasPermission("mythicpets.admin")) {
                sender.sendMessage(ChatColor.RED + "No permission.");
                return true;
            }
            if (args.length < 2 || !args[1].equalsIgnoreCase("basic")) {
                sender.sendMessage(ChatColor.YELLOW + "Usage: /pets all basic");
                return true;
            }
            Set<UUID> owners = new HashSet<>();
            for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) owners.add(offline.getUniqueId());
            for (Player online : Bukkit.getOnlinePlayers()) {
                owners.add(online.getUniqueId());
                manager.despawn(online.getUniqueId());
            }
            sender.sendMessage(ChatColor.GOLD + "Resetting all pet data and assigning Basic Level 1 pets...");
            repository.resetAllToBasic(owners).whenComplete((count, error) ->
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (error != null) {
                            sender.sendMessage(ChatColor.RED + "Could not reset all pets. Check console.");
                            plugin.getLogger().severe("Failed to reset all players to Basic pets: " + error.getMessage());
                            return;
                        }
                        for (Player online : Bukkit.getOnlinePlayers()) {
                            manager.load(online, pets -> pets.stream()
                                    .filter(pet -> pet.type() == PetType.BASIC)
                                    .findFirst()
                                    .ifPresent(pet -> manager.summon(online, pet)));
                            online.sendMessage(ChatColor.GOLD + "Your pet progression has been reset. You received a Basic Pet!");
                        }
                        sender.sendMessage(ChatColor.GREEN + "Done! Reset " + count + " player pet profiles to Basic Level 1.");
                    }));
            return true;
        }

        if (args[0].equalsIgnoreCase("gui")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(ChatColor.RED + "Only players can open the pet GUI.");
                return true;
            }
            if (!player.hasPermission("mythicpets.use")) {
                player.sendMessage(ChatColor.RED + "No permission.");
                return true;
            }
            manager.load(player, pets -> PetMenu.open(plugin, player, pets));
            return true;
        }

        if (!sender.hasPermission("mythicpets.use")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command requires a player. Use /pets for help.");
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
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
                else player.sendMessage(ChatColor.GOLD + pet.name() + ChatColor.WHITE + " • " + pet.form().displayName() +
                        " • Level " + pet.level() + " • " + pet.xp() + " XP • Evolution " + pet.evolutionStage());
            }
            case "rename" -> {
                if (args.length < 2) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets rename <name>"); return true; }
                PetData pet = manager.active(player.getUniqueId());
                if (pet == null) { player.sendMessage(ChatColor.RED + "Summon a pet first."); return true; }
                String name = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).replaceAll("[\\u0000-\\u001f]", "");
                if (name.isBlank() || name.length() > 24) { player.sendMessage(ChatColor.RED + "Name must be 1-24 characters."); return true; }
                pet.name(name); repository.save(pet); player.sendMessage(ChatColor.GREEN + "Pet renamed to " + name + ".");
            }
            case "abilities" -> {
                PetData pet = manager.active(player.getUniqueId());
                if (pet == null) player.sendMessage(ChatColor.RED + "Summon a pet first.");
                else player.sendMessage(ChatColor.GOLD + pet.form().ability() + ChatColor.WHITE + ": " + pet.form().description());
            }
            case "quests" -> {
                if (args.length > 1 && args[1].equalsIgnoreCase("claim")) quests.claim(player);
                else quests.show(player);
            }
            case "upgrade" -> player.sendMessage(ChatColor.YELLOW + "Earn XP through travel, combat and daily quests. Evolution milestones: 25, 50, 75 and 100.");
            case "settings" -> player.sendMessage(ChatColor.GRAY + "Pet following is enabled. Use /pets despawn to dismiss your companion.");
            case "storage" -> player.sendMessage(ChatColor.GRAY + "Open your collection with /pets gui.");
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "✦ " + ChatColor.WHITE + "MythicPets Commands");
        sender.sendMessage(ChatColor.YELLOW + "Player: " + ChatColor.WHITE + "/pets gui, summon <pet>, despawn, info, rename <name>");
        sender.sendMessage(ChatColor.WHITE + "/pets abilities, quests [claim], upgrade, settings, storage");
        if (sender.hasPermission("mythicpets.admin")) {
            sender.sendMessage(ChatColor.GOLD + "Admin: " + ChatColor.WHITE + "/pets all basic");
            sender.sendMessage(ChatColor.WHITE + "/mpets give, xp, level, xpitem, reload, pack");
        }
        sender.sendMessage(ChatColor.GRAY + "Alias: /MythicPets");
    }

    private PetType parse(String input) {
        try { return PetType.parse(input); } catch (IllegalArgumentException ex) { return null; }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(List.of("gui","summon","despawn","info","rename","storage","abilities","quests","upgrade","settings"));
            if (sender.hasPermission("mythicpets.admin")) options.add("all");
            return options.stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("all") && sender.hasPermission("mythicpets.admin")) return List.of("basic");
        if (args.length == 2 && args[0].equalsIgnoreCase("summon")) return Arrays.stream(PetType.values())
                .map(t -> t.name().toLowerCase(Locale.ROOT)).filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("quests")) return List.of("claim");
        return List.of();
    }
}
