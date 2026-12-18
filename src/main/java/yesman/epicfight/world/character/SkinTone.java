package yesman.epicfight.world.character;

public enum SkinTone {
    PALE_WHITE("pale_white", "ขาวซีด", 1.15F, 1.12F, 1.12F),
    FAIR_WHITE("fair_white", "ขาวนวล", 1.08F, 1.03F, 0.98F),
    NORMAL("normal", "ปกติ", 1.00F, 1.00F, 1.00F),
    DARK("dark", "ผิวเข้ม", 0.68F, 0.54F, 0.45F),
    GREEN("green", "เขียว", 0.55F, 0.92F, 0.50F),
    BLUE("blue", "ฟ้า", 0.52F, 0.78F, 1.05F),
    GREY("grey", "เทา", 0.65F, 0.67F, 0.72F);

    private final String id;
    private final String displayName;
    private final float r;
    private final float g;
    private final float b;

    SkinTone(String id, String displayName, float r, float g, float b) {
        this.id = id;
        this.displayName = displayName;
        this.r = r;
        this.g = g;
        this.b = b;
    }

    public String getId() {
        return this.id;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public float getR() {
        return this.r;
    }

    public float getG() {
        return this.g;
    }

    public float getB() {
        return this.b;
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
