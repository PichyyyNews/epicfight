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
    HUMAN("human", "Human", List.of(SkinTone.FAIR_WHITE, SkinTone.NORMAL, SkinTone.DARK), null, null),
    ELF("elf", "Elf", List.of(SkinTone.PALE_WHITE), "models/ears/elf_ears.glb", null),
    DARK_ELF("dark_elf", "Dark Elf", List.of(SkinTone.OBSIDIAN), "models/ears/elf_ears_large.glb", null),
    GOBLIN("goblin", "Goblin", List.of(SkinTone.GREEN), "models/ears/goblin_ears.glb", null),
    OGRE("ogre", "Ogre", List.of(SkinTone.GREY), "models/ears/ogre_ears.glb", null),
    DEMON("demon", "Demon", List.of(SkinTone.CRIMSON), null, "models/horns/horns_small.gltf"),
    FROSTKIN("frostkin", "Frostkin", List.of(SkinTone.BLUE), "models/ears/elf_ears_large_down.glb", null),
    FEY("fey", "Fey", List.of(SkinTone.FEY), "models/ears/elf_ears_small.glb", null);

    private final String id;
    private final String displayName;
    private final List<SkinTone> skinTones;
    @Nullable
    private final ResourceLocation earsModel;
    @Nullable
    private final ResourceLocation hornsModel;

    CharacterRace(String id, String displayName, List<SkinTone> skinTones, @Nullable String earsPath, @Nullable String hornsPath) {
        this.id = id;
        this.displayName = displayName;
        this.skinTones = skinTones;
        this.earsModel = earsPath != null ? EpicFightMod.identifier(earsPath) : null;
        this.hornsModel = hornsPath != null ? EpicFightMod.identifier(hornsPath) : null;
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
