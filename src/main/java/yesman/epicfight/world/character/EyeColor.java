package yesman.epicfight.world.character;

public enum EyeColor {
    BLACK("black", "Black", 20, 20, 24),
    RED("red", "Red", 215, 40, 40),
    BLUE("blue", "Blue", 45, 145, 240),
    GOLD("gold", "Gold", 240, 190, 35),
    PURPLE("purple", "Purple", 165, 60, 225),
    GREEN("green", "Green", 50, 195, 75);

    private final String id;
    private final String displayName;
    private final int r;
    private final int g;
    private final int b;

    EyeColor(String id, String displayName, int r, int g, int b) {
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

    public EyeColor next() {
        EyeColor[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }

    public static EyeColor byId(String id) {
        for (EyeColor color : values()) {
            if (color.id.equals(id)) {
                return color;
            }
        }
        return BLACK;
    }
}
