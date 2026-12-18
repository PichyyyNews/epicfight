package yesman.epicfight.world.character;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.main.EpicFightMod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FacialHairStyle {
    private static final List<FacialHairStyle> ALL = new ArrayList<>();
    private static final Map<String, FacialHairStyle> BY_ID = new LinkedHashMap<>();

    public static final FacialHairStyle NONE = register("none", "None", null);
    public static final FacialHairStyle DEFAULT;

    static {
        register("beard_anchor", "Beard Anchor", "models/facial_hair/beard_anchor.glb");
        register("beard_large", "Beard Large", "models/facial_hair/beard_large.glb");
        register("chin_curtain", "Chin Curtain", "models/facial_hair/chin_curtain.glb");
        register("curlylongbeard", "Curly Long Beard", "models/facial_hair/curlylongbeard.glb");
        register("doublebraid", "Double Braid", "models/facial_hair/doublebraid.glb");
        register("goatee", "Goatee", "models/facial_hair/goatee.glb");
        register("goateelong", "Goatee Long", "models/facial_hair/goateelong.glb");
        register("groomed", "Groomed", "models/facial_hair/groomed.glb");
        register("groomed_large", "Groomed Large", "models/facial_hair/groomed_large.glb");
        register("handlebar", "Handlebar", "models/facial_hair/handlebar.glb");
        register("hip", "Hip", "models/facial_hair/hip.glb");
        register("medium", "Medium", "models/facial_hair/medium.glb");
        register("moustache", "Moustache", "models/facial_hair/moustache.glb");
        register("moustachescruffy", "Moustache Scruffy", "models/facial_hair/moustachescruffy.glb");
        register("moustache_split", "Moustache Split", "models/facial_hair/moustache_split.glb");
        register("moustache_splitlong", "Moustache Split Long", "models/facial_hair/moustache_splitlong.glb");
        register("neckbeard", "Neckbeard", "models/facial_hair/neckbeard.glb");
        register("piratebeard", "Pirate Beard", "models/facial_hair/piratebeard.glb");
        register("pirategoatee", "Pirate Goatee", "models/facial_hair/pirategoatee.glb");
        register("short_trimmed", "Short Trimmed", "models/facial_hair/short_trimmed.glb");
        register("slicked_handlebar", "Slicked Handlebar", "models/facial_hair/slicked_handlebar.glb");
        register("soldier", "Soldier", "models/facial_hair/soldier.glb");
        register("soulpatch", "Soul Patch", "models/facial_hair/soulpatch.glb");
        register("stylish", "Stylish", "models/facial_hair/stylish.glb");
        register("thingoatee", "Thin Goatee", "models/facial_hair/thingoatee.glb");
        register("trimmed", "Trimmed", "models/facial_hair/trimmed.glb");
        register("triplebraid", "Triple Braid", "models/facial_hair/triplebraid.glb");
        register("twirlymoustache", "Twirly Moustache", "models/facial_hair/twirlymoustache.glb");
        register("vikingbeard", "Viking Beard", "models/facial_hair/vikingbeard.glb");
        register("vikingbeard2", "Viking Beard2", "models/facial_hair/vikingbeard2.glb");
        register("wavylongbeard", "Wavy Long Beard", "models/facial_hair/wavylongbeard.glb");
        DEFAULT = ALL.get(1);
    }

    private final String id;
    private final String displayName;
    @Nullable
    private final ResourceLocation modelLocation;
    private final int index;

    private FacialHairStyle(String id, String displayName, @Nullable ResourceLocation modelLocation, int index) {
        this.id = id;
        this.displayName = displayName;
        this.modelLocation = modelLocation;
        this.index = index;
    }

    private static FacialHairStyle register(String id, String displayName, @Nullable String path) {
        ResourceLocation loc = path != null ? EpicFightMod.identifier(path) : null;
        FacialHairStyle style = new FacialHairStyle(id, displayName, loc, ALL.size());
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
    public ResourceLocation getModelLocation() {
        return this.modelLocation;
    }

    public int getIndex() {
        return this.index;
    }

    private static List<FacialHairStyle> selectable() {
        return ALL.subList(1, ALL.size());
    }

    public int getDisplayIndex() {
        return Math.max(0, this.index - 1);
    }

    public static int count() {
        return selectable().size();
    }

    public static List<FacialHairStyle> values() {
        return Collections.unmodifiableList(selectable());
    }

    public FacialHairStyle next() {
        List<FacialHairStyle> list = selectable();
        int idx = list.indexOf(this);
        if (idx < 0) return list.get(0);
        return list.get((idx + 1) % list.size());
    }

    public FacialHairStyle prev() {
        List<FacialHairStyle> list = selectable();
        int idx = list.indexOf(this);
        if (idx < 0) return list.get(0);
        return list.get((idx - 1 + list.size()) % list.size());
    }

    public static FacialHairStyle byId(String id) {
        if (id == null || "none".equals(id)) return DEFAULT;
        FacialHairStyle found = BY_ID.get(id);
        return (found != null && found != NONE) ? found : DEFAULT;
    }
}
