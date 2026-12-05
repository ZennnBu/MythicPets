package me.mythicpets.listener;

import me.mythicpets.quest.DailyQuestManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;

public final class DailyQuestListener implements Listener {
    private final DailyQuestManager quests;
    public DailyQuestListener(DailyQuestManager quests) { this.quests = quests; }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getWorld() != event.getTo().getWorld()) return;
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) return;
        quests.addTravel(event.getPlayer(), event.getFrom().distance(event.getTo()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onMobDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || event.getEntity() instanceof Player) return;
        if (event.getEntity() instanceof org.bukkit.entity.Monster) quests.addKill(killer);
    }
}
