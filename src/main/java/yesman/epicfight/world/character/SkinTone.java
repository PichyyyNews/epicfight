package yesman.epicfight.world.character;

public enum SkinTone {
    PALE_WHITE("pale_white", "Pale White", 252, 232, 224),
    FAIR_WHITE("fair_white", "Fair White", 248, 214, 188),
    NORMAL("normal", "Normal", 232, 182, 146),
    DARK("dark", "Dark", 142, 96, 70),
    GREEN("green", "Green", 122, 186, 108),
    BLUE("blue", "Blue", 118, 172, 228),
    GREY("grey", "Grey", 162, 168, 176),
    CRIMSON("crimson", "Crimson", 205, 68, 68),
    OBSIDIAN("obsidian", "Obsidian", 64, 62, 72),
    FEY("fey", "Fey", 214, 134, 210);

    private final String id;
    private final String displayName;
    private final int targetR;
    private final int targetG;
    private final int targetB;

    SkinTone(String id, String displayName, int targetR, int targetG, int targetB) {
        this.id = id;
        this.displayName = displayName;
        this.targetR = targetR;
        this.targetG = targetG;
        this.targetB = targetB;
    }

    public String getId() {
        return this.id;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public int getTargetR() {
        return this.targetR;
    }

    public int getTargetG() {
        return this.targetG;
    }

    public int getTargetB() {
        return this.targetB;
    }

    public static SkinTone byId(String id) {
        for (SkinTone tone : values()) {
            if (tone.id.equals(id)) {
                return tone;
            }
        }
        return NORMAL;
    }
}
