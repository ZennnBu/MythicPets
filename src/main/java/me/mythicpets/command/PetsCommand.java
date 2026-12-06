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
            case "market" -> me.mythicpets.menu.PetMarketMenu.openMain(plugin, player, repository);
            case "gift" -> {
                if (args.length == 2 && args[1].equalsIgnoreCase("accept")) { plugin.social().acceptGift(player); return true; }
                if (args.length == 2 && args[1].equalsIgnoreCase("deny")) { plugin.social().denyGift(player); return true; }
                if (args.length < 3) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets gift <player> <pet> | gift <accept|deny>"); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { player.sendMessage(ChatColor.RED + "Target player must be online."); return true; }
                PetType type = parse(args[2]);
                if (type == null) { player.sendMessage(ChatColor.RED + "Unknown pet type."); return true; }
                plugin.social().offerGift(player, target, type);
            }
            case "trade" -> {
                if (args.length == 2 && args[1].equalsIgnoreCase("accept")) { plugin.social().acceptTrade(player); return true; }
                if (args.length == 2 && args[1].equalsIgnoreCase("deny")) { plugin.social().denyTrade(player); return true; }
                if (args.length < 4) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets trade <player> <your-pet> <their-pet> | trade <accept|deny>"); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { player.sendMessage(ChatColor.RED + "Target player must be online."); return true; }
                PetType mine = parse(args[2]), theirs = parse(args[3]);
                if (mine == null || theirs == null) { player.sendMessage(ChatColor.RED + "Unknown pet type."); return true; }
                plugin.social().offerTrade(player, target, mine, theirs);
            }
            case "fusion" -> {
                if (args.length < 3) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets fusion <pet-one> <pet-two>"); return true; }
                PetType first = parse(args[1]), second = parse(args[2]);
                if (first == null || second == null || first == second) { player.sendMessage(ChatColor.RED + "Choose two different owned pet types."); return true; }
                PetType higher = first.ordinal() > second.ordinal() ? first : second;
                if (higher == PetType.VOID_BEAST) { player.sendMessage(ChatColor.RED + "Void Beast cannot be fused further."); return true; }
                PetType result = PetType.values()[higher.ordinal() + 1];
                repository.load(player.getUniqueId()).whenComplete((owned, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) { player.sendMessage(ChatColor.RED + "Could not load your pets."); return; }
                    PetData a = owned.stream().filter(p -> p.type() == first).findFirst().orElse(null);
                    PetData b = owned.stream().filter(p -> p.type() == second).findFirst().orElse(null);
                    if (a == null || b == null) { player.sendMessage(ChatColor.RED + "You must own both selected pets."); return; }
                    repository.fusePets(player.getUniqueId(), a.id(), b.id(), result).whenComplete((ok, fuseError) ->
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                if (fuseError != null || !Boolean.TRUE.equals(ok)) player.sendMessage(ChatColor.RED + "Fusion failed. Your pets were not consumed.");
                                else {
                                    PetData active = manager.active(player.getUniqueId());
                                    if (active != null && (active.id().equals(a.id()) || active.id().equals(b.id()))) manager.despawn(player.getUniqueId());
                                    player.sendMessage(ChatColor.LIGHT_PURPLE + "Fusion complete! You created " + result.displayName() + ".");
                                }
                            }));
                }));
            }
            case "color" -> {
                if (args.length < 2) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets color <color>"); return true; }
                PetData pet = manager.active(player.getUniqueId());
                if (pet == null) { player.sendMessage(ChatColor.RED + "Summon a pet first."); return true; }
                ChatColor color;
                try { color = ChatColor.valueOf(args[1].toUpperCase(Locale.ROOT)); }
                catch (IllegalArgumentException ex) { player.sendMessage(ChatColor.RED + "Unknown color."); return true; }
                if (!java.util.Set.of(ChatColor.BLACK, ChatColor.DARK_BLUE, ChatColor.DARK_GREEN, ChatColor.DARK_AQUA,
                        ChatColor.DARK_RED, ChatColor.DARK_PURPLE, ChatColor.GOLD, ChatColor.GRAY, ChatColor.DARK_GRAY,
                        ChatColor.BLUE, ChatColor.GREEN, ChatColor.AQUA, ChatColor.RED, ChatColor.LIGHT_PURPLE,
                        ChatColor.YELLOW, ChatColor.WHITE).contains(color)) {
                    player.sendMessage(ChatColor.RED + "Choose a normal text color, not a formatting code."); return true;
                }
                String plain = ChatColor.stripColor(pet.name());
                pet.name(color + plain);
                repository.save(pet);
                repository.setPetColor(player.getUniqueId(), pet.id(), color.name());
                manager.refreshActive(player);
                player.sendMessage(ChatColor.GREEN + "Pet name color updated.");
            }
            case "team" -> {
                if (args.length < 3) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets team set <1-3> <pet> | team summon <1-3>"); return true; }
                if (args[1].equalsIgnoreCase("set")) {
                    if (args.length < 4) { player.sendMessage(ChatColor.YELLOW + "Usage: /pets team set <1-3> <pet>"); return true; }
                    int slot; try { slot = Integer.parseInt(args[2]); } catch (NumberFormatException ex) { player.sendMessage(ChatColor.RED + "Slot must be 1, 2 or 3."); return true; }
                    PetType type = parse(args[3]);
                    if (type == null || slot < 1 || slot > 3) { player.sendMessage(ChatColor.RED + "Invalid slot or pet type."); return true; }
                    repository.load(player.getUniqueId()).whenComplete((owned, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (error != null) { player.sendMessage(ChatColor.RED + "Could not load pets."); return; }
                        PetData selected = owned.stream().filter(p -> p.type() == type).findFirst().orElse(null);
                        if (selected == null) { player.sendMessage(ChatColor.RED + "You do not own that pet."); return; }
                        repository.setTeamSlot(player.getUniqueId(), slot, selected.id()).whenComplete((ok, saveError) ->
                                Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage(saveError == null && Boolean.TRUE.equals(ok)
                                        ? ChatColor.GREEN + "Added " + selected.name() + " to team slot " + slot + "."
                                        : ChatColor.RED + "Could not update team slot.")));
                    }));
                } else if (args[1].equalsIgnoreCase("summon")) {
                    int slot; try { slot = Integer.parseInt(args[2]); } catch (NumberFormatException ex) { player.sendMessage(ChatColor.RED + "Slot must be 1, 2 or 3."); return true; }
                    if (slot < 1 || slot > 3) { player.sendMessage(ChatColor.RED + "Slot must be 1, 2 or 3."); return true; }
                    repository.getTeamPet(player.getUniqueId(), slot).whenComplete((pet, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (error != null || pet == null) player.sendMessage(ChatColor.RED + "No pet is assigned to that team slot.");
                        else manager.summon(player, pet);
                    }));
                } else player.sendMessage(ChatColor.YELLOW + "Usage: /pets team set <1-3> <pet> | team summon <1-3>");
            }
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
        sender.sendMessage(ChatColor.WHITE + "/pets abilities, quests [claim], upgrade, settings, storage, market");
        sender.sendMessage(ChatColor.WHITE + "/pets gift, trade, fusion, team, color");
        if (sender.hasPermission("mythicpets.admin")) {
            sender.sendMessage(ChatColor.GOLD + "Admin: " + ChatColor.WHITE + "/pets all basic");
            sender.sendMessage(ChatColor.WHITE + "/mpets give, xp, level, xpitem, coins, reload, pack");
        }
        sender.sendMessage(ChatColor.GRAY + "Alias: /MythicPets");
    }

    private PetType parse(String input) {
        try { return PetType.parse(input); } catch (IllegalArgumentException ex) { return null; }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(List.of("gui","summon","despawn","info","rename","storage","abilities","quests","upgrade","settings","market","gift","trade","fusion","team","color"));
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
