package yesman.epicfight.world.character;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.main.EpicFightMod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HairStyle {
    private static final List<HairStyle> ALL = new ArrayList<>();
    private static final Map<String, HairStyle> BY_ID = new LinkedHashMap<>();

    public static final HairStyle NONE = register("none", "None", null);
    public static final HairStyle MORNING;

    static {
        HairStyle morningRef = NONE;
        register("afro", "Afro", "models/hair/afro.glb");
        register("afrobig", "Afro Big", "models/hair/afrobig.glb");
        register("afropuffs", "Afro Puffs", "models/hair/afropuffs.glb");
        register("balding", "Balding", "models/hair/balding.glb");
        register("bangs", "Bangs", "models/hair/bangs.glb");
        register("bangsshavedback", "Bangs Shaved Back", "models/hair/bangsshavedback.glb");
        register("bantuknot", "Bantu Knot", "models/hair/bantuknot.glb");
        register("berserker", "Berserker", "models/hair/berserker.glb");
        register("bobcut", "Bob Cut", "models/hair/bobcut.glb");
        register("bowhair", "Bow Hair", "models/hair/bowhair.glb");
        register("bowlcut", "Bowl Cut", "models/hair/bowlcut.glb");
        register("braid", "Braid", "models/hair/braid.glb");
        register("braiddouble", "Braid Double", "models/hair/braiddouble.glb");
        register("braidedponytail", "Braided Ponytail", "models/hair/braidedponytail.glb");
        register("bun", "Bun", "models/hair/bun.glb");
        register("buzzcut", "Buzz Cut", "models/hair/buzzcut.glb");
        register("cat", "Cat", "models/hair/cat.glb");
        register("centrepart", "Centre Part", "models/hair/centrepart.glb");
        register("chopsticksponytail", "Chopsticks Pony Tail", "models/hair/chopsticksponytail.glb");
        register("cornrows", "Cornrows", "models/hair/cornrows.glb");
        register("cowlick", "Cowlick", "models/hair/cowlick.glb");
        register("curly", "Curly", "models/hair/curly.glb");
        register("curlyshort", "Curly Short", "models/hair/curlyshort.glb");
        register("cuteemobangs", "Cute Emo Bangs", "models/hair/cuteemobangs.glb");
        register("cutepart", "Cute Part", "models/hair/cutepart.glb");
        register("doublepart", "Double Part", "models/hair/doublepart.glb");
        register("elfbackbun", "Elf Back Bun", "models/hair/elfbackbun.glb");
        register("emo", "Emo", "models/hair/emo.glb");
        register("emobangs", "Emo Bangs", "models/hair/emobangs.glb");
        register("emowavy", "Emo Wavy", "models/hair/emowavy.glb");
        register("featheredhair", "Feathered Hair", "models/hair/featheredhair.glb");
        register("fighterbuns", "Fighter Buns", "models/hair/fighterbuns.glb");
        register("fringe", "Fringe", "models/hair/fringe.glb");
        register("frizzylong", "Frizzy Long", "models/hair/frizzylong.glb");
        register("frizzyvolume", "Frizzy Volume", "models/hair/frizzyvolume.glb");
        register("frontflick", "Front Flick", "models/hair/frontflick.glb");
        register("fronttied", "Front Tied", "models/hair/fronttied.glb");
        register("genericlong", "Generic Long", "models/hair/genericlong.glb");
        register("genericmedium", "Generic Medium", "models/hair/genericmedium.glb");
        register("genericpuffy", "Generic Puffy", "models/hair/genericpuffy.glb");
        register("genericshort", "Generic Short", "models/hair/genericshort.glb");
        register("goblin_messy", "Goblin Messy", "models/hair/goblin_messy.glb");
        register("goblin_pigtails", "Goblin Pigtails", "models/hair/goblin_pigtails.glb");
        register("goblin_shaggy", "Goblin Shaggy", "models/hair/goblin_shaggy.glb");
        register("goblin_short", "Goblin Short", "models/hair/goblin_short.glb");
        register("goblin_topknot", "Goblin Topknot", "models/hair/goblin_topknot.glb");
        register("goblin_windswept", "Goblin Windswept", "models/hair/goblin_windswept.glb");
        register("greaser", "Greaser", "models/hair/greaser.glb");
        register("lazy", "Lazy", "models/hair/lazy.glb");
        register("long", "Long", "models/hair/long.glb");
        register("longbangs", "Long Bangs", "models/hair/longbangs.glb");
        register("longcurly", "Long Curly", "models/hair/longcurly.glb");
        register("longdreadlocks", "Long Dreadlocks", "models/hair/longdreadlocks.glb");
        register("longhairpigtail", "Long Hair Pigtail", "models/hair/longhairpigtail.glb");
        register("longpigtails", "Long Pigtails", "models/hair/longpigtails.glb");
        register("longtied", "Long Tied", "models/hair/longtied.glb");
        register("magicalpigtails", "Magical Pigtails", "models/hair/magicalpigtails.glb");
        register("magicalponytail", "Magical Ponytail", "models/hair/magicalponytail.glb");
        register("maleelf", "Male Elf", "models/hair/maleelf.glb");
        register("mediumcurly", "Medium Curly", "models/hair/mediumcurly.glb");
        register("messy", "Messy", "models/hair/messy.glb");
        register("messybobcut", "Messy Bobcut", "models/hair/messybobcut.glb");
        register("messymop", "Messy Mop", "models/hair/messymop.glb");
        register("messywavy", "Messy Wavy", "models/hair/messywavy.glb");
        register("midsinglepart", "Mid Single Part", "models/hair/midsinglepart.glb");
        register("mohawk", "Mohawk", "models/hair/mohawk.glb");
        morningRef = register("morning", "Morning", "models/hair/morning.glb");
        register("morninglong", "Morning Long", "models/hair/morninglong.glb");
        register("pigtails", "Pigtails", "models/hair/pigtails.glb");
        register("ponybuns", "Pony Buns", "models/hair/ponybuns.glb");
        register("ponytail", "Pony Tail", "models/hair/ponytail.glb");
        register("ponytailbraideddouble", "Ponytail Braided Double", "models/hair/ponytailbraideddouble.glb");
        register("ponytailbraidedlong", "Ponytail Braided Long", "models/hair/ponytailbraidedlong.glb");
        register("puffyponytail", "Puffy Ponytail", "models/hair/puffyponytail.glb");
        register("puffyquiff", "Puffy Quiff", "models/hair/puffyquiff.glb");
        register("quiff", "Quiff", "models/hair/quiff.glb");
        register("quiffleft", "Quiff Left", "models/hair/quiffleft.glb");
        register("raidermohawk", "Raider Mohawk", "models/hair/raidermohawk.glb");
        register("rosebun", "Rose Bun", "models/hair/rosebun.glb");
        register("rustic", "Rustic", "models/hair/rustic.glb");
        register("samurai", "Samurai", "models/hair/samurai.glb");
        register("scavenger_hair", "Scavenger Hair", "models/hair/scavenger_hair.glb");
        register("shortdreads", "Short Dreads", "models/hair/shortdreads.glb");
        register("shortquiff", "Short Quiff", "models/hair/shortquiff.glb");
        register("sidebuns", "Side Buns", "models/hair/sidebuns.glb");
        register("sideponytail", "Side Ponytail", "models/hair/sideponytail.glb");
        register("sideslick", "Sideslick", "models/hair/sideslick.glb");
        register("simple", "Simple", "models/hair/simple.glb");
        register("singlesidepigtail", "Single Side Pigtail", "models/hair/singlesidepigtail.glb");
        register("smallpigtails", "Small Pigtails", "models/hair/smallpigtails.glb");
        register("spikedup", "Spiked Up", "models/hair/spikedup.glb");
        register("spikymohawk", "Spiky Mohawk", "models/hair/spikymohawk.glb");
        register("stormy", "Stormy", "models/hair/stormy.glb");
        register("straighthairbun", "Straight Hair Bun", "models/hair/straighthairbun.glb");
        register("stylish", "Stylish", "models/hair/stylish.glb");
        register("stylishquiff", "Stylish Quiff", "models/hair/stylishquiff.glb");
        register("stylishwindswept", "Stylish Windswept", "models/hair/stylishwindswept.glb");
        register("supershirt", "Super Shirt", "models/hair/supershirt.glb");
        register("supersideslick", "Super Side Slick", "models/hair/supersideslick.glb");
        register("superslickback", "Super Slickback", "models/hair/superslickback.glb");
        register("thickbraid", "Thick Braid", "models/hair/thickbraid.glb");
        register("undercut", "Undercut", "models/hair/undercut.glb");
        register("viking", "Viking", "models/hair/viking.glb");
        register("vikingwarrior", "Viking Warrior", "models/hair/vikingwarrior.glb");
        register("vikinmanbun", "Vikin Man Bun", "models/hair/vikinmanbun.glb");
        register("wavybraids", "Wavy Braids", "models/hair/wavybraids.glb");
        register("wavylong", "Wavy Long", "models/hair/wavylong.glb");
        register("wavyponytail", "Wavy Ponytail", "models/hair/wavyponytail.glb");
        register("wavyshort", "Wavy Short", "models/hair/wavyshort.glb");
        register("wideponytail", "Wide Ponytail", "models/hair/wideponytail.glb");
        register("windswept", "Windswept", "models/hair/windswept.glb");
        register("wings", "Wings", "models/hair/wings.glb");
        register("witch", "Witch", "models/hair/witch.glb");
        MORNING = morningRef;
    }

    private final String id;
    private final String displayName;
    @Nullable
    private final ResourceLocation modelLocation;
    private final int index;

    private HairStyle(String id, String displayName, @Nullable ResourceLocation modelLocation, int index) {
        this.id = id;
        this.displayName = displayName;
        this.modelLocation = modelLocation;
        this.index = index;
    }

    private static HairStyle register(String id, String displayName, @Nullable String path) {
        ResourceLocation loc = path != null ? EpicFightMod.identifier(path) : null;
        HairStyle style = new HairStyle(id, displayName, loc, ALL.size());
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

    private static List<HairStyle> selectable() {
        return ALL.subList(1, ALL.size());
    }

    public int getDisplayIndex() {
        return Math.max(0, this.index - 1);
    }

    public static int count() {
        return selectable().size();
    }

    public static List<HairStyle> values() {
        return Collections.unmodifiableList(selectable());
    }

    public HairStyle next() {
        List<HairStyle> list = selectable();
        int idx = list.indexOf(this);
        if (idx < 0) return list.get(0);
        return list.get((idx + 1) % list.size());
    }

    public HairStyle prev() {
        List<HairStyle> list = selectable();
        int idx = list.indexOf(this);
        if (idx < 0) return list.get(0);
        return list.get((idx - 1 + list.size()) % list.size());
    }

    public static HairStyle byId(String id) {
        if (id == null || "none".equals(id)) return MORNING;
        HairStyle found = BY_ID.get(id);
        if (found != null && found != NONE) return found;
        if ("hc_morning".equals(id)) return MORNING;
        return MORNING;
    }
}
