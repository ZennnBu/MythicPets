package me.mythicpets;

import me.mythicpets.api.MythicPetsAPI;
import me.mythicpets.command.MPetsCommand;
import me.mythicpets.command.PetsCommand;
import me.mythicpets.data.PetRepository;
import me.mythicpets.integration.MythicPetsExpansion;
import me.mythicpets.listener.DailyQuestListener;
import me.mythicpets.listener.PetListener;
import me.mythicpets.listener.ResourcePackListener;
import me.mythicpets.listener.XpItemListener;
import me.mythicpets.menu.PetMenuListener;
import me.mythicpets.menu.PetMarketListener;
import me.mythicpets.pet.PetManager;
import me.mythicpets.pet.PetSocialManager;
import me.mythicpets.quest.DailyQuestManager;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class MythicPets extends JavaPlugin {
    private PetRepository repository;
    private PetManager petManager;
    private PetSocialManager social;
    private DailyQuestManager quests;
    private MythicPetsAPI api;

    @Override public void onEnable() {
        saveDefaultConfig();
        repository = new PetRepository(this);
        repository.open();
        petManager = new PetManager(this, repository);
        quests = new DailyQuestManager(this, petManager);
        social = new PetSocialManager(this, repository, petManager);
        api = new MythicPetsAPI(this);

        PetsCommand petsCommand = new PetsCommand(this, petManager, repository, quests);
        getCommand("pets").setExecutor(petsCommand);
        getCommand("pets").setTabCompleter(petsCommand);
        getCommand("mpets").setExecutor(new MPetsCommand(this, repository, petManager));

        Bukkit.getPluginManager().registerEvents(new PetListener(this, petManager, repository), this);
        Bukkit.getPluginManager().registerEvents(new PetMenuListener(this, petManager, repository), this);
        Bukkit.getPluginManager().registerEvents(new PetMarketListener(this, repository, petManager), this);
        Bukkit.getPluginManager().registerEvents(new me.mythicpets.menu.PetInteractionListener(this, petManager), this);
        Bukkit.getPluginManager().registerEvents(new DailyQuestListener(quests), this);
        Bukkit.getPluginManager().registerEvents(new XpItemListener(this, petManager), this);
        Bukkit.getPluginManager().registerEvents(new ResourcePackListener(this), this);
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new MythicPetsExpansion(this).register();
            getLogger().info("PlaceholderAPI expansion registered.");
        }
        petManager.start();
        getLogger().info("MythicPets enabled. Loaded 8 pet archetypes.");
    }

    @Override public void onDisable() {
        if (quests != null) quests.save();
        if (petManager != null) petManager.shutdown();
        if (repository != null) repository.close();
    }

    public void reloadPlugin() {
        reloadConfig();
        if (petManager != null) petManager.refreshSettings();
    }

    public PetManager pets() { return petManager; }
    public PetSocialManager social() { return social; }
    public DailyQuestManager quests() { return quests; }
    public PetRepository getRepository() { return repository; }
    public MythicPetsAPI api() { return api; }
}
