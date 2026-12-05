package me.mythicpets.pet;

import me.mythicpets.MythicPets;
import me.mythicpets.data.PetRepository;
import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class PetManager {
    private final MythicPets plugin;
    private final PetRepository repository;
    private final Map<UUID, PetData> active = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> displays = new ConcurrentHashMap<>();
    private final Map<UUID, Location> lastTravel = new ConcurrentHashMap<>();
    private int taskId = -1;
    private long tickCounter = 0;
    private long followDistance;
    private double teleportDistance;

    public PetManager(MythicPets plugin, PetRepository repository) {
        this.plugin = plugin;
        this.repository = repository;
        refreshSettings();
    }

    public void refreshSettings() {
        followDistance = Math.max(1, plugin.getConfig().getInt("settings.travel-xp-interval-blocks", 5));
        teleportDistance = plugin.getConfig().getDouble("settings.teleport-distance", 18.0);
    }

    public void start() {
        taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::tick, 5L, 5L);
    }

    public void load(Player player, java.util.function.Consumer<List<PetData>> callback) {
        repository.load(player.getUniqueId()).whenComplete((pets, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (error != null) {
                player.sendMessage(ChatColor.RED + "Could not load your pets. Check the server console.");
                callback.accept(List.of());
            } else callback.accept(pets);
        }));
    }

    public void give(Player player, PetType type, java.util.function.Consumer<Boolean> callback) {
        repository.owns(player.getUniqueId(), type).whenComplete((owns, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (error != null) { callback.accept(false); return; }
            if (owns) { callback.accept(false); return; }
            repository.create(player.getUniqueId(), type).whenComplete((pet, createError) -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (createError == null) callback.accept(true);
                else callback.accept(false);
            }));
        }));
    }

    public void summon(Player player, PetData pet) {
        int max = Math.max(1, plugin.getConfig().getInt("settings.max-active-pets", 1));
        if (!active.containsKey(player.getUniqueId()) && active.size() >= Bukkit.getOnlinePlayers().size() * max + max) {
            player.sendMessage(ChatColor.RED + "Server pet display limit reached.");
            return;
        }
        despawn(player.getUniqueId());
        active.put(player.getUniqueId(), pet);
        spawnDisplay(player, pet);
        lastTravel.put(player.getUniqueId(), player.getLocation().clone());
        player.sendMessage(ChatColor.GREEN + pet.name() + " summoned!");
    }

    private void spawnDisplay(Player owner, PetData pet) {
        Location at = owner.getLocation().add(owner.getLocation().getDirection().multiply(-1.6)).add(0, 0.15, 0);
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey(plugin, pet.type().name().toLowerCase() + "_stage_" + pet.evolutionStage()));
        meta.setDisplayName(ChatColor.GOLD + pet.name());
        item.setItemMeta(meta);
        ItemDisplay display = owner.getWorld().spawn(at, ItemDisplay.class, entity -> {
            entity.setItemStack(item);
            entity.setPersistent(false);
            entity.setInvulnerable(true);
            entity.setGravity(false);
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setTeleportDuration(5);
            entity.setTransformation(transformation(pet.scale()));
            entity.getPersistentDataContainer().set(new NamespacedKey(plugin, "pet_id"),
                    org.bukkit.persistence.PersistentDataType.STRING, pet.id().toString());
        });
        displays.put(owner.getUniqueId(), display.getUniqueId());
    }

    private Transformation transformation(double scale) {
        float s = (float) scale;
        return new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(),
                new Vector3f(s, s, s), new AxisAngle4f());
    }

    public void despawn(UUID owner) {
        UUID entityId = displays.remove(owner);
        active.remove(owner);
        lastTravel.remove(owner);
        if (entityId == null) return;
        for (World world : Bukkit.getWorlds()) {
            var entity = world.getEntity(entityId);
            if (entity != null) { entity.remove(); break; }
        }
    }

    public PetData active(UUID owner) { return active.get(owner); }

    public void addXp(Player owner, long amount) {
        PetData pet = active.get(owner.getUniqueId());
        if (pet == null || amount <= 0) return;
        int oldLevel = pet.level();
        pet.addXp(amount);
        repository.save(pet);
        UUID id = displays.get(owner.getUniqueId());
        if (id != null) {
            var entity = owner.getWorld().getEntity(id);
            if (entity instanceof ItemDisplay display) {
                display.setTransformation(transformation(pet.scale()));
                ItemStack current = display.getItemStack();
                ItemMeta meta = current.getItemMeta();
                meta.setItemModel(new NamespacedKey(plugin, pet.type().name().toLowerCase() + "_stage_" + pet.evolutionStage()));
                current.setItemMeta(meta);
                display.setItemStack(current);
            }
        }
        if (pet.level() > oldLevel) {
            owner.sendMessage(ChatColor.LIGHT_PURPLE + pet.name() + " reached level " + pet.level() + "!");
            if (pet.level() == 25 || pet.level() == 50 || pet.level() == 75 || pet.level() == 100) {
                owner.sendTitle(ChatColor.GOLD + "EVOLUTION!", ChatColor.YELLOW + pet.name() + " evolved to stage " + pet.evolutionStage(), 5, 45, 10);
                owner.playSound(owner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.1f);
                owner.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, owner.getLocation().add(0, 1, 0), 35, 0.6, 0.8, 0.6, 0.05);
            }
        }
    }

    private void tick() {
        tickCounter += 5;
        for (var entry : new ArrayList<>(active.entrySet())) {
            Player owner = Bukkit.getPlayer(entry.getKey());
            if (owner == null || !owner.isOnline()) { despawn(entry.getKey()); continue; }
            UUID displayId = displays.get(entry.getKey());
            var entity = owner.getWorld().getEntity(displayId);
            if (!(entity instanceof ItemDisplay display)) { spawnDisplay(owner, entry.getValue()); continue; }
            Location target = owner.getLocation().clone().subtract(owner.getLocation().getDirection().multiply(1.7)).add(0, 0.15, 0);
            if (!display.getWorld().equals(owner.getWorld())) {
                display.remove(); spawnDisplay(owner, entry.getValue()); continue;
            }
            if (display.getLocation().distanceSquared(owner.getLocation()) > teleportDistance * teleportDistance) {
                display.teleport(target);
            } else {
                display.teleport(target);
            }
            Location previous = lastTravel.get(owner.getUniqueId());
            if (previous != null && previous.getWorld().equals(owner.getWorld())) {
                double moved = previous.distance(owner.getLocation());
                if (moved >= followDistance) {
                    long xp = Math.max(1, Math.round(moved * plugin.getConfig().getDouble("settings.travel-xp-per-block", 0.08)));
                    addXp(owner, xp);
                    lastTravel.put(owner.getUniqueId(), owner.getLocation().clone());
                }
            }
            applyAbility(owner, entry.getValue());
        }
    }

    private void applyAbility(Player player, PetData pet) {
        if (player.getNoDamageTicks() > 0 && pet.type() == PetType.FROST_WOLF) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 50, 0, true, false, true));
        }
        if (tickCounter % 1200 != 0) return;
        switch (pet.type()) {
            case PHOENIX, CELESTIAL -> player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0, true, true, true));
            case STONE_GOLEM -> player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0, true, true, true));
            case SHADOW_PANTHER -> player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 0, true, true, true));
            case THUNDER_DRAGON -> player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 100, 0, true, true, true));
            case VOID_BEAST -> player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 100, 0, true, true, true));
            case FIRE_DRAGON -> player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 100, 0, true, true, true));
            case FROST_WOLF -> player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0, true, true, true));
        }
    }

    public void shutdown() {
        if (taskId != -1) Bukkit.getScheduler().cancelTask(taskId);
        for (UUID owner : new ArrayList<>(active.keySet())) despawn(owner);
    }
}
