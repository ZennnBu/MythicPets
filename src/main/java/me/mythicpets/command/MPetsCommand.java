package me.mythicpets.command;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetManager;
import me.mythicpets.pet.PetType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class MPetsCommand implements CommandExecutor {
    private final MythicPets plugin; private final PetRepository repository; private final PetManager manager;
    public MPetsCommand(MythicPets plugin, PetRepository repository, PetManager manager) {
        this.plugin = plugin; this.repository = repository; this.manager = manager;
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("mythicpets.admin")) { sender.sendMessage(ChatColor.RED + "No permission."); return true; }
        if (args.length == 0) { sender.sendMessage(ChatColor.GOLD + "Admin: give, xp, level, xpitem, coins <give|take|set|check>, reload, pack"); return true; }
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
            case "xpitem" -> {
                if (args.length < 3) { sender.sendMessage("Usage: /mpets xpitem <player> <amount>"); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { sender.sendMessage(ChatColor.RED + "Player must be online."); return true; }
                try {
                    long amount = Long.parseLong(args[2]);
                    if (amount < 1 || amount > 1000000) { sender.sendMessage(ChatColor.RED + "XP item amount must be 1-1000000."); return true; }
                    ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
                    ItemMeta meta = item.getItemMeta();
                    meta.setDisplayName(ChatColor.LIGHT_PURPLE + "Pet XP Crystal");
                    meta.setLore(java.util.List.of(ChatColor.GRAY + "Right-click while a pet is active", ChatColor.GREEN + "+" + amount + " Pet XP"));
                    meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "xp_item"), PersistentDataType.LONG, amount);
                    item.setItemMeta(meta);
                    java.util.Map<Integer, ItemStack> overflow = target.getInventory().addItem(item);
                    overflow.values().forEach(stack -> target.getWorld().dropItemNaturally(target.getLocation(), stack));
                    sender.sendMessage(ChatColor.GREEN + "Created a " + amount + " XP crystal for " + target.getName() + ".");
                } catch (NumberFormatException ex) { sender.sendMessage(ChatColor.RED + "Amount must be a number."); }
            }
            case "reload" -> { plugin.reloadPlugin(); sender.sendMessage(ChatColor.GREEN + "Config reloaded."); }
            case "pack" -> {
                String url = plugin.getConfig().getString("resource-pack.url", "");
                sender.sendMessage(url.isBlank() ? ChatColor.RED + "Resource pack URL is not configured." : ChatColor.GREEN + "Resource pack: " + url);
            }
            case "coins" -> {
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.YELLOW + "Usage: /mpets coins <give|take|set|check> <player> [amount]");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) { sender.sendMessage(ChatColor.RED + "Player must be online."); return true; }
                String operation = args[1].toLowerCase(java.util.Locale.ROOT);
                if (operation.equals("check")) {
                    repository.getCoins(target.getUniqueId()).whenComplete((balance, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (error != null) sender.sendMessage(ChatColor.RED + "Could not load coin balance.");
                        else sender.sendMessage(ChatColor.GOLD + target.getName() + " has " + ChatColor.YELLOW + balance + " Mythic Coins.");
                    }));
                    return true;
                }
                if (args.length < 4) { sender.sendMessage(ChatColor.YELLOW + "Usage: /mpets coins " + operation + " <player> <amount>"); return true; }
                long amount;
                try { amount = Long.parseLong(args[3]); }
                catch (NumberFormatException ex) { sender.sendMessage(ChatColor.RED + "Amount must be a whole number."); return true; }
                if (amount <= 0) { sender.sendMessage(ChatColor.RED + "Amount must be greater than zero."); return true; }
                if (operation.equals("set")) {
                    repository.setCoins(target.getUniqueId(), amount).whenComplete((ok, error) -> Bukkit.getScheduler().runTask(plugin, () ->
                            sender.sendMessage(error == null && Boolean.TRUE.equals(ok)
                                    ? ChatColor.GREEN + "Set " + target.getName() + "'s balance to " + amount + " Mythic Coins."
                                    : ChatColor.RED + "Could not update coin balance.")));
                } else if (operation.equals("give") || operation.equals("take")) {
                    long delta = operation.equals("give") ? amount : -amount;
                    repository.adjustCoins(target.getUniqueId(), delta, "ADMIN_" + operation.toUpperCase(java.util.Locale.ROOT), "Admin command")
                            .whenComplete((ok, error) -> Bukkit.getScheduler().runTask(plugin, () ->
                                    sender.sendMessage(error == null && Boolean.TRUE.equals(ok)
                                            ? ChatColor.GREEN + (operation.equals("give") ? "Gave " : "Took ") + amount + " Mythic Coins " + (operation.equals("give") ? "to " : "from ") + target.getName() + "."
                                            : ChatColor.RED + "Transaction failed (insufficient balance or balance limit).")));
                } else sender.sendMessage(ChatColor.RED + "Use give, take, set or check.");
            }
            case "admin" -> sender.sendMessage(ChatColor.GOLD + "Admin tools: give, xp, level, xpitem, coins give/take/set/check, reload, pack");
            default -> sender.sendMessage(ChatColor.RED + "Unknown subcommand.");
        }
        return true;
    }
}
