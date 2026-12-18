package yesman.epicfight.world.character;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.main.EpicFightMod;

import java.util.List;

/**
 * Defines selectable RPG races mapped 1:1 from SkinTone so race data stays backwards-compatible
 * with existing NBT and network packets, and racial ears/horns are strictly locked per race.
 */
public enum CharacterRace {
    HUMAN("human", "Human", List.of(SkinTone.FAIR_WHITE, SkinTone.NORMAL, SkinTone.DARK), null, null, null),
    ELF("elf", "Elf", List.of(SkinTone.PALE_WHITE), "models/ears/elf_ears.glb", null, null),
    DARK_ELF("dark_elf", "Dark Elf", List.of(SkinTone.OBSIDIAN), "models/ears/elf_ears_large.glb", null, null),
    GOBLIN("goblin", "Goblin", List.of(SkinTone.GREEN), "models/ears/goblin_ears.glb", null, CharacterHeight.SHORT),
    OGRE("ogre", "Ogre", List.of(SkinTone.GREY), "models/ears/ogre_ears.glb", null, null),
    DEMON("demon", "Demon", List.of(SkinTone.CRIMSON), null, "models/horns/horns_small.gltf", CharacterHeight.TALL),
    FROSTKIN("frostkin", "Frostkin", List.of(SkinTone.BLUE), "models/ears/elf_ears_large_down.glb", null, null),
    FEY("fey", "Fey", List.of(SkinTone.FEY), "models/ears/elf_ears_small.glb", null, null);

    private final String id;
    private final String displayName;
    private final List<SkinTone> skinTones;
    @Nullable
    private final ResourceLocation earsModel;
    @Nullable
    private final ResourceLocation hornsModel;
    @Nullable
    private final CharacterHeight lockedHeight;

    CharacterRace(String id, String displayName, List<SkinTone> skinTones, @Nullable String earsPath, @Nullable String hornsPath, @Nullable CharacterHeight lockedHeight) {
        this.id = id;
        this.displayName = displayName;
        this.skinTones = skinTones;
        this.earsModel = earsPath != null ? EpicFightMod.identifier(earsPath) : null;
        this.hornsModel = hornsPath != null ? EpicFightMod.identifier(hornsPath) : null;
        this.lockedHeight = lockedHeight;
    }

    public String getId() {
        return this.id;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public List<SkinTone> getSkinTones() {
        return this.skinTones;
    }

    public SkinTone getDefaultTone() {
        return this.skinTones.get(0);
    }

    @Nullable
    public ResourceLocation getEarsModel() {
        return this.earsModel;
    }

    @Nullable
    public ResourceLocation getHornsModel() {
        return this.hornsModel;
    }

    @Nullable
    public CharacterHeight getLockedHeight() {
        return this.lockedHeight;
    }

    public CharacterHeight resolveHeight(CharacterHeight chosen) {
        return this.lockedHeight != null ? this.lockedHeight : chosen;
    }

    public boolean hasMultipleTones() {
        return this.skinTones.size() > 1;
    }

    public static CharacterRace fromSkinTone(@Nullable SkinTone tone) {
        if (tone == null) return HUMAN;
        for (CharacterRace race : values()) {
            if (race.skinTones.contains(tone)) {
                return race;
            }
        }
        return HUMAN;
    }
}
