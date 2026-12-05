package me.mythicpets.listener;

import me.mythicpets.MythicPets;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class ResourcePackListener implements Listener {
    private final MythicPets plugin;
    public ResourcePackListener(MythicPets plugin) { this.plugin = plugin; }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getConfig().getBoolean("resource-pack.enabled", false)) return;
        String url = plugin.getConfig().getString("resource-pack.url", "").trim();
        if (url.isEmpty()) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player player = event.getPlayer();
            if (!player.isOnline()) return;
            String hash = plugin.getConfig().getString("resource-pack.sha1", "").trim();
            try {
                if (hash.isEmpty()) player.setResourcePack(url);
                else {
                    if (!hash.matches("(?i)[0-9a-f]{40}")) throw new IllegalArgumentException("SHA-1 must contain 40 hexadecimal characters");
                    byte[] bytes = new byte[20];
                    for (int i=0;i<20;i++) bytes[i]=(byte)Integer.parseInt(hash.substring(i*2,i*2+2),16);
                    player.setResourcePack(url, bytes);
                }
            } catch (Exception ex) {
                plugin.getLogger().warning("Could not send resource pack: " + ex.getMessage());
                player.sendMessage(ChatColor.RED + "The server resource pack could not be sent. Please contact staff.");
            }
        }, 40L);
    }
}
