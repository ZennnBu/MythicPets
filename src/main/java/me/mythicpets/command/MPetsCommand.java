package me.mythicpets.command;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetManager;
import me.mythicpets.pet.PetType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

public final class MPetsCommand implements CommandExecutor {
    private final MythicPets plugin; private final PetRepository repository; private final PetManager manager;
    public MPetsCommand(MythicPets plugin, PetRepository repository, PetManager manager) {
        this.plugin = plugin; this.repository = repository; this.manager = manager;
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("mythicpets.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
        if (args.length == 0) { sender.sendMessage(ChatColor.GOLD + "Admin: /mpets give <player> <pet>, xp <player> <amount>, level <player> <level>, reload, pack"); return true; }
        switch (args[0].toLowerCase()) {
            case "give" -> {
                if (args.length < 3) { sender.sendMessage("Usage: /mpets give <player> <pet>"); return true; }
                Player target = Bukkit.getPlayerExact(args[1]); PetType type;
                try { type = PetType.parse(args[2]); } catch (IllegalArgumentException ex) { sender.sendMessage(ChatColor.RED + "Unknown pet."); return true; }
                if (target == null) { sender.sendMessage(ChatColor.RED + "Player must be online."); return true; }
                manager.give(target, type, success -> sender.sendMessage(success ? ChatColor.GREEN + "Pet unlocked for " + target.getName() : ChatColor.RED + "Could not unlock pet (already owned or database error)."));
            }
            case "xp", "level" -> {
                if (args.length < 3) { sender.sendMessage("Usage: /mpets " + args[0] + " <player> <amount>"); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { sender.sendMessage(ChatColor.RED + "Player must be online."); return true; }
                repository.load(target.getUniqueId()).whenComplete((pets, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null || pets.isEmpty()) { sender.sendMessage(ChatColor.RED + "Player has no pets or data could not load."); return; }
                    PetData pet = manager.active(target.getUniqueId());
                    if (pet == null) pet = pets.get(0);
                    try {
                        if (args[0].equalsIgnoreCase("xp")) pet.addXp(Math.max(0, Long.parseLong(args[2])));
                        else pet.setLevel(Integer.parseInt(args[2]));
                        repository.save(pet); sender.sendMessage(ChatColor.GREEN + "Updated " + pet.name() + " for " + target.getName() + ".");
                    } catch (NumberFormatException ex) { sender.sendMessage(ChatColor.RED + "Amount must be a number."); }
                }));
            }
            case "reload" -> { plugin.reloadPlugin(); sender.sendMessage(ChatColor.GREEN + "Config reloaded."); }
            case "pack" -> {
                String url = plugin.getConfig().getString("resource-pack.url", "");
                sender.sendMessage(url.isBlank() ? ChatColor.RED + "Resource pack URL is not configured." : ChatColor.GREEN + "Resource pack: " + url);
            }
            case "admin" -> sender.sendMessage(ChatColor.GOLD + "Admin tools: give, xp, level, reload, pack");
            default -> sender.sendMessage(ChatColor.RED + "Unknown subcommand.");
        }
        return true;
    }
}
