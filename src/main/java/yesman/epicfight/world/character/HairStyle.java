package yesman.epicfight.world.character;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.main.EpicFightMod;

public enum HairStyle {
    NONE("none", "None", null),
    MORNING("hc_morning", "Morning", EpicFightMod.identifier("models/hair/hc_morning.gltf"));

    private final String id;
    private final String displayName;
    @Nullable
    private final ResourceLocation modelLocation;

    HairStyle(String id, String displayName, @Nullable ResourceLocation modelLocation) {
        this.id = id;
        this.displayName = displayName;
        this.modelLocation = modelLocation;
    }

    public String getId() {
        return this.id;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    @Nullable
    public ResourceLocation getModelLocation() {
        return this.modelLocation;
    }

    public HairStyle next() {
        HairStyle[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }

    public HairStyle prev() {
        HairStyle[] values = values();
        return values[(this.ordinal() - 1 + values.length) % values.length];
    }

    public static HairStyle byId(String id) {
        for (HairStyle style : values()) {
            if (style.id.equals(id)) {
                return style;
            }
        }
        return MORNING;
    }
}
