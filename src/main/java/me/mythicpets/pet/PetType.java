package me.mythicpets.pet;

import java.util.Locale;

public enum PetType {
    BASIC("Basic Ember","BLAZE","Ember Spark","A faint flame pulse; the shared starter companion.",10,2,2,0.75),
    FIRE_DRAGON("Fire Dragon","BLAZE","Flame Aura","Occasionally grants fire resistance.",24,9,5,1.08),
    FROST_WOLF("Frost Wolf","WOLF","Frost Guard","Grants resistance when its owner is under pressure.",22,7,7,1.18),
    PHOENIX("Phoenix","PHOENIX","Renewal","Periodically restores a small amount of owner health.",20,6,4,1.12),
    STONE_GOLEM("Stone Golem","IRON_GOLEM","Stone Skin","Provides a defensive resistance pulse.",32,8,10,0.78),
    SHADOW_PANTHER("Shadow Panther","BLACK_CAT","Shadow Step","Periodically boosts owner movement speed.",19,10,4,1.35),
    THUNDER_DRAGON("Thunder Dragon","ENDER_DRAGON","Static Charge","Periodically grants a short haste pulse.",23,11,5,1.10),
    CELESTIAL("Celestial","ALLAY","Blessing","Periodically grants regeneration.",21,6,6,1.04),
    VOID_BEAST("Void Beast","ENDERMAN","Void Walk","Periodically grants slow falling.",26,10,7,0.96);

    private final String displayName, icon, ability, description;
    private final int health, attack, defense;
    private final double speed;

    PetType(String displayName,String icon,String ability,String description,int health,int attack,int defense,double speed) {
        this.displayName=displayName;this.icon=icon;this.ability=ability;this.description=description;
        this.health=health;this.attack=attack;this.defense=defense;this.speed=speed;
    }
    public String displayName(){return displayName;}
    public String icon(){return icon;}
    public String ability(){return ability;}
    public String description(){return description;}
    public int health(){return health;}
    public int attack(){return attack;}
    public int defense(){return defense;}
    public double speed(){return speed;}
    public static PetType parse(String input) {
        String normalized=input.toUpperCase(Locale.ROOT).replace('-','_').replace(' ','_');
        return valueOf(normalized);
    }
}
