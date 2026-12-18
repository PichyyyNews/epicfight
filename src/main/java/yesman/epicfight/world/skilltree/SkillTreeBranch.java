package yesman.epicfight.world.skilltree;

public enum SkillTreeBranch {
    CORE("Core", 0xFFE6C200),
    STR("Strength", 0xFFFF3B3B),
    VIT("Vitality", 0xFF40C057),
    AGI("Agility", 0xFFFFD43B),
    INT("Intelligence", 0xFF38BDF8);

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
