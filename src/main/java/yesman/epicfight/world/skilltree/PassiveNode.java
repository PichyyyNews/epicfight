package yesman.epicfight.world.skilltree;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PassiveNode {
    public enum Tier {
        SMALL(10),
        MEDIUM(15),
        LARGE(21);

        private final int halfSize;

        Tier(int halfSize) {
            this.halfSize = halfSize;
        }

        public int getHalfSize() {
            return this.halfSize;
        }
    }

    private final String id;
    private final String name;
    private final SkillTreeBranch branch;
    private final SkillTreeStatType statType;
    private final double amount;
    private final float x;
    private final float y;
    private final Tier tier;
    @Nullable
    private final ResourceLocation icon;
    private final List<String> neighbors = new ArrayList<>();

    public PassiveNode(String id, String name, SkillTreeBranch branch, SkillTreeStatType statType, double amount, float x, float y, boolean notable) {
        this(id, name, branch, statType, amount, x, y, notable ? Tier.LARGE : Tier.MEDIUM, null);
    }

    public PassiveNode(String id, String name, SkillTreeBranch branch, SkillTreeStatType statType, double amount, float x, float y, Tier tier, @Nullable ResourceLocation icon) {
        this.id = id;
        this.name = name;
        this.branch = branch;
        this.statType = statType;
        this.amount = amount;
        this.x = x;
        this.y = y;
        this.tier = tier != null ? tier : Tier.SMALL;
        this.icon = icon;
    }

    public void addNeighbor(String neighborId) {
        if (!this.neighbors.contains(neighborId)) {
            this.neighbors.add(neighborId);
        }
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public SkillTreeBranch getBranch() {
        return this.branch;
    }

    public SkillTreeStatType getStatType() {
        return this.statType;
    }

    public double getAmount() {
        return this.amount;
    }

    public float getX() {
        return this.x;
    }

    public float getY() {
        return this.y;
    }

    public Tier getTier() {
        return this.tier;
    }

    public boolean isNotable() {
        return this.tier == Tier.LARGE;
    }

    @Nullable
    public ResourceLocation getIcon() {
        return this.icon;
    }

    public List<String> getNeighbors() {
        return Collections.unmodifiableList(this.neighbors);
    }
}
