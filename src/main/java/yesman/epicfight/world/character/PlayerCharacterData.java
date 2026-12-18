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
    private static final String TAG_CUSTOMIZED = "customized";

    private static final Map<UUID, SkinTone> CLIENT_SKIN_TONES = new ConcurrentHashMap<>();
    private static boolean clientCustomized = true;

    private PlayerCharacterData() {
    }

    private static CompoundTag getOrCreateTag(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(TAG_ROOT, Tag.TAG_COMPOUND)) {
            CompoundTag tag = new CompoundTag();
            tag.putString(TAG_SKIN_TONE, SkinTone.NORMAL.getId());
            tag.putBoolean(TAG_CUSTOMIZED, false);
            persistent.put(TAG_ROOT, tag);
        }
        return persistent.getCompound(TAG_ROOT);
    }

    public static SkinTone getSkinTone(Player player) {
        return SkinTone.byId(getOrCreateTag(player).getString(TAG_SKIN_TONE));
    }

    public static boolean isCustomized(Player player) {
        return getOrCreateTag(player).getBoolean(TAG_CUSTOMIZED);
    }

    public static void setSkinTone(Player player, SkinTone tone) {
        CompoundTag tag = getOrCreateTag(player);
        tag.putString(TAG_SKIN_TONE, tone.getId());
        tag.putBoolean(TAG_CUSTOMIZED, true);
    }

    public static void updateClient(UUID uuid, SkinTone tone, boolean customized, boolean isLocalPlayer) {
        CLIENT_SKIN_TONES.put(uuid, tone);
        if (isLocalPlayer) {
            clientCustomized = customized;
        }
    }

    public static SkinTone getClientSkinTone(UUID uuid) {
        return CLIENT_SKIN_TONES.getOrDefault(uuid, SkinTone.NORMAL);
    }

    public static boolean isClientCustomized() {
        return clientCustomized;
    }

    public static void setClientCustomized(boolean customized) {
        clientCustomized = customized;
    }
}
