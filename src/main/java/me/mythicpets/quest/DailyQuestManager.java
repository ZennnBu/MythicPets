package me.mythicpets.quest;

import me.mythicpets.MythicPets;
import me.mythicpets.pet.PetManager;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class DailyQuestManager {
    private static final int TRAVEL_TARGET = 500, KILL_TARGET = 10;
    private static final long TRAVEL_REWARD = 800, KILL_REWARD = 1200;
    private static final class Progress {
        String day = LocalDate.now(java.time.ZoneOffset.UTC).toString();
        int travel, kills;
        boolean travelClaimed, killsClaimed;
    }
    private final MythicPets plugin; private final PetManager pets; private final File file;
    private final YamlConfiguration yaml; private final Map<UUID, Progress> progress = new HashMap<>();
    public DailyQuestManager(MythicPets plugin, PetManager pets) {
        this.plugin=plugin; this.pets=pets; file=new File(plugin.getDataFolder(),"quests.yml");
        yaml=YamlConfiguration.loadConfiguration(file); load();
        org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin, this::save, 1200L, 1200L);
    }
    private void load() {
        for(String key:yaml.getKeys(false)) try {
            UUID id=UUID.fromString(key); Progress p=new Progress(); p.day=yaml.getString(key+".day",p.day);
            p.travel=yaml.getInt(key+".travel"); p.kills=yaml.getInt(key+".kills");
            p.travelClaimed=yaml.getBoolean(key+".travel-claimed"); p.killsClaimed=yaml.getBoolean(key+".kills-claimed");
            progress.put(id,p);
        } catch(IllegalArgumentException ignored) { }
    }
    private Progress state(UUID id) {
        Progress p=progress.computeIfAbsent(id, ignored->new Progress());
        String today=LocalDate.now(java.time.ZoneOffset.UTC).toString();
        if(!today.equals(p.day)){p.day=today;p.travel=0;p.kills=0;p.travelClaimed=false;p.killsClaimed=false;}
        return p;
    }
    public void addTravel(Player player,double blocks) {
        if(blocks<=0||blocks>20)return; Progress p=state(player.getUniqueId());
        p.travel=Math.min(TRAVEL_TARGET,p.travel+(int)Math.ceil(blocks));
        if(p.travel==TRAVEL_TARGET&&!p.travelClaimed)player.sendMessage(ChatColor.GREEN+"Daily travel quest completed! Use /pets quests claim.");
    }
    public void addKill(Player player) {
        Progress p=state(player.getUniqueId()); p.kills=Math.min(KILL_TARGET,p.kills+1);
        if(p.kills==KILL_TARGET&&!p.killsClaimed)player.sendMessage(ChatColor.GREEN+"Daily hunter quest completed! Use /pets quests claim.");
    }
    public void show(Player player) {
        Progress p=state(player.getUniqueId()); player.sendMessage(ChatColor.DARK_PURPLE+"Daily Pet Quests • "+p.day+" UTC");
        player.sendMessage(ChatColor.YELLOW+"Explorer: "+p.travel+"/"+TRAVEL_TARGET+" blocks • Reward "+TRAVEL_REWARD+" pet XP");
        player.sendMessage(ChatColor.YELLOW+"Hunter: "+p.kills+"/"+KILL_TARGET+" hostile mobs • Reward "+KILL_REWARD+" pet XP");
        player.sendMessage(ChatColor.GRAY+"Claim completed rewards with /pets quests claim.");
    }
    public void claim(Player player) {
        Progress p=state(player.getUniqueId());
        if(pets.active(player.getUniqueId())==null){player.sendMessage(ChatColor.RED+"Summon your pet before claiming quest XP.");return;}
        long reward=0;
        if(p.travel>=TRAVEL_TARGET&&!p.travelClaimed){p.travelClaimed=true;reward+=TRAVEL_REWARD;}
        if(p.kills>=KILL_TARGET&&!p.killsClaimed){p.killsClaimed=true;reward+=KILL_REWARD;}
        if(reward==0){player.sendMessage(ChatColor.RED+"No completed quest rewards are waiting.");return;}
        pets.addXp(player,reward); save(); player.sendMessage(ChatColor.GREEN+"Claimed "+reward+" pet XP!");
    }
    public synchronized void save() {
        for(Map.Entry<UUID,Progress> e:progress.entrySet()){
            String k=e.getKey().toString();Progress p=e.getValue();yaml.set(k+".day",p.day);yaml.set(k+".travel",p.travel);
            yaml.set(k+".kills",p.kills);yaml.set(k+".travel-claimed",p.travelClaimed);yaml.set(k+".kills-claimed",p.killsClaimed);
        }
        try{yaml.save(file);}catch(IOException ex){plugin.getLogger().warning("Could not save daily quests: "+ex.getMessage());}
    }
}
