package me.mythicpets.pet;

import java.util.UUID;

public final class PetData {
    private final UUID id;
    private final UUID owner;
    private final PetType type;
    private String name;
    private int level;
    private long xp;

    public PetData(UUID id, UUID owner, PetType type, String name, int level, long xp) {
        this.id = id;
        this.owner = owner;
        this.type = type;
        this.name = name;
        this.level = Math.max(1, Math.min(100, level));
        this.xp = Math.max(0, xp);
    }

    public UUID id() { return id; }
    public UUID owner() { return owner; }
    public PetType type() { return type; }
    public String name() { return name; }
    public void name(String name) { this.name = name; }
    public int level() { return level; }
    public long xp() { return xp; }

    public void addXp(long amount) {
        if (amount <= 0 || level >= 100) return;
        xp = Math.min(Long.MAX_VALUE - amount, xp) + amount;
        while (level < 100 && xp >= xpToNextLevel(level)) {
            xp -= xpToNextLevel(level);
            level++;
        }
        if (level == 100) xp = 0;
    }

    public void setLevel(int target) {
        level = Math.max(1, Math.min(100, target));
        xp = 0;
    }

    public static long xpToNextLevel(int currentLevel) {
        double base = 120.0;
        return Math.max(120L, Math.round(base * Math.pow(Math.max(1, currentLevel), 2.12)));
    }

    public double scale() {
        return scale(8.0);
    }

    public double scale(double configuredMaximum) {
        double maximum = Math.max(0.5, Math.min(12.0, configuredMaximum));
        double minimum = Math.min(0.75, maximum);
        return minimum + (level - 1) / 99.0 * (maximum - minimum);
    }

    public int evolutionStage() {
        if (level >= 100) return 4;
        if (level >= 75) return 3;
        if (level >= 50) return 2;
        if (level >= 25) return 1;
        return 0;
    }
}
