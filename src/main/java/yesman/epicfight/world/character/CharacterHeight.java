package yesman.epicfight.world.character;

public enum CharacterHeight {
    SHORT("short", "Short", 0.85D),
    MEDIUM("medium", "Medium", 1.00D),
    TALL("tall", "Tall", 1.12D);

    private final String id;
    private final String displayName;
    private final double scale;

    CharacterHeight(String id, String displayName, double scale) {
        this.id = id;
        this.displayName = displayName;
        this.scale = scale;
    }

    public String getId() {
        return this.id;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public double getScale() {
        return this.scale;
    }

    public static CharacterHeight byId(String id) {
        if (id == null) return MEDIUM;
        for (CharacterHeight h : values()) {
            if (h.id.equals(id)) {
                return h;
            }
        }
        return MEDIUM;
    }
}
