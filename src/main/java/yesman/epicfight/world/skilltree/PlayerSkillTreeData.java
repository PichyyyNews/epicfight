package yesman.epicfight.world.skilltree;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import yesman.epicfight.main.EpicFightMod;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public final class PlayerSkillTreeData {
    private static final String TAG_ROOT = "epicfight_skill_tree";
    private static final String TAG_POINTS = "skill_points";
    private static final String TAG_LAST_LEVEL = "last_level";
    private static final String TAG_NODES = "allocated_nodes";

    private static final ResourceLocation MOD_ATK = EpicFightMod.identifier("skill_tree_attack_damage");
    private static final ResourceLocation MOD_HP = EpicFightMod.identifier("skill_tree_max_health");
    private static final ResourceLocation MOD_ARMOR = EpicFightMod.identifier("skill_tree_armor");
    private static final ResourceLocation MOD_ATK_SPD = EpicFightMod.identifier("skill_tree_attack_speed");

    // Client-side mirror
    private static int clientSkillPoints = 0;
    private static final Set<String> clientAllocatedNodes = new LinkedHashSet<>();

    static {
        clientAllocatedNodes.add(PassiveSkillTree.START_NODE_ID);
    }

    private PlayerSkillTreeData() {
    }

    private static CompoundTag getOrCreateTag(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(TAG_ROOT, Tag.TAG_COMPOUND)) {
            CompoundTag tag = new CompoundTag();
            tag.putInt(TAG_POINTS, 0);
            tag.putInt(TAG_LAST_LEVEL, player.experienceLevel);
            ListTag list = new ListTag();
            list.add(StringTag.valueOf(PassiveSkillTree.START_NODE_ID));
            tag.put(TAG_NODES, list);
            persistent.put(TAG_ROOT, tag);
        }
        return persistent.getCompound(TAG_ROOT);
    }

    public static int getSkillPoints(Player player) {
        return getOrCreateTag(player).getInt(TAG_POINTS);
    }

    public static void addSkillPoints(Player player, int amount) {
        CompoundTag tag = getOrCreateTag(player);
        tag.putInt(TAG_POINTS, Math.max(0, tag.getInt(TAG_POINTS) + amount));
    }

    public static int getLastTrackedLevel(Player player) {
        return getOrCreateTag(player).getInt(TAG_LAST_LEVEL);
    }

    public static void setLastTrackedLevel(Player player, int level) {
        getOrCreateTag(player).putInt(TAG_LAST_LEVEL, level);
    }

    public static Set<String> getAllocatedNodes(Player player) {
        CompoundTag tag = getOrCreateTag(player);
        ListTag list = tag.getList(TAG_NODES, Tag.TAG_STRING);
        Set<String> nodes = new LinkedHashSet<>();
        nodes.add(PassiveSkillTree.START_NODE_ID);
        for (int i = 0; i < list.size(); i++) {
            nodes.add(list.getString(i));
        }
        return nodes;
    }

    public static boolean canAllocate(Player player, String nodeId) {
        if (getSkillPoints(player) <= 0) {
            return false;
        }
        PassiveNode node = PassiveSkillTree.getNode(nodeId);
        if (node == null) {
            return false;
        }
        Set<String> allocated = getAllocatedNodes(player);
        if (allocated.contains(nodeId)) {
            return false;
        }
        for (String neighbor : node.getNeighbors()) {
            if (allocated.contains(neighbor)) {
                return true;
            }
        }
        return false;
    }

    public static boolean allocateNode(Player player, String nodeId) {
        if (!canAllocate(player, nodeId)) {
            return false;
        }
        CompoundTag tag = getOrCreateTag(player);
        tag.putInt(TAG_POINTS, tag.getInt(TAG_POINTS) - 1);
        ListTag list = tag.getList(TAG_NODES, Tag.TAG_STRING);
        list.add(StringTag.valueOf(nodeId));
        tag.put(TAG_NODES, list);
        applyAttributes(player);
        return true;
    }

    public static void reset(Player player) {
        Set<String> allocated = getAllocatedNodes(player);
        int refunded = Math.max(0, allocated.size() - 1);
        CompoundTag tag = getOrCreateTag(player);
        tag.putInt(TAG_POINTS, tag.getInt(TAG_POINTS) + refunded);
        ListTag list = new ListTag();
        list.add(StringTag.valueOf(PassiveSkillTree.START_NODE_ID));
        tag.put(TAG_NODES, list);
        applyAttributes(player);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    public static void applyAttributes(Player player) {
        Set<String> allocated = getAllocatedNodes(player);
        double atk = 0.0;
        double hp = 0.0;
        double armor = 0.0;
        double atkSpd = 0.0;

        for (String id : allocated) {
            PassiveNode node = PassiveSkillTree.getNode(id);
            if (node == null) continue;
            switch (node.getStatType()) {
                case ATTACK_DAMAGE -> atk += node.getAmount();
                case MAX_HEALTH -> hp += node.getAmount();
                case ARMOR -> armor += node.getAmount();
                case ATTACK_SPEED -> atkSpd += node.getAmount();
                default -> {}
            }
        }

        updateModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), MOD_ATK, atk);
        updateModifier(player.getAttribute(Attributes.MAX_HEALTH), MOD_HP, hp);
        updateModifier(player.getAttribute(Attributes.ARMOR), MOD_ARMOR, armor);
        updateModifier(player.getAttribute(Attributes.ATTACK_SPEED), MOD_ATK_SPD, atkSpd);
    }

    private static void updateModifier(AttributeInstance instance, ResourceLocation id, double amount) {
        if (instance == null) return;
        instance.removeModifier(id);
        if (amount != 0.0) {
            instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    public static double getCritRate(Player player) {
        double rate = 0.0;
        for (String id : getAllocatedNodes(player)) {
            PassiveNode node = PassiveSkillTree.getNode(id);
            if (node != null && node.getStatType() == SkillTreeStatType.CRIT_RATE) {
                rate += node.getAmount();
            }
        }
        return rate;
    }

    public static double getCritDamageBonus(Player player) {
        double bonus = 0.0;
        for (String id : getAllocatedNodes(player)) {
            PassiveNode node = PassiveSkillTree.getNode(id);
            if (node != null && node.getStatType() == SkillTreeStatType.CRIT_DAMAGE) {
                bonus += node.getAmount();
            }
        }
        return bonus;
    }

    // Client mirror methods
    public static void updateClientData(int points, Set<String> nodes) {
        clientSkillPoints = points;
        clientAllocatedNodes.clear();
        clientAllocatedNodes.add(PassiveSkillTree.START_NODE_ID);
        clientAllocatedNodes.addAll(nodes);
    }

    public static int getClientSkillPoints() {
        return clientSkillPoints;
    }

    public static Set<String> getClientAllocatedNodes() {
        return Collections.unmodifiableSet(clientAllocatedNodes);
    }

    public static boolean canClientAllocate(String nodeId) {
        if (clientSkillPoints <= 0) return false;
        PassiveNode node = PassiveSkillTree.getNode(nodeId);
        if (node == null || clientAllocatedNodes.contains(nodeId)) return false;
        for (String neighbor : node.getNeighbors()) {
            if (clientAllocatedNodes.contains(neighbor)) return true;
        }
        return false;
    }
}
