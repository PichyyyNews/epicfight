package yesman.epicfight.world.character;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.main.EpicFightMod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FaceStyle {
    private static final List<FaceStyle> ALL = new ArrayList<>();
    private static final Map<String, FaceStyle> BY_ID = new LinkedHashMap<>();

    public static final FaceStyle NONE = register("none", "None", null);
    public static final FaceStyle FACE_01;

    static {
        FaceStyle firstRef = NONE;
        firstRef = register("human01_brown_calm", "H: Brown Calm", "textures/entity/faces/human01_brown_calm.png");
        register("human02_darkbrown_thick", "H: Darkbrown Thick", "textures/entity/faces/human02_darkbrown_thick.png");
        register("human03_lightbrown", "H: Lightbrown", "textures/entity/faces/human03_lightbrown.png");
        register("human04_hazel_soft", "H: Hazel Soft", "textures/entity/faces/human04_hazel_soft.png");
        register("human05_green_muted", "H: Green Muted", "textures/entity/faces/human05_green_muted.png");
        register("human06_blue_muted", "H: Blue Muted", "textures/entity/faces/human06_blue_muted.png");
        register("human07_gray", "H: Gray", "textures/entity/faces/human07_gray.png");
        register("human08_bluegray", "H: Bluegray", "textures/entity/faces/human08_bluegray.png");
        register("human09_amber_brown", "H: Amber Brown", "textures/entity/faces/human09_amber_brown.png");
        register("human10_blackbrown_bigpupil", "H: Blackbrown Bigpupil", "textures/entity/faces/human10_blackbrown_bigpupil.png");
        register("human11_mono_darkbrown", "H: Mono Darkbrown", "textures/entity/faces/human11_mono_darkbrown.png");
        register("human12_mono_brown", "H: Mono Brown", "textures/entity/faces/human12_mono_brown.png");
        register("human13_mono_black_thickbrow", "H: Mono Black Thickbrow", "textures/entity/faces/human13_mono_black_thickbrow.png");
        register("human14_mono_look_right", "H: Mono Look Right", "textures/entity/faces/human14_mono_look_right.png");
        register("human15_look_left", "H: Look Left", "textures/entity/faces/human15_look_left.png");
        register("human16_look_right", "H: Look Right", "textures/entity/faces/human16_look_right.png");
        register("human17_elder_wrinkles", "H: Elder Wrinkles", "textures/entity/faces/human17_elder_wrinkles.png");
        register("human18_tired_bags", "H: Tired Bags", "textures/entity/faces/human18_tired_bags.png");
        register("human19_sleepy_half", "H: Sleepy Half", "textures/entity/faces/human19_sleepy_half.png");
        register("human20_child_bright", "H: Child Bright", "textures/entity/faces/human20_child_bright.png");
        register("human21_freckles", "H: Freckles", "textures/entity/faces/human21_freckles.png");
        register("human22_glasses_round", "H: Glasses Round", "textures/entity/faces/human22_glasses_round.png");
        register("human23_glasses_square", "H: Glasses Square", "textures/entity/faces/human23_glasses_square.png");
        register("human24_eyeshadow", "H: Eyeshadow", "textures/entity/faces/human24_eyeshadow.png");
        register("human25_friendly_wink", "H: Friendly Wink", "textures/entity/faces/human25_friendly_wink.png");
        register("human26_smile_closed", "H: Smile Closed", "textures/entity/faces/human26_smile_closed.png");
        register("human27_stern", "H: Stern", "textures/entity/faces/human27_stern.png");
        register("human28_worried", "H: Worried", "textures/entity/faces/human28_worried.png");
        register("human29_surprised_normal", "H: Surprised Normal", "textures/entity/faces/human29_surprised_normal.png");
        register("human30_bloodshot", "H: Bloodshot", "textures/entity/faces/human30_bloodshot.png");
        register("eyes01_sapphire", "R: Eyes01 Sapphire", "textures/entity/faces/eyes01_sapphire.png");
        register("eyes02_emerald", "R: Eyes02 Emerald", "textures/entity/faces/eyes02_emerald.png");
        register("eyes03_hazel", "R: Eyes03 Hazel", "textures/entity/faces/eyes03_hazel.png");
        register("eyes04_chestnut", "R: Eyes04 Chestnut", "textures/entity/faces/eyes04_chestnut.png");
        register("eyes05_amber", "R: Eyes05 Amber", "textures/entity/faces/eyes05_amber.png");
        register("eyes06_violet_liner", "R: Eyes06 Violet Liner", "textures/entity/faces/eyes06_violet_liner.png");
        register("eyes07_steel_blonde", "R: Eyes07 Steel Blonde", "textures/entity/faces/eyes07_steel_blonde.png");
        register("eyes08_ice_pale", "R: Eyes08 Ice Pale", "textures/entity/faces/eyes08_ice_pale.png");
        register("eyes09_onyx", "R: Eyes09 Onyx", "textures/entity/faces/eyes09_onyx.png");
        register("eyes10_teal", "R: Eyes10 Teal", "textures/entity/faces/eyes10_teal.png");
        register("eyes11_heterochromia", "R: Eyes11 Heterochromia", "textures/entity/faces/eyes11_heterochromia.png");
        register("eyes12_forest_hazel", "R: Eyes12 Forest Hazel", "textures/entity/faces/eyes12_forest_hazel.png");
        register("eyes13_warrior_scar", "R: Eyes13 Warrior Scar", "textures/entity/faces/eyes13_warrior_scar.png");
        register("eyes14_arcane_mage", "R: Eyes14 Arcane Mage", "textures/entity/faces/eyes14_arcane_mage.png");
        register("eyes15_assassin_kohl", "R: Eyes15 Assassin Kohl", "textures/entity/faces/eyes15_assassin_kohl.png");
        register("eyes16_elf_ranger", "R: Eyes16 Elf Ranger", "textures/entity/faces/eyes16_elf_ranger.png");
        register("eyes17_dwarf_bushy", "R: Eyes17 Dwarf Bushy", "textures/entity/faces/eyes17_dwarf_bushy.png");
        register("eyes18_orc_brute", "R: Eyes18 Orc Brute", "textures/entity/faces/eyes18_orc_brute.png");
        register("eyes19_vampire", "R: Eyes19 Vampire", "textures/entity/faces/eyes19_vampire.png");
        register("eyes20_demon", "R: Eyes20 Demon", "textures/entity/faces/eyes20_demon.png");
        register("eyes21_dragon", "R: Eyes21 Dragon", "textures/entity/faces/eyes21_dragon.png");
        register("eyes22_beast_cat", "R: Eyes22 Beast Cat", "textures/entity/faces/eyes22_beast_cat.png");
        register("eyes23_zombie", "R: Eyes23 Zombie", "textures/entity/faces/eyes23_zombie.png");
        register("eyes24_skeleton", "R: Eyes24 Skeleton", "textures/entity/faces/eyes24_skeleton.png");
        register("eyes25_wraith_blank", "R: Eyes25 Wraith Blank", "textures/entity/faces/eyes25_wraith_blank.png");
        register("eyes26_blind_oracle", "R: Eyes26 Blind Oracle", "textures/entity/faces/eyes26_blind_oracle.png");
        register("eyes27_paladin_gold", "R: Eyes27 Paladin Gold", "textures/entity/faces/eyes27_paladin_gold.png");
        register("eyes28_necromancer", "R: Eyes28 Necromancer", "textures/entity/faces/eyes28_necromancer.png");
        register("eyes29_pyromancer", "R: Eyes29 Pyromancer", "textures/entity/faces/eyes29_pyromancer.png");
        register("eyes30_frost_mage", "R: Eyes30 Frost Mage", "textures/entity/faces/eyes30_frost_mage.png");
        register("eyes31_druid_paint", "R: Eyes31 Druid Paint", "textures/entity/faces/eyes31_druid_paint.png");
        register("eyes32_cyber_led", "R: Eyes32 Cyber Led", "textures/entity/faces/eyes32_cyber_led.png");
        register("eyes33_stone_golem", "R: Eyes33 Stone Golem", "textures/entity/faces/eyes33_stone_golem.png");
        register("eyes34_berserker", "R: Eyes34 Berserker", "textures/entity/faces/eyes34_berserker.png");
        register("eyes35_tired_half", "R: Eyes35 Tired Half", "textures/entity/faces/eyes35_tired_half.png");
        register("eyes36_cute_wink", "R: Eyes36 Cute Wink", "textures/entity/faces/eyes36_cute_wink.png");
        register("eyes37_crying", "R: Eyes37 Crying", "textures/entity/faces/eyes37_crying.png");
        register("eyes38_happy_blush", "R: Eyes38 Happy Blush", "textures/entity/faces/eyes38_happy_blush.png");
        register("eyes39_surprised", "R: Eyes39 Surprised", "textures/entity/faces/eyes39_surprised.png");
        register("eyes40_pirate_patch", "R: Eyes40 Pirate Patch", "textures/entity/faces/eyes40_pirate_patch.png");
        FACE_01 = firstRef;
    }

    private final String id;
    private final String displayName;
    @Nullable
    private final ResourceLocation texture;
    private final int index;

    private FaceStyle(String id, String displayName, @Nullable ResourceLocation texture, int index) {
        this.id = id;
        this.displayName = displayName;
        this.texture = texture;
        this.index = index;
    }

    private static FaceStyle register(String id, String displayName, @Nullable String path) {
        ResourceLocation loc = path != null ? EpicFightMod.identifier(path) : null;
        FaceStyle style = new FaceStyle(id, displayName, loc, ALL.size());
        ALL.add(style);
        BY_ID.put(id, style);
        return style;
    }

    public String getId() {
        return this.id;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    @Nullable
    public ResourceLocation getTexture() {
        return this.texture;
    }

    public int getIndex() {
        return this.index;
    }

    private static List<FaceStyle> selectable() {
        return ALL.subList(1, ALL.size());
    }

    public int getDisplayIndex() {
        return Math.max(0, this.index - 1);
    }

    public static int count() {
        return selectable().size();
    }

    public static List<FaceStyle> values() {
        return Collections.unmodifiableList(selectable());
    }

    public FaceStyle next() {
        List<FaceStyle> list = selectable();
        int idx = list.indexOf(this);
        if (idx < 0) return list.get(0);
        return list.get((idx + 1) % list.size());
    }

    public FaceStyle prev() {
        List<FaceStyle> list = selectable();
        int idx = list.indexOf(this);
        if (idx < 0) return list.get(0);
        return list.get((idx - 1 + list.size()) % list.size());
    }

    public static FaceStyle byId(String id) {
        if (id == null || "none".equals(id)) return FACE_01;
        FaceStyle found = BY_ID.get(id);
        return (found != null && found != NONE) ? found : FACE_01;
    }
}
