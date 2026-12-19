package yesman.epicfight.world.character;

/**
 * Base / earthy medieval RPG tone palette for tinting grayscale outfit layers
 * (shirt + sleeves, pants, and shoes).
 */
public enum OutfitColor {
    LINEN("linen", "Linen", 216, 208, 194),
    SLATE_GRAY("slate_gray", "Slate Gray", 122, 128, 136),
    CHARCOAL("charcoal", "Charcoal", 62, 66, 72),
    WARM_BROWN("warm_brown", "Leather", 118, 82, 56),
    DARK_BROWN("dark_brown", "Dark Leather", 74, 52, 38),
    TAN("tan", "Sand Tan", 184, 152, 110),
    OLIVE("olive", "Olive", 98, 112, 80),
    FOREST("forest", "Forest", 60, 86, 64),
    NAVY("navy", "Navy", 58, 78, 108),
    BURGUNDY("burgundy", "Burgundy", 114, 54, 58);

    private final String id;
    private final String displayName;
    private final int r;
    private final int g;
    private final int b;

    OutfitColor(String id, String displayName, int r, int g, int b) {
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

    public int getR() {
        return this.r;
    }

    public int getG() {
        return this.g;
    }

    public int getB() {
        return this.b;
    }

    public int getArgb() {
        return (0xFF << 24) | (this.r << 16) | (this.g << 8) | this.b;
    }

    public static OutfitColor byId(String id, OutfitColor fallback) {
        if (id == null) return fallback;
        for (OutfitColor c : values()) {
            if (c.id.equals(id)) {
                return c;
            }
        }
        return fallback;
    }
}
