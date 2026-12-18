package yesman.epicfight.world.skilltree;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PassiveSkillTree {
    public static final String START_NODE_ID = "core_start";
    private static final Map<String, PassiveNode> NODES = new LinkedHashMap<>();

    static {
        // Center Start Node
        addNode(new PassiveNode(START_NODE_ID, "Origin", SkillTreeBranch.CORE, SkillTreeStatType.NONE, 0.0, 0.0F, 0.0F, true));

        // ================= STR BRANCH (Top, -90 deg) =================
        addNode(new PassiveNode("str_root", "Brute Strength", SkillTreeBranch.STR, SkillTreeStatType.ATTACK_DAMAGE, 1.5, 0.0F, -65.0F, false));
        connect(START_NODE_ID, "str_root");

        // STR Sub-path A: Attack Damage (Left-up)
        addNode(new PassiveNode("str_atk_1", "Heavy Blows", SkillTreeBranch.STR, SkillTreeStatType.ATTACK_DAMAGE, 2.0, -45.0F, -120.0F, false));
        addNode(new PassiveNode("str_atk_2", "Titan's Might", SkillTreeBranch.STR, SkillTreeStatType.ATTACK_DAMAGE, 3.0, -75.0F, -180.0F, false));
        addNode(new PassiveNode("str_atk_notable", "Executioner", SkillTreeBranch.STR, SkillTreeStatType.ATTACK_DAMAGE, 6.0, -105.0F, -245.0F, true));
        connect("str_root", "str_atk_1");
        connect("str_atk_1", "str_atk_2");
        connect("str_atk_2", "str_atk_notable");

        // STR Sub-path B: Crit Damage (Right-up)
        addNode(new PassiveNode("str_crit_1", "Lethal Edge", SkillTreeBranch.STR, SkillTreeStatType.CRIT_DAMAGE, 0.12, 45.0F, -120.0F, false));
        addNode(new PassiveNode("str_crit_2", "Heartseeker", SkillTreeBranch.STR, SkillTreeStatType.CRIT_DAMAGE, 0.18, 75.0F, -180.0F, false));
        addNode(new PassiveNode("str_crit_notable", "Devastation", SkillTreeBranch.STR, SkillTreeStatType.CRIT_DAMAGE, 0.35, 105.0F, -245.0F, true));
        connect("str_root", "str_crit_1");
        connect("str_crit_1", "str_crit_2");
        connect("str_crit_2", "str_crit_notable");

        // ================= VIT BRANCH (Bottom-Left, 150 deg) =================
        addNode(new PassiveNode("vit_root", "Iron Body", SkillTreeBranch.VIT, SkillTreeStatType.MAX_HEALTH, 4.0, -56.0F, 32.0F, false));
        connect(START_NODE_ID, "vit_root");

        // VIT Sub-path A: Health (Outer-Left)
        addNode(new PassiveNode("vit_hp_1", "Vitality", SkillTreeBranch.VIT, SkillTreeStatType.MAX_HEALTH, 6.0, -120.0F, 35.0F, false));
        addNode(new PassiveNode("vit_hp_2", "Bloodline", SkillTreeBranch.VIT, SkillTreeStatType.MAX_HEALTH, 8.0, -185.0F, 45.0F, false));
        addNode(new PassiveNode("vit_hp_notable", "Juggernaut", SkillTreeBranch.VIT, SkillTreeStatType.MAX_HEALTH, 16.0, -250.0F, 60.0F, true));
        connect("vit_root", "vit_hp_1");
        connect("vit_hp_1", "vit_hp_2");
        connect("vit_hp_2", "vit_hp_notable");

        // VIT Sub-path B: Armor (Down-Left)
        addNode(new PassiveNode("vit_arm_1", "Stone Skin", SkillTreeBranch.VIT, SkillTreeStatType.ARMOR, 2.0, -90.0F, 95.0F, false));
        addNode(new PassiveNode("vit_arm_2", "Steel Plating", SkillTreeBranch.VIT, SkillTreeStatType.ARMOR, 3.0, -135.0F, 150.0F, false));
        addNode(new PassiveNode("vit_arm_notable", "Unbreakable", SkillTreeBranch.VIT, SkillTreeStatType.ARMOR, 6.0, -180.0F, 210.0F, true));
        connect("vit_root", "vit_arm_1");
        connect("vit_arm_1", "vit_arm_2");
        connect("vit_arm_2", "vit_arm_notable");

        // ================= DEX BRANCH (Bottom-Right, 30 deg) =================
        addNode(new PassiveNode("dex_root", "Nimble Reflex", SkillTreeBranch.DEX, SkillTreeStatType.ATTACK_SPEED, 0.08, 56.0F, 32.0F, false));
        connect(START_NODE_ID, "dex_root");

        // DEX Sub-path A: Crit Rate (Outer-Right)
        addNode(new PassiveNode("dex_cr_1", "Precision", SkillTreeBranch.DEX, SkillTreeStatType.CRIT_RATE, 0.04, 120.0F, 35.0F, false));
        addNode(new PassiveNode("dex_cr_2", "Keen Eye", SkillTreeBranch.DEX, SkillTreeStatType.CRIT_RATE, 0.06, 185.0F, 45.0F, false));
        addNode(new PassiveNode("dex_cr_notable", "Deadeye", SkillTreeBranch.DEX, SkillTreeStatType.CRIT_RATE, 0.12, 250.0F, 60.0F, true));
        connect("dex_root", "dex_cr_1");
        connect("dex_cr_1", "dex_cr_2");
        connect("dex_cr_2", "dex_cr_notable");

        // DEX Sub-path B: Attack Speed (Down-Right)
        addNode(new PassiveNode("dex_spd_1", "Swift Strikes", SkillTreeBranch.DEX, SkillTreeStatType.ATTACK_SPEED, 0.10, 90.0F, 95.0F, false));
        addNode(new PassiveNode("dex_spd_2", "Flurry", SkillTreeBranch.DEX, SkillTreeStatType.ATTACK_SPEED, 0.15, 135.0F, 150.0F, false));
        addNode(new PassiveNode("dex_spd_notable", "Phantom Tempo", SkillTreeBranch.DEX, SkillTreeStatType.ATTACK_SPEED, 0.30, 180.0F, 210.0F, true));
        connect("dex_root", "dex_spd_1");
        connect("dex_spd_1", "dex_spd_2");
        connect("dex_spd_2", "dex_spd_notable");
    }

    private PassiveSkillTree() {
    }

    private static void addNode(PassiveNode node) {
        NODES.put(node.getId(), node);
    }

    private static void connect(String idA, String idB) {
        PassiveNode a = NODES.get(idA);
        PassiveNode b = NODES.get(idB);
        if (a != null && b != null) {
            a.addNeighbor(idB);
            b.addNeighbor(idA);
        }
    }

    public static PassiveNode getNode(String id) {
        return NODES.get(id);
    }

    public static Collection<PassiveNode> getAllNodes() {
        return Collections.unmodifiableCollection(NODES.values());
    }
}
