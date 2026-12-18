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
    public static final float GRID_STEP = 68.0F;
    private static final Map<String, PassiveNode> NODES = new LinkedHashMap<>();

    // 63-node symmetric multi-loop circuit template: { forward, side, tier (0=SMALL, 1=MEDIUM, 2=LARGE), icon1..50 }
    // Strict |side| < forward ensures all 4 quadrants never overlap.
    // Side < 0 faces the counter-clockwise neighbor branch; side > 0 faces the clockwise neighbor branch.
    private static final int[][] BRANCH_NODES = {
            { 2, 0, 0, 1 },    // 01
            { 3, 0, 0, 1 },    // 02
            { 4, 0, 1, 2 },    // 03
            { 6, 0, 0, 1 },    // 04
            { 7, 0, 2, 3 },    // 05 Heart Keystone
            { 9, 0, 0, 1 },    // 06
            { 10, 0, 1, 4 },   // 07
            { 12, 0, 0, 1 },   // 08
            { 14, 0, 2, 5 },   // 09 Apex Keystone
            { 3, -1, 0, 48 },  // 10
            { 4, -2, 1, 6 },   // 11 INNER BRIDGE A
            { 5, -1, 1, 7 },   // 12
            { 5, -3, 0, 48 },  // 13
            { 6, -2, 0, 48 },  // 14
            { 4, -3, 1, 17 },  // 15
            { 6, -4, 1, 8 },   // 16
            { 7, -3, 0, 48 },  // 17
            { 8, -1, 0, 48 },  // 18
            { 8, -2, 1, 9 },   // 19
            { 8, -4, 2, 32 },  // 20 MID BRIDGE KEYSTONE A
            { 9, -2, 0, 48 },  // 21
            { 9, -3, 1, 10 },  // 22
            { 10, -4, 0, 48 }, // 23
            { 7, -5, 0, 48 },  // 24
            { 10, -1, 0, 48 }, // 25
            { 10, -2, 1, 11 }, // 26
            { 11, -3, 0, 48 }, // 27
            { 11, -5, 1, 12 }, // 28
            { 12, -1, 1, 13 }, // 29
            { 12, -2, 0, 48 }, // 30
            { 12, -4, 1, 14 }, // 31
            { 13, -1, 0, 48 }, // 32
            { 13, -3, 1, 15 }, // 33
            { 13, -5, 2, 33 }, // 34 OUTER BRIDGE KEYSTONE A
            { 14, -2, 1, 16 }, // 35
            { 11, -1, 0, 48 }, // 36
            { 3, 1, 0, 49 },   // 37
            { 4, 2, 1, 19 },   // 38 INNER BRIDGE B
            { 5, 1, 1, 20 },   // 39
            { 5, 3, 0, 49 },   // 40
            { 6, 2, 0, 49 },   // 41
            { 4, 3, 1, 30 },   // 42
            { 6, 4, 1, 21 },   // 43
            { 7, 3, 0, 49 },   // 44
            { 8, 1, 0, 49 },   // 45
            { 8, 2, 1, 22 },   // 46
            { 8, 4, 2, 34 },   // 47 MID BRIDGE KEYSTONE B
            { 9, 2, 0, 49 },   // 48
            { 9, 3, 1, 23 },   // 49
            { 10, 4, 0, 49 },  // 50
            { 7, 5, 0, 49 },   // 51
            { 10, 1, 0, 49 },  // 52
            { 10, 2, 1, 24 },  // 53
            { 11, 3, 0, 49 },  // 54
            { 11, 5, 1, 25 },  // 55
            { 12, 1, 1, 26 },  // 56
            { 12, 2, 0, 49 },  // 57
            { 12, 4, 1, 27 },  // 58
            { 13, 1, 0, 49 },  // 59
            { 13, 3, 1, 28 },  // 60
            { 13, 5, 2, 35 },  // 61 OUTER BRIDGE KEYSTONE B
            { 14, 2, 1, 29 },  // 62
            { 11, 1, 0, 49 }   // 63
    };

    private static final int[][] BRANCH_EDGES = {
            {1,2}, {2,3}, {3,4}, {4,5}, {5,6}, {6,7}, {7,8}, {8,9},
            {2,10}, {10,11}, {3,12}, {11,12}, {11,13}, {12,14}, {13,14}, {14,5},
            {11,15}, {15,13}, {13,16}, {14,17}, {16,17}, {16,20}, {17,19}, {5,18},
            {18,19}, {19,21}, {19,22}, {20,22}, {21,7}, {20,23}, {16,24}, {24,20},
            {7,25}, {21,26}, {25,26}, {25,36}, {36,29}, {26,27}, {22,27}, {23,28},
            {23,31}, {27,30}, {27,31}, {28,34}, {31,33}, {33,34}, {29,30}, {29,32},
            {32,9}, {30,35}, {33,35}, {35,9}, {2,37}, {37,38}, {3,39}, {38,39},
            {38,40}, {39,41}, {40,41}, {41,5}, {38,42}, {42,40}, {40,43}, {41,44},
            {43,44}, {43,47}, {44,46}, {5,45}, {45,46}, {46,48}, {46,49}, {47,49},
            {48,7}, {47,50}, {43,51}, {51,47}, {7,52}, {48,53}, {52,53}, {52,63},
            {63,56}, {53,54}, {49,54}, {50,55}, {50,58}, {54,57}, {54,58}, {55,61},
            {58,60}, {60,61}, {56,57}, {56,59}, {59,9}, {57,62}, {60,62}, {62,9}
    };

    static {
        // Center Origin Hub
        addNode(new PassiveNode(START_NODE_ID, "Origin Core", SkillTreeBranch.CORE, SkillTreeStatType.NONE, 0.0, 0.0F, 0.0F, PassiveNode.Tier.LARGE, null));

        // 4 Directional Branches (63 nodes each = 252 + Core = 253 nodes!)
        // Sub-themes aligned directly toward the adjacent branch:
        //   STR (Up):    side<0 (near INT)=Crit Damage,  side>0 (near AGI)=Attack Damage
        //   VIT (Down):  side<0 (near INT)=Armor,        side>0 (near AGI)=Max Health
        //   AGI (Right): side<0 (near STR)=Crit Rate,    side>0 (near VIT)=Attack Speed
        //   INT (Left):  side<0 (near STR)=Spell Power,  side>0 (near VIT)=Mana & Cooldown
        buildBranch(SkillTreeBranch.STR, "str", 0, -1, 1, 0);
        buildBranch(SkillTreeBranch.VIT, "vit", 0, 1, 1, 0);
        buildBranch(SkillTreeBranch.AGI, "agi", 1, 0, 0, 1);
        buildBranch(SkillTreeBranch.INT, "int", -1, 0, 0, 1);

        // 3 Concentric Cross-Branch Hybrid Highway Rings with zigzagging SMALL stepping-stone nodes (0 collisions!)
        // Total bridge nodes = (1 + 3 + 6) * 4 = 40 -> 293 nodes total!
        int[][] innerQ = { { 3, 3 } };
        int[][] midQ   = { { 6, 8 }, { 6, 6 }, { 8, 6 } };
        int[][] outerQ = { { 7, 12 }, { 8, 11 }, { 9, 10 }, { 10, 9 }, { 11, 8 }, { 12, 7 } };

        // STR (+x, -y) <-> AGI
        addZigzagBridge("str_38", "agi_11", innerQ, +1, -1, false, SkillTreeBranch.STR, "str_49", SkillTreeBranch.AGI, "agi_48", "str_agi_in");
        addZigzagBridge("str_47", "agi_20", midQ,   +1, -1, false, SkillTreeBranch.STR, "str_49", SkillTreeBranch.AGI, "agi_48", "str_agi_mid");
        addZigzagBridge("str_61", "agi_34", outerQ, +1, -1, false, SkillTreeBranch.STR, "str_49", SkillTreeBranch.AGI, "agi_48", "str_agi_out");

        // AGI (+x, +y) <-> VIT (note: traverse from high-|y| VIT -> high-|x| AGI by swapping x/y)
        addZigzagBridge("vit_38", "agi_38", innerQ, +1, +1, false, SkillTreeBranch.VIT, "vit_49", SkillTreeBranch.AGI, "agi_49", "vit_agi_in");
        addZigzagBridge("vit_47", "agi_47", midQ,   +1, +1, false, SkillTreeBranch.VIT, "vit_49", SkillTreeBranch.AGI, "agi_49", "vit_agi_mid");
        addZigzagBridge("vit_61", "agi_61", outerQ, +1, +1, false, SkillTreeBranch.VIT, "vit_49", SkillTreeBranch.AGI, "agi_49", "vit_agi_out");

        // VIT (-x, +y) <-> INT
        addZigzagBridge("vit_11", "int_38", innerQ, -1, +1, false, SkillTreeBranch.VIT, "vit_48", SkillTreeBranch.INT, "int_49", "vit_int_in");
        addZigzagBridge("vit_20", "int_47", midQ,   -1, +1, false, SkillTreeBranch.VIT, "vit_48", SkillTreeBranch.INT, "int_49", "vit_int_mid");
        addZigzagBridge("vit_34", "int_61", outerQ, -1, +1, false, SkillTreeBranch.VIT, "vit_48", SkillTreeBranch.INT, "int_49", "vit_int_out");

        // INT (-x, -y) <-> STR
        addZigzagBridge("str_11", "int_11", innerQ, -1, -1, false, SkillTreeBranch.STR, "str_48", SkillTreeBranch.INT, "int_48", "str_int_in");
        addZigzagBridge("str_20", "int_20", midQ,   -1, -1, false, SkillTreeBranch.STR, "str_48", SkillTreeBranch.INT, "int_48", "str_int_mid");
        addZigzagBridge("str_34", "int_34", outerQ, -1, -1, false, SkillTreeBranch.STR, "str_48", SkillTreeBranch.INT, "int_48", "str_int_out");
    }

    private static void addZigzagBridge(
            String idA, String idB, int[][] qPoints, int sx, int sy, boolean swapXY,
            SkillTreeBranch branchA, String iconA, SkillTreeBranch branchB, String iconB, String prefix
    ) {
        String prevId = idA;
        int n = qPoints.length;
        for (int i = 0; i < n; i++) {
            int px = swapXY ? qPoints[i][1] : qPoints[i][0];
            int py = swapXY ? qPoints[i][0] : qPoints[i][1];
            float wx = px * sx * GRID_STEP;
            float wy = py * sy * GRID_STEP;
            boolean firstHalf = i < (n + 1) / 2;
            SkillTreeBranch br = firstHalf ? branchA : branchB;
            String iconFile = firstHalf ? iconA : iconB;
            String folder = iconFile.substring(0, 3);
            ResourceLocation icon = EpicFightMod.identifier("textures/gui/skilltree/" + folder + "/" + iconFile + ".png");

            String nodeId = "br_" + prefix + "_" + (i + 1);
            String label = branchA.getDisplayName() + "–" + branchB.getDisplayName() + " Link " + (i + 1);
            SkillTreeStatType stat = pickStatType(br, firstHalf ? (sx < 0 ? -1 : 1) : (sy < 0 ? -1 : 1));
            double amt = pickStatAmount(stat, PassiveNode.Tier.SMALL);

            addNode(new PassiveNode(nodeId, label, br, stat, amt, wx, wy, PassiveNode.Tier.SMALL, icon));
            connect(prevId, nodeId);
            prevId = nodeId;
        }
        connect(prevId, idB);
    }

    private PassiveSkillTree() {
    }

    private static void buildBranch(SkillTreeBranch branch, String prefix, int fwdX, int fwdY, int sideX, int sideY) {
        String[] ids = new String[BRANCH_NODES.length];
        for (int i = 0; i < BRANCH_NODES.length; i++) {
            int num = i + 1;
            int f = BRANCH_NODES[i][0];
            int s = BRANCH_NODES[i][1];
            PassiveNode.Tier tier = switch (BRANCH_NODES[i][2]) {
                case 2 -> PassiveNode.Tier.LARGE;
                case 1 -> PassiveNode.Tier.MEDIUM;
                default -> PassiveNode.Tier.SMALL;
            };
            int iconIdx = BRANCH_NODES[i][3];

            float x = (f * fwdX + s * sideX) * GRID_STEP;
            float y = (f * fwdY + s * sideY) * GRID_STEP;
            String id = String.format(Locale.ROOT, "%s_%02d", prefix, num);
            String tierTag = tier == PassiveNode.Tier.LARGE ? "Keystone " : (tier == PassiveNode.Tier.MEDIUM ? "" : "Minor ");
            String name = tierTag + branch.getDisplayName() + " " + String.format(Locale.ROOT, "#%02d", num);
            ids[i] = id;

            SkillTreeStatType stat = pickStatType(branch, s);
            double amount = pickStatAmount(stat, tier);
            ResourceLocation icon = EpicFightMod.identifier(String.format(Locale.ROOT, "textures/gui/skilltree/%s/%s_%02d.png", prefix, prefix, iconIdx));

            addNode(new PassiveNode(id, name, branch, stat, amount, x, y, tier, icon));
        }

        // Connect Origin -> entry node #1
        connect(START_NODE_ID, ids[0]);

        // Connect all multi-way intra-branch edges
        for (int[] e : BRANCH_EDGES) {
            connect(ids[e[0] - 1], ids[e[1] - 1]);
        }
    }

    private static SkillTreeStatType pickStatType(SkillTreeBranch branch, int side) {
        return switch (branch) {
            case STR -> side < 0 ? SkillTreeStatType.CRIT_DAMAGE : SkillTreeStatType.ATTACK_DAMAGE;
            case VIT -> side < 0 ? SkillTreeStatType.ARMOR : SkillTreeStatType.MAX_HEALTH;
            case AGI -> side < 0 ? SkillTreeStatType.CRIT_RATE : SkillTreeStatType.ATTACK_SPEED;
            case INT -> side < 0 ? SkillTreeStatType.SPELL_POWER : SkillTreeStatType.MANA_COOLDOWN;
            default -> SkillTreeStatType.NONE;
        };
    }

    private static double pickStatAmount(SkillTreeStatType stat, PassiveNode.Tier tier) {
        double mult = switch (tier) {
            case LARGE -> 4.0;
            case MEDIUM -> 2.0;
            default -> 1.0;
        };
        return switch (stat) {
            case ATTACK_DAMAGE -> 0.5 * mult;
            case CRIT_DAMAGE -> 0.04 * mult;
            case MAX_HEALTH -> 2.0 * mult;
            case ARMOR -> 1.0 * mult;
            case ATTACK_SPEED -> 0.03 * mult;
            case CRIT_RATE -> 0.015 * mult;
            case SPELL_POWER -> 0.04 * mult;
            case MANA_COOLDOWN -> 0.02 * mult;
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
