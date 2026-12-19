package yesman.epicfight.world.activeskill;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persistent Active Skill Points, unlocked skills, 5 hotbar bindings (Q/E/R/T/G),
 * Mana (default Max 100, +8/s regen), and per-slot cooldown tracking.
 */
public final class PlayerActiveSkillData {
    public static final String TAG_ROOT = "epicfight_active_skills";
    private static final String TAG_POINTS = "skill_points";
    private static final String TAG_LAST_LEVEL = "last_level";
    private static final String TAG_MANA = "mana";
    private static final String TAG_UNLOCKED = "unlocked";
    private static final String TAG_SLOTS = "slots";

    public static final float DEFAULT_MAX_MANA = 100.0F;
    public static final float MANA_REGEN_PER_TICK = 8.0F / 20.0F; // +8 Mana/sec

    // Server-side per-player cooldowns: slot index 0..4 -> remaining ticks
    private static final Map<UUID, int[]> SERVER_COOLDOWNS = new ConcurrentHashMap<>();

    // Client-side mirrors
    private static int clientPoints = 1;
    private static float clientMana = DEFAULT_MAX_MANA;
    private static float clientMaxMana = DEFAULT_MAX_MANA;
    private static final Set<String> clientUnlocked = new LinkedHashSet<>();
    private static final String[] clientSlots = { "", "", "", "", "" };
    private static final int[] clientCooldowns = new int[ActiveSkillCatalog.SLOT_COUNT];
    private static final int[] clientMaxCooldowns = new int[ActiveSkillCatalog.SLOT_COUNT];

    private PlayerActiveSkillData() {}

    public static CompoundTag getOrCreateTag(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(TAG_ROOT, Tag.TAG_COMPOUND)) {
            CompoundTag tag = new CompoundTag();
            tag.putInt(TAG_POINTS, 1); // Start with 1 free Active Skill Point
            tag.putInt(TAG_LAST_LEVEL, player.experienceLevel);
            tag.putFloat(TAG_MANA, DEFAULT_MAX_MANA);
            tag.put(TAG_UNLOCKED, new ListTag());
            ListTag slots = new ListTag();
            for (int i = 0; i < ActiveSkillCatalog.SLOT_COUNT; i++) {
                slots.add(StringTag.valueOf(""));
            }
            tag.put(TAG_SLOTS, slots);
            persistent.put(TAG_ROOT, tag);
        }
        return persistent.getCompound(TAG_ROOT);
    }

    public static int getPoints(Player player) {
        return getOrCreateTag(player).getInt(TAG_POINTS);
    }

    public static void addPoints(Player player, int amount) {
        CompoundTag tag = getOrCreateTag(player);
        tag.putInt(TAG_POINTS, Math.max(0, tag.getInt(TAG_POINTS) + amount));
    }

    public static int getLastTrackedLevel(Player player) {
        return getOrCreateTag(player).getInt(TAG_LAST_LEVEL);
    }

    public static void setLastTrackedLevel(Player player, int level) {
        getOrCreateTag(player).putInt(TAG_LAST_LEVEL, level);
    }

    public static float getMaxMana(Player player) {
        return DEFAULT_MAX_MANA;
    }

    public static float getMana(Player player) {
        CompoundTag tag = getOrCreateTag(player);
        return Math.min(getMaxMana(player), Math.max(0.0F, tag.getFloat(TAG_MANA)));
    }

    public static void setMana(Player player, float value) {
        CompoundTag tag = getOrCreateTag(player);
        tag.putFloat(TAG_MANA, Math.max(0.0F, Math.min(getMaxMana(player), value)));
    }

    public static Set<String> getUnlocked(Player player) {
        ListTag list = getOrCreateTag(player).getList(TAG_UNLOCKED, Tag.TAG_STRING);
        Set<String> out = new LinkedHashSet<>();
        for (int i = 0; i < list.size(); i++) {
            String id = list.getString(i);
            if (ActiveSkillCatalog.get(id) != null) {
                out.add(id);
            }
        }
        return out;
    }

    public static List<String> getSlots(Player player) {
        ListTag list = getOrCreateTag(player).getList(TAG_SLOTS, Tag.TAG_STRING);
        List<String> out = new ArrayList<>(ActiveSkillCatalog.SLOT_COUNT);
        for (int i = 0; i < ActiveSkillCatalog.SLOT_COUNT; i++) {
            out.add(i < list.size() ? list.getString(i) : "");
        }
        return out;
    }

    public static boolean unlockSkill(Player player, String skillId) {
        ActiveSkillCatalog.Entry entry = ActiveSkillCatalog.get(skillId);
        if (entry == null) return false;
        Set<String> unlocked = getUnlocked(player);
        if (unlocked.contains(skillId)) return false;
        int cost = entry.pointCost();
        int pts = getPoints(player);
        if (pts < cost) return false;

        CompoundTag tag = getOrCreateTag(player);
        tag.putInt(TAG_POINTS, pts - cost);
        ListTag list = tag.getList(TAG_UNLOCKED, Tag.TAG_STRING);
        list.add(StringTag.valueOf(skillId));
        tag.put(TAG_UNLOCKED, list);
        return true;
    }

    public static boolean equipSkill(Player player, int slot, String skillId) {
        if (slot < 0 || slot >= ActiveSkillCatalog.SLOT_COUNT) return false;
        String safeId = skillId == null ? "" : skillId;
        if (!safeId.isEmpty()) {
            if (ActiveSkillCatalog.get(safeId) == null || !getUnlocked(player).contains(safeId)) {
                return false;
            }
        }
        List<String> slots = getSlots(player);
        // Avoid duplicate binding across hotbar slots
        if (!safeId.isEmpty()) {
            for (int i = 0; i < slots.size(); i++) {
                if (i != slot && safeId.equals(slots.get(i))) {
                    slots.set(i, "");
                }
            }
        }
        slots.set(slot, safeId);
        ListTag tagList = new ListTag();
        for (String s : slots) {
            tagList.add(StringTag.valueOf(s));
        }
        getOrCreateTag(player).put(TAG_SLOTS, tagList);
        return true;
    }

    public static int[] getServerCooldowns(UUID uuid) {
        return SERVER_COOLDOWNS.computeIfAbsent(uuid, k -> new int[ActiveSkillCatalog.SLOT_COUNT]);
    }

    public static void clearServerCooldowns(UUID uuid) {
        SERVER_COOLDOWNS.remove(uuid);
    }

    public static void tickServerCooldowns(UUID uuid) {
        int[] cds = SERVER_COOLDOWNS.get(uuid);
        if (cds == null) return;
        for (int i = 0; i < cds.length; i++) {
            if (cds[i] > 0) cds[i]--;
        }
    }

    public static List<Integer> getServerCooldownList(UUID uuid) {
        int[] cds = getServerCooldowns(uuid);
        List<Integer> out = new ArrayList<>(cds.length);
        for (int v : cds) out.add(v);
        return out;
    }

    // --- Client mirrors ---
    public static void updateClient(int points, float mana, float maxMana, List<String> unlocked, List<String> slots, List<Integer> cooldowns, List<Integer> maxCooldowns) {
        clientPoints = points;
        clientMana = mana;
        clientMaxMana = Math.max(1.0F, maxMana);
        clientUnlocked.clear();
        clientUnlocked.addAll(unlocked);
        for (int i = 0; i < ActiveSkillCatalog.SLOT_COUNT; i++) {
            clientSlots[i] = i < slots.size() ? slots.get(i) : "";
            clientCooldowns[i] = i < cooldowns.size() ? cooldowns.get(i) : 0;
            clientMaxCooldowns[i] = i < maxCooldowns.size() ? Math.max(1, maxCooldowns.get(i)) : 1;
        }
    }

    public static void tickClient() {
        for (int i = 0; i < ActiveSkillCatalog.SLOT_COUNT; i++) {
            if (clientCooldowns[i] > 0) clientCooldowns[i]--;
        }
        if (clientMana < clientMaxMana) {
            clientMana = Math.min(clientMaxMana, clientMana + MANA_REGEN_PER_TICK);
        }
    }

    public static int getClientPoints() {
        return clientPoints;
    }

    public static float getClientMana() {
        return clientMana;
    }

    public static float getClientMaxMana() {
        return clientMaxMana;
    }

    public static boolean isClientUnlocked(String skillId) {
        return clientUnlocked.contains(skillId);
    }

    public static String getClientSlotSkill(int slot) {
        return (slot >= 0 && slot < ActiveSkillCatalog.SLOT_COUNT) ? clientSlots[slot] : "";
    }

    public static int getClientSlotCooldown(int slot) {
        return (slot >= 0 && slot < ActiveSkillCatalog.SLOT_COUNT) ? clientCooldowns[slot] : 0;
    }

    public static int getClientSlotMaxCooldown(int slot) {
        return (slot >= 0 && slot < ActiveSkillCatalog.SLOT_COUNT) ? clientMaxCooldowns[slot] : 1;
    }

    public static int findClientEquippedSlot(String skillId) {
        if (skillId == null || skillId.isEmpty()) return -1;
        for (int i = 0; i < ActiveSkillCatalog.SLOT_COUNT; i++) {
            if (skillId.equals(clientSlots[i])) return i;
        }
        return -1;
    }

    public static Set<String> getClientUnlocked() {
        return Collections.unmodifiableSet(clientUnlocked);
    }

    public static List<String> getClientSlotsList() {
        return Arrays.asList(clientSlots.clone());
    }
}
