package me.mythicpets.menu;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import me.mythicpets.pet.PetData;
import me.mythicpets.pet.PetType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class PetMarketMenu implements InventoryHolder {
    public enum Mode { MAIN, BUY, SELL, CONFIRM_BUY, CONFIRM_SELL, HISTORY }
    private final Inventory inventory;
    private final Mode mode;
    private final PetType selectedType;
    private final UUID selectedPet;
    private final long price;

    private PetMarketMenu(MythicPets plugin, Mode mode, PetType selectedType, UUID selectedPet, long price, int size, String title) {
        this.mode = mode;
        this.selectedType = selectedType;
        this.selectedPet = selectedPet;
        this.price = price;
        this.inventory = Bukkit.createInventory(this, size, ChatColor.BLACK + "✦ " + ChatColor.GOLD + title);
    }

    public static long buyPrice(MythicPets plugin, PetType type) {
        return Math.max(1L, plugin.getConfig().getLong("market.buy-prices." + type.name().toLowerCase(java.util.Locale.ROOT), defaultBuyPrice(type)));
    }

    public static long sellPrice(MythicPets plugin, PetData pet) {
        long base = plugin.getConfig().getLong("market.sell-base." + pet.type().name().toLowerCase(java.util.Locale.ROOT), defaultSellBase(pet.type()));
        double multiplier = 1.0 + (pet.level() - 1) * plugin.getConfig().getDouble("market.sell-level-multiplier", 0.035);
        return Math.max(1L, Math.round(base * multiplier));
    }

    private static long defaultBuyPrice(PetType type) {
        return switch (type) {
            case BASIC -> 100;
            case FIRE_DRAGON -> 450;
            case FROST_WOLF -> 500;
            case PHOENIX -> 700;
            case STONE_GOLEM -> 650;
            case SHADOW_PANTHER -> 850;
            case THUNDER_DRAGON -> 1000;
            case CELESTIAL -> 1400;
            case VOID_BEAST -> 2000;
        };
    }

    private static long defaultSellBase(PetType type) {
        return switch (type) {
            case BASIC -> 25;
            case FIRE_DRAGON -> 120;
            case FROST_WOLF -> 130;
            case PHOENIX -> 180;
            case STONE_GOLEM -> 150;
            case SHADOW_PANTHER -> 220;
            case THUNDER_DRAGON -> 260;
            case CELESTIAL -> 350;
            case VOID_BEAST -> 500;
        };
    }

    private static ItemStack item(MythicPets plugin, Material material, String name, List<String> lore, String action, String value) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(lore);
        if (action != null) meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "market_action"), PersistentDataType.STRING, action);
        if (value != null) meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "market_value"), PersistentDataType.STRING, value);
        stack.setItemMeta(meta);
        return stack;
    }

    public static void openMain(MythicPets plugin, Player player, PetRepository repository) {
        repository.getCoins(player.getUniqueId()).whenComplete((balance, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            PetMarketMenu menu = new PetMarketMenu(plugin, Mode.MAIN, null, null, 0, 27, "MYTHIC MARKET");
            menu.inventory.setItem(11, item(plugin, Material.EMERALD, ChatColor.GREEN + "BUY PETS",
                    List.of(ChatColor.GRAY + "Purchase new companions", ChatColor.YELLOW + "Click to browse"), "buy", null));
            menu.inventory.setItem(13, item(plugin, Material.GOLD_INGOT, ChatColor.GOLD + "SELL PETS",
                    List.of(ChatColor.GRAY + "Sell an owned pet for coins", ChatColor.YELLOW + "Dynamic level + rarity price"), "sell", null));
            menu.inventory.setItem(15, item(plugin, Material.SUNFLOWER, ChatColor.YELLOW + "MY COINS",
                    List.of(ChatColor.WHITE + "Balance: " + (error == null ? balance : "Unavailable"), ChatColor.GRAY + "Currency: Mythic Coins"), null, null));
            menu.inventory.setItem(22, item(plugin, Material.BOOK, ChatColor.AQUA + "TRANSACTION HISTORY",
                    List.of(ChatColor.GRAY + "View your latest 20 transactions"), "history", null));
            player.openInventory(menu.inventory);
        }));
    }

    public static void openBuy(MythicPets plugin, Player player) {
        PetMarketMenu menu = new PetMarketMenu(plugin, Mode.BUY, null, null, 0, 54, "BUY PETS");
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 21, 22};
        int index = 0;
        for (PetType type : PetType.values()) {
            long cost = buyPrice(plugin, type);
            menu.inventory.setItem(slots[index++], item(plugin, Material.PAPER,
                    ChatColor.GOLD + type.displayName(),
                    List.of(ChatColor.GRAY + "Level 1 companion", ChatColor.YELLOW + "Price: " + cost + " Mythic Coins",
                            ChatColor.GREEN + "Click to confirm purchase"), "buy_select", type.name()));
        }
        menu.inventory.setItem(49, item(plugin, Material.ARROW, ChatColor.YELLOW + "Back to Market", List.of(), "back", null));
        player.openInventory(menu.inventory);
    }

    public static void openSell(MythicPets plugin, Player player, List<PetData> pets) {
        PetMarketMenu menu = new PetMarketMenu(plugin, Mode.SELL, null, null, 0, 54, "SELL YOUR PETS");
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        int index = 0;
        for (PetData pet : pets) {
            if (index >= slots.length) break;
            long value = sellPrice(plugin, pet);
            menu.inventory.setItem(slots[index++], item(plugin, Material.PAPER,
                    ChatColor.GOLD + pet.name(),
                    List.of(ChatColor.GRAY + pet.type().displayName() + " • Level " + pet.level(),
                            ChatColor.YELLOW + "Sell value: " + value + " Mythic Coins",
                            ChatColor.GREEN + "Click to review sale"), "sell_select", pet.id() + ":" + value));
        }
        if (pets.isEmpty()) menu.inventory.setItem(22, item(plugin, Material.BARRIER, ChatColor.RED + "No pets available", List.of(), null, null));
        menu.inventory.setItem(49, item(plugin, Material.ARROW, ChatColor.YELLOW + "Back to Market", List.of(), "back", null));
        player.openInventory(menu.inventory);
    }

    public static void openConfirmBuy(MythicPets plugin, Player player, PetType type) {
        long cost = buyPrice(plugin, type);
        PetMarketMenu menu = new PetMarketMenu(plugin, Mode.CONFIRM_BUY, type, null, cost, 27, "CONFIRM PURCHASE");
        menu.inventory.setItem(11, item(plugin, Material.LIME_CONCRETE, ChatColor.GREEN + "CONFIRM",
                List.of(ChatColor.WHITE + "Buy " + type.displayName(), ChatColor.YELLOW + String.valueOf(cost) + " Mythic Coins"), "confirm_buy", null));
        menu.inventory.setItem(15, item(plugin, Material.RED_CONCRETE, ChatColor.RED + "CANCEL", List.of(), "back_buy", null));
        player.openInventory(menu.inventory);
    }

    public static void openConfirmSell(MythicPets plugin, Player player, UUID petId, long price) {
        PetMarketMenu menu = new PetMarketMenu(plugin, Mode.CONFIRM_SELL, null, petId, price, 27, "CONFIRM PET SALE");
        menu.inventory.setItem(11, item(plugin, Material.LIME_CONCRETE, ChatColor.GREEN + "CONFIRM SALE",
                List.of(ChatColor.YELLOW + "Receive " + price + " Mythic Coins", ChatColor.RED + "This pet will be permanently sold"), "confirm_sell", null));
        menu.inventory.setItem(15, item(plugin, Material.RED_CONCRETE, ChatColor.RED + "CANCEL", List.of(), "back_sell", null));
        player.openInventory(menu.inventory);
    }

    public static void openHistory(MythicPets plugin, Player player, PetRepository repository) {
        repository.transactionHistory(player.getUniqueId(), 20).whenComplete((rows, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            PetMarketMenu menu = new PetMarketMenu(plugin, Mode.HISTORY, null, null, 0, 54, "TRANSACTION HISTORY");
            if (error == null && rows != null && !rows.isEmpty()) {
                int slot = 10;
                for (String row : rows) {
                    if (slot > 43) break;
                    menu.inventory.setItem(slot++, item(plugin, Material.PAPER, ChatColor.WHITE + row,
                            List.of(ChatColor.GRAY + "Recorded in MythicPets database"), null, null));
                }
            } else menu.inventory.setItem(22, item(plugin, Material.BARRIER, ChatColor.GRAY + "No transactions yet", List.of(), null, null));
            menu.inventory.setItem(49, item(plugin, Material.ARROW, ChatColor.YELLOW + "Back to Market", List.of(), "back", null));
            player.openInventory(menu.inventory);
        }));
    }

    public Mode mode() { return mode; }
    public PetType selectedType() { return selectedType; }
    public UUID selectedPet() { return selectedPet; }
    public long price() { return price; }
    @Override public Inventory getInventory() { return inventory; }
}
