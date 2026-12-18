package yesman.epicfight.world.character;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerCharacterData {
    private static final String TAG_ROOT = "epicfight_character";
    private static final String TAG_SKIN_TONE = "skin_tone";
    private static final String TAG_FACE_STYLE = "face_style";
    private static final String TAG_EYE_COLOR = "eye_color";
    private static final String TAG_CUSTOMIZED = "customized";

    private static final Map<UUID, SkinTone> CLIENT_SKIN_TONES = new ConcurrentHashMap<>();
    private static final Map<UUID, FaceStyle> CLIENT_FACE_STYLES = new ConcurrentHashMap<>();
    private static final Map<UUID, EyeColor> CLIENT_EYE_COLORS = new ConcurrentHashMap<>();
    private static boolean clientCustomized = true;

    private PlayerCharacterData() {
    }

    private static CompoundTag getOrCreateTag(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(TAG_ROOT, Tag.TAG_COMPOUND)) {
            CompoundTag tag = new CompoundTag();
            tag.putString(TAG_SKIN_TONE, SkinTone.NORMAL.getId());
            tag.putString(TAG_FACE_STYLE, FaceStyle.SHARP_EYES.getId());
            tag.putString(TAG_EYE_COLOR, EyeColor.BLACK.getId());
            tag.putBoolean(TAG_CUSTOMIZED, false);
            persistent.put(TAG_ROOT, tag);
        }
        return persistent.getCompound(TAG_ROOT);
    }

    public static SkinTone getSkinTone(Player player) {
        return SkinTone.byId(getOrCreateTag(player).getString(TAG_SKIN_TONE));
    }

    public static FaceStyle getFaceStyle(Player player) {
        CompoundTag tag = getOrCreateTag(player);
        return tag.contains(TAG_FACE_STYLE) ? FaceStyle.byId(tag.getString(TAG_FACE_STYLE)) : FaceStyle.SHARP_EYES;
    }

    public static EyeColor getEyeColor(Player player) {
        CompoundTag tag = getOrCreateTag(player);
        return tag.contains(TAG_EYE_COLOR) ? EyeColor.byId(tag.getString(TAG_EYE_COLOR)) : EyeColor.BLACK;
    }

    public static boolean isCustomized(Player player) {
        return getOrCreateTag(player).getBoolean(TAG_CUSTOMIZED);
    }

    public static void setAppearance(Player player, SkinTone tone, FaceStyle face, EyeColor eyeColor) {
        CompoundTag tag = getOrCreateTag(player);
        tag.putString(TAG_SKIN_TONE, tone.getId());
        tag.putString(TAG_FACE_STYLE, face.getId());
        tag.putString(TAG_EYE_COLOR, eyeColor.getId());
        tag.putBoolean(TAG_CUSTOMIZED, true);
    }

    public static void updateClient(UUID uuid, SkinTone tone, FaceStyle face, EyeColor eyeColor, boolean customized, boolean isLocalPlayer) {
        CLIENT_SKIN_TONES.put(uuid, tone);
        CLIENT_FACE_STYLES.put(uuid, face);
        CLIENT_EYE_COLORS.put(uuid, eyeColor);
        if (isLocalPlayer) {
            clientCustomized = customized;
        }
    }

    public static SkinTone getClientSkinTone(UUID uuid) {
        return CLIENT_SKIN_TONES.getOrDefault(uuid, SkinTone.NORMAL);
    }

    public static FaceStyle getClientFaceStyle(UUID uuid) {
        return CLIENT_FACE_STYLES.getOrDefault(uuid, FaceStyle.SHARP_EYES);
    }

    public static EyeColor getClientEyeColor(UUID uuid) {
        return CLIENT_EYE_COLORS.getOrDefault(uuid, EyeColor.BLACK);
    }

    public static boolean isClientCustomized() {
        return clientCustomized;
    }
}
