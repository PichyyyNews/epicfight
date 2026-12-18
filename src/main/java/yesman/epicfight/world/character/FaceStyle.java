package yesman.epicfight.world.character;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.main.EpicFightMod;

public enum FaceStyle {
    NONE("none", "No Face", null),
    SHARP_EYES("face_1", "Sharp Eyes", EpicFightMod.identifier("textures/entity/faces/face_1.png"));

    private final String id;
    private final String displayName;
    @Nullable
    private final ResourceLocation texture;

    FaceStyle(String id, String displayName, @Nullable ResourceLocation texture) {
        this.id = id;
        this.displayName = displayName;
        this.texture = texture;
    }

    public String getId() {
        return this.id;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    @Nullable
    public ResourceLocation getTexture() {
        return this.texture;
    }

    public FaceStyle next() {
        FaceStyle[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }

    public static FaceStyle byId(String id) {
        for (FaceStyle style : values()) {
            if (style.id.equals(id)) {
                return style;
            }
        }
        return SHARP_EYES;
    }
}
