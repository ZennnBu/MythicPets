package me.mythicpets.pet;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PetSocialManager {
    private record Gift(UUID sender, UUID petId, String petName) {}
    private record Trade(UUID sender, UUID senderPet, UUID targetPet, String senderName) {}

    private final MythicPets plugin;
    private final PetRepository repository;
    private final PetManager pets;
    private final Map<UUID, Gift> gifts = new ConcurrentHashMap<>();
    private final Map<UUID, Trade> trades = new ConcurrentHashMap<>();

    public PetSocialManager(MythicPets plugin, PetRepository repository, PetManager pets) {
        this.plugin = plugin;
        this.repository = repository;
        this.pets = pets;
    }

    public void offerGift(Player sender, Player target, PetType type) {
        if (sender.equals(target)) { sender.sendMessage(ChatColor.RED + "You cannot gift a pet to yourself."); return; }
        repository.load(sender.getUniqueId()).whenComplete((owned, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (error != null) { sender.sendMessage(ChatColor.RED + "Could not load your pets."); return; }
            PetData pet = owned.stream().filter(p -> p.type() == type).findFirst().orElse(null);
            if (pet == null) { sender.sendMessage(ChatColor.RED + "You do not own that pet."); return; }
            gifts.put(target.getUniqueId(), new Gift(sender.getUniqueId(), pet.id(), pet.name()));
            sender.sendMessage(ChatColor.GREEN + "Gift offer sent to " + target.getName() + ".");
            target.sendMessage(ChatColor.GOLD + sender.getName() + " offered you " + pet.name() + ChatColor.GOLD + ".");
            target.sendMessage(ChatColor.YELLOW + "Use /pets gift accept or /pets gift deny.");
        }));
    }

    public void acceptGift(Player target) {
        Gift gift = gifts.remove(target.getUniqueId());
        if (gift == null) { target.sendMessage(ChatColor.RED + "You have no pending pet gift."); return; }
        repository.transferPet(gift.petId(), gift.sender(), target.getUniqueId()).whenComplete((ok, error) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null || !Boolean.TRUE.equals(ok)) {
                        target.sendMessage(ChatColor.RED + "Gift transfer failed. No pet was moved.");
                        return;
                    }
                    Player sender = Bukkit.getPlayer(gift.sender());
                    PetData active = pets.active(gift.sender());
                    if (active != null && active.id().equals(gift.petId())) pets.despawn(gift.sender());
                    target.sendMessage(ChatColor.GREEN + "You received " + gift.petName() + "!");
                    if (sender != null) sender.sendMessage(ChatColor.GREEN + target.getName() + " accepted your pet gift.");
                }));
    }

    public void denyGift(Player target) {
        Gift gift = gifts.remove(target.getUniqueId());
        if (gift == null) { target.sendMessage(ChatColor.RED + "You have no pending pet gift."); return; }
        target.sendMessage(ChatColor.YELLOW + "Pet gift declined.");
        Player sender = Bukkit.getPlayer(gift.sender());
        if (sender != null) sender.sendMessage(ChatColor.RED + target.getName() + " declined your pet gift.");
    }

    public void offerTrade(Player sender, Player target, PetType senderType, PetType targetType) {
        if (sender.equals(target)) { sender.sendMessage(ChatColor.RED + "You cannot trade with yourself."); return; }
        var first = repository.load(sender.getUniqueId());
        var second = repository.load(target.getUniqueId());
        first.thenCombine(second, (a, b) -> new Object[]{a, b}).whenComplete((both, error) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) { sender.sendMessage(ChatColor.RED + "Could not load trade pets."); return; }
                    @SuppressWarnings("unchecked") var mine = (java.util.List<PetData>) both[0];
                    @SuppressWarnings("unchecked") var theirs = (java.util.List<PetData>) both[1];
                    PetData myPet = mine.stream().filter(p -> p.type() == senderType).findFirst().orElse(null);
                    PetData theirPet = theirs.stream().filter(p -> p.type() == targetType).findFirst().orElse(null);
                    if (myPet == null || theirPet == null) { sender.sendMessage(ChatColor.RED + "One of the selected pets is not owned."); return; }
                    trades.put(target.getUniqueId(), new Trade(sender.getUniqueId(), myPet.id(), theirPet.id(), sender.getName()));
                    sender.sendMessage(ChatColor.GREEN + "Trade offer sent to " + target.getName() + ".");
                    target.sendMessage(ChatColor.GOLD + sender.getName() + " wants to trade " + myPet.name() + " for your " + theirPet.name() + ".");
                    target.sendMessage(ChatColor.YELLOW + "Use /pets trade accept or /pets trade deny.");
                }));
    }

    public void acceptTrade(Player target) {
        Trade trade = trades.remove(target.getUniqueId());
        if (trade == null) { target.sendMessage(ChatColor.RED + "You have no pending trade."); return; }
        repository.swapPets(trade.sender(), trade.senderPet(), target.getUniqueId(), trade.targetPet())
                .whenComplete((ok, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null || !Boolean.TRUE.equals(ok)) {
                        target.sendMessage(ChatColor.RED + "Trade failed. Neither pet was transferred.");
                        return;
                    }
                    pets.despawn(trade.sender());
                    pets.despawn(target.getUniqueId());
                    target.sendMessage(ChatColor.GREEN + "Trade completed successfully!");
                    Player sender = Bukkit.getPlayer(trade.sender());
                    if (sender != null) sender.sendMessage(ChatColor.GREEN + "Your trade with " + target.getName() + " completed!");
                }));
    }

    public void denyTrade(Player target) {
        Trade trade = trades.remove(target.getUniqueId());
        if (trade == null) { target.sendMessage(ChatColor.RED + "You have no pending trade."); return; }
        target.sendMessage(ChatColor.YELLOW + "Trade declined.");
        Player sender = Bukkit.getPlayer(trade.sender());
        if (sender != null) sender.sendMessage(ChatColor.RED + target.getName() + " declined your trade.");
    }
}
