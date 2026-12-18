package org.Interexed.verticality.item;

public enum ClimbingPickTier {

    // Durability, Pull Height, Hang Duration, Fire Resistant, Cooldown
    STONE(131, 1.5, 100, false, 20),
    IRON(250, 2.0, 300, false, 14),
    GOLD(32, 3.5, 200, false, 4),
    DIAMOND(1561, 3.0, 600, false, 10),
    NETHERITE(2031, 3.5, -1, true, 6);

    private final int durability;
    private final double pullHeight;
    private final int hangDuration;
    private final boolean fireResistant;
    private final int cooldown;

    ClimbingPickTier(int durability, double pullHeight,
                     int hangDuration, boolean fireResistant,
                     int cooldown) {

        this.durability = durability;
        this.pullHeight = pullHeight;
        this.hangDuration = hangDuration;
        this.fireResistant = fireResistant;
        this.cooldown = cooldown;
    }

    public int getDurability() {
        return durability;
    }

    public double getPullHeight() {
        return pullHeight;
    }

    public int getHangDuration() {
        return hangDuration;
    }

    public boolean isFireResistant() {
        return fireResistant;
    }

    public int getCooldown() {
        return cooldown;
    }

    // Fall arrest durability divisor
    public int getFallDamageDivisor() {
        return switch (this) {
            case STONE -> 5;
            case IRON -> 8;
            case GOLD -> 10;
            case DIAMOND -> 15;
            case NETHERITE -> 20;
        };
    }

    // Maximum sliding distance
    public double getMaxSlip() {
        return switch (this) {
            case STONE -> 7.5;
            case IRON -> 5.0;
            case GOLD -> 4.0;
            case DIAMOND -> 3.0;
            case NETHERITE -> 1.0;
        };
    }

    // Ceiling attachment ability
    public boolean canAttachToCeiling() {
        return this == DIAMOND || this == NETHERITE;
    }

    // Knockback resistance during attachment
    public float getGripResistance() {
        return this == NETHERITE ? 0.75F : 0.0F;
    }

}