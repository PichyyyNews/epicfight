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
 * Catalog of the 32 active press-to-use skills assignable to hotbar slots Q / E / R / T / G.
 * Castable regardless of equipped weapon (including bare hands), using Mana + Cooldown.
 */
public final class ActiveSkillCatalog {
    public enum Category {
        INNATE("Innate"),
        DASH("Dash"),
        MOBILITY("Mobility");

        private final String displayName;

        Category(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return this.displayName;
        }
    }

    public record Entry(
            String id,
            String displayName,
            Category category,
            int manaCost,
            int cooldownTicks,
            ResourceLocation icon,
            Supplier<AnimationAccessor<? extends StaticAnimation>> animationSupplier
    ) {
        public float cooldownSeconds() {
            return this.cooldownTicks / 20.0F;
        }
    }

    public static final String[] SLOT_KEYS = { "Q", "E", "R", "T", "G" };
    public static final int SLOT_COUNT = 5;

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    static {
        // --- 15 Weapon Innate Skills (everlasting_allegiance excluded: trident-throw specific) ---
        reg("sweeping_edge", "Sweeping Edge", Category.INNATE, 25, 120, () -> Animations.SWEEPING_EDGE);
        reg("dancing_edge", "Dancing Edge", Category.INNATE, 25, 120, () -> Animations.DANCING_EDGE);
        reg("the_guillotine", "The Guillotine", Category.INNATE, 40, 200, () -> Animations.THE_GUILLOTINE);
        reg("grasping_spire", "Grasping Spire", Category.INNATE, 25, 120, () -> Animations.GRASPING_SPIRAL_FIRST);
        reg("heartpiercer", "Heartpiercer", Category.INNATE, 25, 120, () -> Animations.HEARTPIERCER);
        reg("steel_whirlwind", "Steel Whirlwind", Category.INNATE, 25, 120, () -> Animations.STEEL_WHIRLWIND);
        reg("battojutsu", "Battojutsu", Category.INNATE, 25, 120, () -> Animations.BATTOJUTSU);
        reg("rushing_tempo", "Rushing Tempo", Category.INNATE, 25, 120, () -> Animations.RUSHING_TEMPO1);
        reg("relentless_combo", "Relentless Combo", Category.INNATE, 25, 120, () -> Animations.RELENTLESS_COMBO);
        reg("sharp_stab", "Sharp Stab", Category.INNATE, 25, 120, () -> Animations.SHARP_STAB);
        reg("liechtenauer", "Liechtenauer", Category.INNATE, 25, 120, () -> Animations.LONGSWORD_LIECHTENAUER_AUTO1);
        reg("eviscerate", "Eviscerate", Category.INNATE, 25, 120, () -> Animations.EVISCERATE_FIRST);
        reg("blade_rush", "Blade Rush", Category.INNATE, 25, 120, () -> Animations.BLADE_RUSH_COMBO1);
        reg("wrathful_lighting", "Wrathful Lighting", Category.INNATE, 40, 200, () -> Animations.WRATHFUL_LIGHTING);
        reg("tsunami", "Tsunami", Category.INNATE, 40, 200, () -> Animations.TSUNAMI);

        // --- 14 Dash / Sprint Attack Skills (15 Mana, 3s CD) ---
        reg("axe_dash", "Axe Dash", Category.DASH, 15, 60, () -> Animations.AXE_DASH);
        reg("fist_dash", "Fist Dash", Category.DASH, 15, 60, () -> Animations.FIST_DASH);
        reg("spear_dash", "Spear Dash", Category.DASH, 15, 60, () -> Animations.SPEAR_DASH);
        reg("sword_dash", "Sword Dash", Category.DASH, 15, 60, () -> Animations.SWORD_DASH);
        reg("sword_dual_dash", "Dual Sword Dash", Category.DASH, 15, 60, () -> Animations.SWORD_DUAL_DASH);
        reg("longsword_dash", "Longsword Dash", Category.DASH, 15, 60, () -> Animations.LONGSWORD_DASH);
        reg("tachi_dash", "Tachi Dash", Category.DASH, 15, 60, () -> Animations.TACHI_DASH);
        reg("tool_dash", "Tool Dash", Category.DASH, 15, 60, () -> Animations.TOOL_DASH);
        reg("uchigatana_dash", "Uchigatana Dash", Category.DASH, 15, 60, () -> Animations.UCHIGATANA_DASH);
        reg("uchigatana_sheathing_dash", "Iai Dash", Category.DASH, 15, 60, () -> Animations.UCHIGATANA_SHEATHING_DASH);
        reg("greatsword_dash", "Greatsword Slam", Category.DASH, 15, 60, () -> Animations.GREATSWORD_DASH);
        reg("dagger_dash", "Dagger Dash", Category.DASH, 15, 60, () -> Animations.DAGGER_DASH);
        reg("dagger_dual_dash", "Dual Dagger Dash", Category.DASH, 15, 60, () -> Animations.DAGGER_DUAL_DASH);
        reg("battojutsu_dash", "Battojutsu Dash", Category.DASH, 15, 60, () -> Animations.BATTOJUTSU_DASH);

        // --- 5 Mobility / Slam Skills ---
        reg("roll", "Roll", Category.MOBILITY, 10, 40, () -> Animations.BIPED_ROLL_FORWARD);
        reg("step", "Step", Category.MOBILITY, 10, 30, () -> Animations.BIPED_STEP_FORWARD);
        reg("meteor_slam", "Meteor Slam", Category.MOBILITY, 40, 200, () -> Animations.METEOR_SLAM);
        reg("demolition_leap", "Demolition Leap", Category.MOBILITY, 25, 120, () -> Animations.BIPED_DEMOLITION_LEAP);
        reg("phantom_ascent", "Phantom Ascent", Category.MOBILITY, 25, 120, () -> Animations.BIPED_PHANTOM_ASCENT_FORWARD);
    }

    private ActiveSkillCatalog() {}

    private static void reg(String id, String name, Category cat, int mana, int cdTicks, Supplier<AnimationAccessor<? extends StaticAnimation>> anim) {
        ENTRIES.put(id, new Entry(id, name, cat, mana, cdTicks, EpicFightMod.identifier("textures/gui/skills/" + id + ".png"), anim));
    }

    public static Entry get(String id) {
        return id == null || id.isEmpty() ? null : ENTRIES.get(id);
    }

    public static List<Entry> byCategory(Category category) {
        List<Entry> list = new ArrayList<>();
        for (Entry e : ENTRIES.values()) {
            if (e.category == category) {
                list.add(e);
            }
        }
        return list;
    }

    public static Map<String, Entry> all() {
        return Collections.unmodifiableMap(ENTRIES);
    }
}
