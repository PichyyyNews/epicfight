package yesman.epicfight.world.skilltree;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import yesman.epicfight.main.EpicFightMod;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PassiveSkillTree {
    public static final String START_NODE_ID = "core_start";
    private static final Map<String, PassiveNode> NODES = new LinkedHashMap<>();

    static {
        loadFromJson();
    }

    private PassiveSkillTree() {
    }

    private static void loadFromJson() {
        try (InputStream is = PassiveSkillTree.class.getResourceAsStream("/assets/epicfight/skilltree/layout.json")) {
            if (is == null) {
                EpicFightMod.LOGGER.error("Missing skilltree layout.json resource!");
                addNode(new PassiveNode(START_NODE_ID, "Origin Core", SkillTreeBranch.CORE, SkillTreeStatType.NONE, 0.0, 0.0F, 0.0F, PassiveNode.Tier.LARGE, null));
                return;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray nodesArr = root.getAsJsonArray("nodes");
            for (JsonElement el : nodesArr) {
                JsonObject obj = el.getAsJsonObject();
                String id = obj.get("id").getAsString();
                String name = obj.get("name").getAsString();
                SkillTreeBranch branch = parseBranch(obj.get("branch").getAsString());
                SkillTreeStatType stat = parseStat(obj.get("stat").getAsString());
                double amt = obj.get("amt").getAsDouble();
                float x = obj.get("x").getAsFloat();
                float y = obj.get("y").getAsFloat();
                PassiveNode.Tier tier = switch (obj.get("tier").getAsInt()) {
                    case 2 -> PassiveNode.Tier.LARGE;
                    case 1 -> PassiveNode.Tier.MEDIUM;
                    default -> PassiveNode.Tier.SMALL;
                };
                ResourceLocation icon = obj.has("icon") && !obj.get("icon").isJsonNull()
                        ? EpicFightMod.identifier(obj.get("icon").getAsString())
                        : null;
                addNode(new PassiveNode(id, name, branch, stat, amt, x, y, tier, icon));
            }

            JsonArray edgesArr = root.getAsJsonArray("edges");
            for (JsonElement el : edgesArr) {
                JsonObject obj = el.getAsJsonObject();
                connect(obj.get("a").getAsString(), obj.get("b").getAsString());
            }
        } catch (Exception e) {
            EpicFightMod.LOGGER.error("Failed to load PassiveSkillTree layout.json", e);
        }
    }

    private static SkillTreeBranch parseBranch(String s) {
        try {
            return SkillTreeBranch.valueOf(s);
        } catch (IllegalArgumentException e) {
            return SkillTreeBranch.CORE;
        }
    }

    private static SkillTreeStatType parseStat(String s) {
        try {
            return SkillTreeStatType.valueOf(s);
        } catch (IllegalArgumentException e) {
            return SkillTreeStatType.NONE;
        }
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
