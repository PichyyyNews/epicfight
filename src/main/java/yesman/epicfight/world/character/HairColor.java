package yesman.epicfight.world.character;

public enum HairColor {
    NATURAL("natural", "Original", 190, 190, 195),
    BLACK("black", "Black", 34, 34, 40),
    DARK_BROWN("dark_brown", "Dark Brown", 82, 52, 34),
    BROWN("brown", "Brown", 136, 86, 52),
    BLONDE("blonde", "Blonde", 232, 198, 108),
    PLATINUM("platinum", "Silver", 224, 228, 238),
    RED("red", "Crimson", 196, 48, 52),
    GINGER("ginger", "Auburn", 206, 104, 48),
    BLUE("blue", "Blue", 62, 118, 214),
    CYAN("cyan", "Cyan", 78, 198, 218),
    PURPLE("purple", "Purple", 146, 78, 206),
    PINK("pink", "Sakura", 232, 134, 178),
    GREEN("green", "Emerald", 64, 172, 92),
    GOLD("gold", "Gold", 242, 186, 48);

    private final String id;
    private final String displayName;
    private final int r;
    private final int g;
    private final int b;

    HairColor(String id, String displayName, int r, int g, int b) {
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

    public HairColor next() {
        HairColor[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }

    public HairColor prev() {
        HairColor[] values = values();
        return values[(this.ordinal() - 1 + values.length) % values.length];
    }

    public static HairColor byId(String id) {
        if (id == null) return NATURAL;
        for (HairColor c : values()) {
            if (c.id.equals(id)) {
                return c;
            }
        }
        return NATURAL;
    }
}
