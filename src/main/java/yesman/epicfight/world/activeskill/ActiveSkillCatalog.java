package yesman.epicfight.world.activeskill;

import net.minecraft.resources.ResourceLocation;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.main.EpicFightMod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Catalog of all 34 active press-to-use skills ordered by Tier (Common -> Rare -> Epic -> Legendary).
 * Features distinct unlock point costs (1 / 2 / 3 / 4 pts), varied Mana & Cooldown values,
 * and multi-stage combo chains matching Epic Fight's authentic follow-up animations.
 */
public final class ActiveSkillCatalog {
    public enum Tier {
        COMMON("Common", 0xFF9EA6B2, 1),
        RARE("Rare", 0xFF4DABF7, 2),
        EPIC("Epic", 0xFFC77DFF, 3),
        LEGENDARY("Legendary", 0xFFFFB703, 4);

        private final String displayName;
        private final int color;
        private final int pointCost;

        Tier(String displayName, int color, int pointCost) {
            this.displayName = displayName;
            this.color = color;
            this.pointCost = pointCost;
        }

        public String getDisplayName() {
            return this.displayName;
        }

        public int getColor() {
            return this.color;
        }

        public int getPointCost() {
            return this.pointCost;
        }
    }

    public record Entry(
            String id,
            String displayName,
            Tier tier,
            int manaCost,
            int cooldownTicks,
            int maxCharges,
            ResourceLocation icon,
            List<Supplier<AnimationAccessor<? extends StaticAnimation>>> chain
    ) {
        public int pointCost() {
            return this.tier.getPointCost();
        }

        public float cooldownSeconds() {
            return this.cooldownTicks / 20.0F;
        }

        public int fullLockoutTicks() {
            return this.cooldownTicks * Math.max(1, this.maxCharges);
        }

        public float fullLockoutSeconds() {
            return this.fullLockoutTicks() / 20.0F;
        }

        public Supplier<AnimationAccessor<? extends StaticAnimation>> firstAnim() {
            return this.chain.get(0);
        }
    }

    public static final String[] SLOT_KEYS = { "Q", "E", "R", "T", "G" };
    public static final int SLOT_COUNT = 5;

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    static {
        // ==================== COMMON (Tier 1 — 1 pt) ====================
        regCharged("step", "Step", Tier.COMMON, 8, 30, 3, () -> Animations.BIPED_STEP_FORWARD);
        regCharged("roll", "Roll", Tier.COMMON, 10, 30, 3, () -> Animations.BIPED_ROLL_FORWARD);
        reg("fist_dash", "Fist Dash", Tier.COMMON, 12, 50, () -> Animations.FIST_DASH);
        reg("tool_dash", "Tool Dash", Tier.COMMON, 12, 56, () -> Animations.TOOL_DASH);
        reg("dagger_dash", "Dagger Dash", Tier.COMMON, 14, 54, () -> Animations.DAGGER_DASH);
        reg("sword_dash", "Sword Dash", Tier.COMMON, 15, 62, () -> Animations.SWORD_DASH);
        reg("axe_dash", "Axe Dash", Tier.COMMON, 16, 70, () -> Animations.AXE_DASH);
        reg("spear_dash", "Spear Dash", Tier.COMMON, 15, 66, () -> Animations.SPEAR_DASH);
        reg("ma_evasion", "Evasion", Tier.COMMON, 12, 120, () -> Animations.BIPED_STEP_BACKWARD);
        regChain("ma_double_strike", "Double Strike", Tier.COMMON, 16, 90,
                List.of(() -> Animations.FIST_AUTO1, () -> Animations.FIST_AUTO2));
        regChain("ac_sacred_combo", "Sacred Combo", Tier.COMMON, 16, 100,
                List.of(() -> Animations.SWORD_AUTO1, () -> Animations.SWORD_AUTO2, () -> Animations.SWORD_AUTO3));
        reg("bv_bloodbending", "Bloodbending", Tier.COMMON, 14, 100, () -> Animations.BIPED_STEP_FORWARD);

        // ==================== RARE (Tier 2 — 2 pts) ====================
        reg("dagger_dual_dash", "Dual Dagger Dash", Tier.RARE, 18, 72, () -> Animations.DAGGER_DUAL_DASH);
        reg("sword_dual_dash", "Dual Sword Dash", Tier.RARE, 20, 80, () -> Animations.SWORD_DUAL_DASH);
        reg("longsword_dash", "Longsword Dash", Tier.RARE, 20, 84, () -> Animations.LONGSWORD_DASH);
        reg("tachi_dash", "Tachi Dash", Tier.RARE, 20, 82, () -> Animations.TACHI_DASH);
        reg("uchigatana_dash", "Uchigatana Dash", Tier.RARE, 22, 86, () -> Animations.UCHIGATANA_DASH);
        reg("uchigatana_sheathing_dash", "Iai Dash", Tier.RARE, 24, 96, () -> Animations.UCHIGATANA_SHEATHING_DASH);
        reg("battojutsu_dash", "Battojutsu Dash", Tier.RARE, 24, 100, () -> Animations.BATTOJUTSU_DASH);
        reg("greatsword_dash", "Greatsword Slam", Tier.RARE, 25, 110, () -> Animations.GREATSWORD_DASH);
        reg("sharp_stab", "Sharp Stab", Tier.RARE, 18, 90, () -> Animations.SHARP_STAB);
        reg("relentless_combo", "Relentless Combo", Tier.RARE, 22, 116, () -> Animations.RELENTLESS_COMBO);
        reg("phantom_ascent", "Phantom Ascent", Tier.RARE, 20, 100, () -> Animations.BIPED_PHANTOM_ASCENT_FORWARD);
        reg("demolition_leap", "Demolition Leap", Tier.RARE, 24, 120, () -> Animations.BIPED_DEMOLITION_LEAP);
        reg("ma_agile_strike", "Agile Strike", Tier.RARE, 20, 120, () -> Animations.FIST_DASH);
        reg("ma_uppercut", "Uppercut", Tier.RARE, 22, 140, () -> Animations.FIST_AIR_SLASH);
        reg("ac_divine_revelation", "Divine Revelation", Tier.RARE, 22, 140, () -> Animations.SPEAR_ONEHAND_AUTO);
        reg("ac_orbs_of_benediction", "Orbs of Benediction", Tier.RARE, 24, 180, () -> Animations.BIPED_STEP_FORWARD);
        reg("bv_blades", "Bloodborne Blades", Tier.RARE, 20, 110, () -> Animations.DAGGER_DUAL_DASH);
        reg("bv_needles", "Bloodborne Needles", Tier.RARE, 22, 130, () -> Animations.SPEAR_ONEHAND_AUTO);

        // ==================== EPIC (Tier 3 — 3 pts) ====================
        reg("sweeping_edge", "Sweeping Edge", Tier.EPIC, 28, 140, () -> Animations.SWEEPING_EDGE);
        reg("dancing_edge", "Dancing Edge", Tier.EPIC, 30, 150, () -> Animations.DANCING_EDGE);
        reg("heartpiercer", "Heartpiercer", Tier.EPIC, 30, 160, () -> Animations.HEARTPIERCER);
        reg("steel_whirlwind", "Steel Whirlwind", Tier.EPIC, 32, 176, () -> Animations.STEEL_WHIRLWIND);
        reg("battojutsu", "Battojutsu", Tier.EPIC, 32, 180, () -> Animations.BATTOJUTSU);
        // Full authentic multi-stage Epic Fight follow-up combos!
        regChain("grasping_spire", "Grasping Spire", Tier.EPIC, 30, 170,
                List.of(() -> Animations.GRASPING_SPIRAL_FIRST, () -> Animations.GRASPING_SPIRAL_SECOND));
        regChain("eviscerate", "Eviscerate", Tier.EPIC, 32, 184,
                List.of(() -> Animations.EVISCERATE_FIRST, () -> Animations.EVISCERATE_SECOND));
        regChain("rushing_tempo", "Rushing Tempo", Tier.EPIC, 34, 200,
                List.of(() -> Animations.RUSHING_TEMPO1, () -> Animations.RUSHING_TEMPO2, () -> Animations.RUSHING_TEMPO3));
        regChain("liechtenauer", "Liechtenauer", Tier.EPIC, 34, 210,
                List.of(() -> Animations.LONGSWORD_LIECHTENAUER_AUTO1, () -> Animations.LONGSWORD_LIECHTENAUER_AUTO2, () -> Animations.LONGSWORD_LIECHTENAUER_AUTO3));
        regChain("blade_rush", "Blade Rush", Tier.EPIC, 36, 220,
                List.of(() -> Animations.BLADE_RUSH_COMBO1, () -> Animations.BLADE_RUSH_COMBO2, () -> Animations.BLADE_RUSH_COMBO3));
        reg("ma_diving_strike", "Diving Strike", Tier.EPIC, 28, 170, () -> Animations.GREATSWORD_AIR_SLASH);
        reg("ma_deadly_squash", "Deadly Squash", Tier.EPIC, 34, 220, () -> Animations.THE_GUILLOTINE);
        reg("ac_cruciform_judgement", "Cruciform Judgement", Tier.EPIC, 32, 200, () -> Animations.THE_GUILLOTINE);
        reg("ac_bell_of_absolution", "Bell of Absolution", Tier.EPIC, 34, 240, () -> Animations.STEEL_WHIRLWIND);
        reg("bv_grimoire", "Bloodborne Grimoire", Tier.EPIC, 32, 200, () -> Animations.STEEL_WHIRLWIND);
        reg("bv_scythe", "Bloodborne Scythe", Tier.EPIC, 34, 210, () -> Animations.SWEEPING_EDGE);

        // ==================== LEGENDARY (Tier 4 — 4 pts) ====================
        reg("the_guillotine", "The Guillotine", Tier.LEGENDARY, 42, 260, () -> Animations.THE_GUILLOTINE);
        reg("meteor_slam", "Meteor Slam", Tier.LEGENDARY, 44, 280, () -> Animations.METEOR_SLAM);
        reg("tsunami", "Tsunami", Tier.LEGENDARY, 46, 300, () -> Animations.TSUNAMI);
        reg("wrathful_lighting", "Wrathful Lighting", Tier.LEGENDARY, 50, 340, () -> Animations.WRATHFUL_LIGHTING);
        regChain("ma_multi_strike", "Multi Strike", Tier.LEGENDARY, 46, 300,
                List.of(() -> Animations.FIST_AUTO1, () -> Animations.FIST_AUTO2, () -> Animations.FIST_AUTO3));
        reg("ac_sanctuary_beam", "Sanctuary Beam", Tier.LEGENDARY, 44, 280, () -> Animations.WRATHFUL_LIGHTING);
        reg("ac_divine_cathedral", "Divine Cathedral", Tier.LEGENDARY, 52, 360, () -> Animations.TSUNAMI);
        regChain("bv_bloodmoon_combo", "Bloodmoon Combo", Tier.LEGENDARY, 44, 240,
                List.of(() -> Animations.BLADE_RUSH_COMBO1, () -> Animations.BLADE_RUSH_COMBO2, () -> Animations.BLADE_RUSH_COMBO3));
        reg("bv_vampiric_surge", "Vampiric Surge", Tier.LEGENDARY, 50, 340, () -> Animations.THE_GUILLOTINE);
    }

    private ActiveSkillCatalog() {}

    private static void reg(String id, String name, Tier tier, int mana, int cdTicks, Supplier<AnimationAccessor<? extends StaticAnimation>> anim) {
        regChain(id, name, tier, mana, cdTicks, 1, List.of(anim));
    }

    private static void regCharged(String id, String name, Tier tier, int mana, int cdPerChargeTicks, int maxCharges, Supplier<AnimationAccessor<? extends StaticAnimation>> anim) {
        regChain(id, name, tier, mana, cdPerChargeTicks, maxCharges, List.of(anim));
    }

    private static void regChain(String id, String name, Tier tier, int mana, int cdTicks, List<Supplier<AnimationAccessor<? extends StaticAnimation>>> chain) {
        regChain(id, name, tier, mana, cdTicks, 1, chain);
    }

    private static void regChain(String id, String name, Tier tier, int mana, int cdTicks, int maxCharges, List<Supplier<AnimationAccessor<? extends StaticAnimation>>> chain) {
        ENTRIES.put(id, new Entry(id, name, tier, mana, cdTicks, Math.max(1, maxCharges), EpicFightMod.identifier("textures/gui/skills/" + id + ".png"), chain));
    }

    public static Entry get(String id) {
        return id == null || id.isEmpty() ? null : ENTRIES.get(id);
    }

    public static List<Entry> allOrdered() {
        return new ArrayList<>(ENTRIES.values());
    }

    public static Map<String, Entry> all() {
        return Collections.unmodifiableMap(ENTRIES);
    }
}
