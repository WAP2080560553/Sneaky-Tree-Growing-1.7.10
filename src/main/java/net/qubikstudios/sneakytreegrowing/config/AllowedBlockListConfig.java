package net.qubikstudios.sneakytreegrowing.config;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraftforge.common.config.Configuration;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/**
 * 1.7.10 port of the upstream {@code AllowedBlockListConfig}.
 * <p>
 * Upstream uses a separate {@code blockList.toml} with {@code Block-List} and
 * {@code Tag-List}. The 1.7.10 config API writes {@code blockList.cfg} instead.
 * <p>
 * Because 1.7.10 has no block tags, {@code Tag-List} entries are resolved as
 * either an Ore Dictionary name (e.g. {@code treeSapling}, {@code cropWheat}) or
 * one of the two compatibility pseudo-tags {@code minecraft:saplings} and
 * {@code minecraft:crops} that the newer versions ship in their defaults.
 */
public final class AllowedBlockListConfig {

    private static final String CATEGORY = "Allowed-Blocks";

    /**
     * Upstream defaults, adapted to what 1.7.10 actually has.
     * <p>
     * Dropped: {@code bamboo}, {@code big_dripleaf}, {@code small_dripleaf} (1.17+ blocks) and
     * {@code beetroots} (1.9+). Upstream's {@code wheat_seeds} is an item, not a block, so the
     * entry is {@code wheat} here.
     */
    private static final List<String> DEFAULT_BLOCK_LIST = Arrays.asList(
        "minecraft:brown_mushroom",
        "minecraft:red_mushroom",
        "minecraft:wheat",
        "minecraft:carrots",
        "minecraft:potatoes",
        "minecraft:melon_stem",
        "minecraft:pumpkin_stem",
        "minecraft:nether_wart",
        "minecraft:cocoa",
        "minecraft:reeds");

    private static final List<String> DEFAULT_TAG_LIST = Arrays
        .asList("minecraft:crops", "minecraft:saplings", "minecraft:fruits", "cropsnh:crops");

    private static Configuration configuration;
    private static List<String> blockList = new ArrayList<String>(DEFAULT_BLOCK_LIST);
    private static List<String> tagList = new ArrayList<String>(DEFAULT_TAG_LIST);

    private AllowedBlockListConfig() {}

    public static void init(FMLPreInitializationEvent event) {
        File dir = new File(event.getModConfigurationDirectory(), "Qubik Studios Mods/SneakyTreeGrowing");
        configuration = new Configuration(new File(dir, "blockList.cfg"));
        configuration.load();
        read();
        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    public static void reload() {
        if (configuration == null) {
            return;
        }
        configuration.load();
        read();
    }

    private static void read() {
        String[] blocks = configuration.getStringList(
            "Block-List",
            CATEGORY,
            DEFAULT_BLOCK_LIST.toArray(new String[DEFAULT_BLOCK_LIST.size()]),
            "Here you can add every block you like to get a Bone Meal effect applied.\n"
                + "Entries are block registry names, e.g. minecraft:wheat or modid:blockname.");
        String[] tags = configuration.getStringList(
            "Tag-List",
            CATEGORY,
            DEFAULT_TAG_LIST.toArray(new String[DEFAULT_TAG_LIST.size()]),
            "Here you can add block tags for easier use of this mod.\n"
                + "1.7.10 has no block tags: entries are Ore Dictionary names (treeSapling, cropWheat, ...)\n"
                + "or the compatibility pseudo-tags minecraft:crops, minecraft:saplings, minecraft:fruits and cropsnh:crops.\n"
                + "minecraft:crops covers crops, saplings, tree fruit and CropsNH crop sticks; minecraft:fruits covers only\n"
                + "the fruit hanging on Pam's HarvestCraft trees; cropsnh:crops covers only CropsNH crop sticks.");
        blockList = new ArrayList<String>(Arrays.asList(blocks));
        tagList = new ArrayList<String>(Arrays.asList(tags));
    }

    public static List<String> getBlockList() {
        return blockList;
    }

    public static List<String> getTagList() {
        return tagList;
    }
}
