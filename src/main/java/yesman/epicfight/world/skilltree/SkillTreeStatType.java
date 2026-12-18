package yesman.epicfight.world.skilltree;

public enum SkillTreeStatType {
    NONE("", false),
    ATTACK_DAMAGE("Attack Damage", false),
    CRIT_DAMAGE("Crit Damage", true),
    MAX_HEALTH("Max Health", false),
    ARMOR("Armor", false),
    CRIT_RATE("Crit Rate", true),
    ATTACK_SPEED("Attack Speed", false),
    SPELL_POWER("Spell Power (Soon)", true),
    MANA_COOLDOWN("Mana & Cooldown (Soon)", true);

    private final String displayName;
    private final boolean percentage;

    SkillTreeStatType(String displayName, boolean percentage) {
        this.displayName = displayName;
        this.percentage = percentage;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public boolean isPercentage() {
        return this.percentage;
    }
}
