package yesman.epicfight.world.skilltree;

import net.minecraft.resources.ResourceLocation;
import yesman.epicfight.main.EpicFightMod;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class PassiveSkillTree {
    public static final String START_NODE_ID = "core_start";
    public static final float GRID_STEP = 76.0F;
    private static final Map<String, PassiveNode> NODES = new LinkedHashMap<>();

    // Guaranteed 50-node symmetric orthogonal (90-degree) circuit template in (forward, side, parent1Based, notable).
    // Strict |side| < forward ensures all 4 directional cones (STR up, VIT down, AGI right, INT left) never overlap,
    // and every edge shares either forward or side (zero diagonals, zero edge crossings).
    private static final int[][] BRANCH_TEMPLATE = {
            { 2, 0, 0, 0 },   // 01
            { 3, 0, 1, 0 },   // 02
            { 4, 0, 2, 0 },   // 03
            { 5, 0, 3, 0 },   // 04
            { 6, 0, 4, 1 },   // 05
            { 7, 0, 5, 0 },   // 06
            { 8, 0, 6, 0 },   // 07
            { 9, 0, 7, 0 },   // 08
            { 10, 0, 8, 0 },  // 09
            { 11, 0, 9, 1 },  // 10
            { 3, -1, 2, 0 },  // 11
            { 4, -1, 11, 0 }, // 12
            { 5, -1, 12, 1 }, // 13
            { 3, 1, 2, 0 },   // 14
            { 4, 1, 14, 0 },  // 15
            { 5, 1, 15, 1 },  // 16
            { 5, -2, 13, 0 }, // 17
            { 5, -3, 17, 1 }, // 18
            { 6, -2, 17, 0 }, // 19
            { 7, -2, 19, 0 }, // 20
            { 8, -2, 20, 1 }, // 21
            { 5, 2, 16, 0 },  // 22
            { 5, 3, 22, 1 },  // 23
            { 6, 2, 22, 0 },  // 24
            { 7, 2, 24, 0 },  // 25
            { 8, 2, 25, 1 },  // 26
            { 7, -1, 6, 0 },  // 27
            { 8, -1, 27, 0 }, // 28
            { 9, -1, 28, 1 }, // 29
            { 7, 1, 6, 0 },   // 30
            { 8, 1, 30, 0 },  // 31
            { 9, 1, 31, 1 },  // 32
            { 8, -3, 21, 0 }, // 33
            { 8, -4, 33, 0 }, // 34
            { 9, -4, 34, 1 }, // 35
            { 9, -3, 33, 0 }, // 36
            { 10, -3, 36, 1 },// 37
            { 8, 3, 26, 0 },  // 38
            { 8, 4, 38, 0 },  // 39
            { 9, 4, 39, 1 },  // 40
            { 9, 3, 38, 0 },  // 41
            { 10, 3, 41, 1 }, // 42
            { 10, -1, 9, 0 }, // 43
            { 10, -2, 43, 0 },// 44
            { 11, -2, 44, 1 },// 45
            { 10, 1, 9, 0 },  // 46
            { 10, 2, 46, 0 }, // 47
            { 11, 2, 47, 1 }, // 48
            { 12, -2, 45, 1 },// 49
            { 12, 2, 48, 1 }  // 50
    };

    static {
        // Center Origin Hub
        addNode(new PassiveNode(START_NODE_ID, "Origin Core", SkillTreeBranch.CORE, SkillTreeStatType.NONE, 0.0, 0.0F, 0.0F, true));

        // 4 Orthogonal Branches — 50 icons each = 200 nodes (+ Core)
        buildBranch(SkillTreeBranch.STR, "str", 0, -1, 1, 0);  // UP (Red)
        buildBranch(SkillTreeBranch.VIT, "vit", 0, 1, -1, 0);  // DOWN (Green)
        buildBranch(SkillTreeBranch.AGI, "agi", 1, 0, 0, 1);   // RIGHT (Yellow)
        buildBranch(SkillTreeBranch.INT, "int", -1, 0, 0, -1); // LEFT (Blue)

        // 8 Cross-Branch Hybrid Highways (strictly 90-degree L-bends around the outer corners, zero crossings!)
        // Inner ring: connects adjacent mid-tier keystones
        connect("str_23", "agi_18"); // (+3,-5) <-> (+5,-3)
        connect("agi_23", "vit_18"); // (+5,+3) <-> (+3,+5)
        connect("vit_23", "int_18"); // (-3,+5) <-> (-5,+3)
        connect("int_23", "str_18"); // (-5,-3) <-> (-3,-5)
        // Outer ring: connects adjacent deep keystones
        connect("str_40", "agi_35"); // (+4,-9) <-> (+9,-4)
        connect("agi_40", "vit_35"); // (+9,+4) <-> (+4,+9)
        connect("vit_40", "int_35"); // (-4,+9) <-> (-9,+4)
        connect("int_40", "str_35"); // (-9,-4) <-> (-4,-9)
    }

    private PassiveSkillTree() {
    }

    private static void buildBranch(SkillTreeBranch branch, String prefix, int fwdX, int fwdY, int sideX, int sideY) {
        String[] ids = new String[BRANCH_TEMPLATE.length];
        for (int i = 0; i < BRANCH_TEMPLATE.length; i++) {
            int num = i + 1;
            int f = BRANCH_TEMPLATE[i][0];
            int s = BRANCH_TEMPLATE[i][1];
            int parent = BRANCH_TEMPLATE[i][2];
            boolean notable = BRANCH_TEMPLATE[i][3] == 1;

            float x = (f * fwdX + s * sideX) * GRID_STEP;
            float y = (f * fwdY + s * sideY) * GRID_STEP;
            String id = String.format(Locale.ROOT, "%s_%02d", prefix, num);
            String name = branch.getDisplayName() + " " + String.format(Locale.ROOT, "#%02d", num);
            ids[i] = id;

            SkillTreeStatType stat = pickStatType(branch, s, notable);
            double amount = pickStatAmount(stat, notable);
            ResourceLocation icon = EpicFightMod.identifier(String.format(Locale.ROOT, "textures/gui/skilltree/%s/%s_%02d.png", prefix, prefix, num));

            addNode(new PassiveNode(id, name, branch, stat, amount, x, y, notable, icon));
            if (parent == 0) {
                connect(START_NODE_ID, id);
            } else {
                connect(ids[parent - 1], id);
            }
        }
    }

    private static SkillTreeStatType pickStatType(SkillTreeBranch branch, int side, boolean notable) {
        return switch (branch) {
            case STR -> side <= 0 ? SkillTreeStatType.ATTACK_DAMAGE : SkillTreeStatType.CRIT_DAMAGE;
            case VIT -> side <= 0 ? SkillTreeStatType.MAX_HEALTH : SkillTreeStatType.ARMOR;
            case AGI -> side <= 0 ? SkillTreeStatType.ATTACK_SPEED : SkillTreeStatType.CRIT_RATE;
            case INT -> SkillTreeStatType.INT_PLACEHOLDER;
            default -> SkillTreeStatType.NONE;
        };
    }

    private static double pickStatAmount(SkillTreeStatType stat, boolean notable) {
        return switch (stat) {
            case ATTACK_DAMAGE -> notable ? 4.0 : 1.0;
            case CRIT_DAMAGE -> notable ? 0.20 : 0.06;
            case MAX_HEALTH -> notable ? 10.0 : 3.0;
            case ARMOR -> notable ? 4.0 : 1.0;
            case ATTACK_SPEED -> notable ? 0.16 : 0.05;
            case CRIT_RATE -> notable ? 0.08 : 0.02;
            case INT_PLACEHOLDER -> notable ? 5.0 : 1.0;
            default -> 0.0;
        };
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
