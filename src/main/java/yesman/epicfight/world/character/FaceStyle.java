package yesman.epicfight.world.character;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.main.EpicFightMod;

public enum FaceStyle {
    NONE("none", "None", null),
    FACE_01("face01_blue", "Blue Eyes", tex("face01_blue.png")),
    FACE_02("face02_green", "Green Eyes", tex("face02_green.png")),
    FACE_03("face03_brown", "Brown Eyes", tex("face03_brown.png")),
    FACE_04("face04_purple", "Purple Eyes", tex("face04_purple.png")),
    FACE_05("face05_red", "Red Eyes", tex("face05_red.png")),
    FACE_06("face06_gold", "Gold Eyes", tex("face06_gold.png")),
    FACE_07("face07_cyan", "Cyan Eyes", tex("face07_cyan.png")),
    FACE_08("face08_pink", "Pink Eyes", tex("face08_pink.png")),
    FACE_09("face09_orange", "Orange Eyes", tex("face09_orange.png")),
    FACE_10("face10_silver", "Silver Eyes", tex("face10_silver.png")),
    FACE_11("face11_angry", "Angry", tex("face11_angry.png")),
    FACE_12("face12_sad_tear", "Sad Tear", tex("face12_sad_tear.png")),
    FACE_13("face13_surprised", "Surprised", tex("face13_surprised.png")),
    FACE_14("face14_closed", "Closed", tex("face14_closed.png")),
    FACE_15("face15_sleepy", "Sleepy", tex("face15_sleepy.png")),
    FACE_16("face16_wink", "Wink", tex("face16_wink.png")),
    FACE_17("face17_happy_caret", "Happy", tex("face17_happy_caret.png")),
    FACE_18("face18_x_eyes", "X Eyes", tex("face18_x_eyes.png")),
    FACE_19("face19_heart_eyes", "Heart Eyes", tex("face19_heart_eyes.png")),
    FACE_20("face20_cyclops", "Cyclops", tex("face20_cyclops.png")),
    FACE_21("face21_herobrine_glow", "Herobrine Glow", tex("face21_herobrine_glow.png")),
    FACE_22("face22_ender_purple", "Ender Purple", tex("face22_ender_purple.png")),
    FACE_23("face23_creeper_black", "Creeper", tex("face23_creeper_black.png")),
    FACE_24("face24_look_left", "Look Left", tex("face24_look_left.png")),
    FACE_25("face25_look_right", "Look Right", tex("face25_look_right.png")),
    FACE_26("face26_lashes_pink", "Pink Lashes", tex("face26_lashes_pink.png")),
    FACE_27("face27_anime_sparkle", "Anime Sparkle", tex("face27_anime_sparkle.png")),
    FACE_28("face28_donut_eyes", "Donut Eyes", tex("face28_donut_eyes.png")),
    FACE_29("face29_crying_closed", "Crying Closed", tex("face29_crying_closed.png")),
    FACE_30("face30_pirate_patch", "Pirate Patch", tex("face30_pirate_patch.png"));

    private final String id;
    private final String displayName;
    @Nullable
    private final ResourceLocation texture;

    FaceStyle(String id, String displayName, @Nullable ResourceLocation texture) {
        this.id = id;
        this.displayName = displayName;
        this.texture = texture;
    }

    private static ResourceLocation tex(String file) {
        return EpicFightMod.identifier("textures/entity/faces/" + file);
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

    public FaceStyle prev() {
        FaceStyle[] values = values();
        return values[(this.ordinal() - 1 + values.length) % values.length];
    }

    public static FaceStyle byId(String id) {
        for (FaceStyle style : values()) {
            if (style.id.equals(id)) {
                return style;
            }
        }
        return FACE_01;
    }
}
