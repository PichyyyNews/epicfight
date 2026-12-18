package yesman.epicfight.world.skilltree;

public enum SkillTreeBranch {
    CORE("Core", 0xFFE6C200),
    STR("Strength", 0xFFE04848),
    VIT("Vitality", 0xFF40C057),
    DEX("Dexterity", 0xFF22B8CF);

    private final String displayName;
    private final int color;

    SkillTreeBranch(String displayName, int color) {
        this.displayName = displayName;
        this.color = color;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public int getColor() {
        return this.color;
    }
}
