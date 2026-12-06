package me.mythicpets.data;

/** Result of tracking one killer/victim pair's PvP progression. */
public record PvpKillResult(int kills, boolean completed, long transferredXp, boolean onCooldown) { }
