package net.qubikstudios.sneakytreegrowing.config;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/**
 * 1.7.10 port of the upstream {@code MainConfig} (ForgeConfigSpec based).
 * <p>
 * Upstream stores this as {@code config/Qubik Studios Mods/SneakyTreeGrowing/main.toml};
 * the 1.7.10 {@link Configuration} API can only write the legacy {@code .cfg} format,
 * so the file is {@code config/Qubik Studios Mods/SneakyTreeGrowing/main.cfg}.
 * <p>
 * Values are cached in static fields so the per-tick hot path never touches the
 * configuration object. {@link #load(File)} is called again on config reload.
 */
public final class MainConfig {

    private static final int DEFAULT_TREE_MEAL_RADIUS = 6;
    private static final int DEFAULT_TREE_MEAL_CHANCE = 100;
    private static final boolean DEFAULT_USE_INVENTORY_BONE_MEAL = false;
    private static final boolean DEFAULT_REMOVE_HUNGER = true;

    private static final boolean DEFAULT_CROPSNH_ENABLED = true;
    private static final boolean DEFAULT_CROPSNH_ADVANCE_GROWTH = true;
    private static final float DEFAULT_CROPSNH_GROWTH_MULTIPLIER = 1.0F;
    private static final boolean DEFAULT_CROPSNH_APPLY_BONE_MEAL_FERTILIZER = true;
    private static final boolean DEFAULT_CROPSNH_ACCELERATE_CROSS_CROP_BREEDING = true;

    private static final String CATEGORY = "SneakyTreeGrowing";
    private static final String CATEGORY_CROPSNH = "CropsNH";

    private static int treeMealRadius = DEFAULT_TREE_MEAL_RADIUS;
    private static int treeMealChance = DEFAULT_TREE_MEAL_CHANCE;
    private static boolean useInventoryBoneMeal = DEFAULT_USE_INVENTORY_BONE_MEAL;
    private static boolean removeHunger = DEFAULT_REMOVE_HUNGER;

    private static boolean cropsNHEnabled = DEFAULT_CROPSNH_ENABLED;
    private static boolean cropsNHAdvanceGrowth = DEFAULT_CROPSNH_ADVANCE_GROWTH;
    private static float cropsNHGrowthMultiplier = DEFAULT_CROPSNH_GROWTH_MULTIPLIER;
    private static boolean cropsNHApplyBoneMealFertilizer = DEFAULT_CROPSNH_APPLY_BONE_MEAL_FERTILIZER;
    private static boolean cropsNHAccelerateCrossCropBreeding = DEFAULT_CROPSNH_ACCELERATE_CROSS_CROP_BREEDING;

    private static Configuration configuration;

    private MainConfig() {}

    public static void init(FMLPreInitializationEvent event) {
        File dir = new File(event.getModConfigurationDirectory(), "Qubik Studios Mods/SneakyTreeGrowing");
        configuration = new Configuration(new File(dir, "main.cfg"));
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
        treeMealRadius = configuration.getInt(
            "Tree-Meal-Radius",
            CATEGORY,
            DEFAULT_TREE_MEAL_RADIUS,
            1,
            1000,
            "Increasing this value will change the area-of-effect from the mod\nDefault value: "
                + DEFAULT_TREE_MEAL_RADIUS);
        treeMealChance = configuration.getInt(
            "Tree-Meal-Chance",
            CATEGORY,
            DEFAULT_TREE_MEAL_CHANCE,
            0,
            100,
            "Percentage chance (0-100) to trigger a Bone Meal effect each time the player sneaks\nDefault value: "
                + DEFAULT_TREE_MEAL_CHANCE);
        useInventoryBoneMeal = configuration.getBoolean(
            "Use-Inventory-Bone-Meal",
            CATEGORY,
            DEFAULT_USE_INVENTORY_BONE_MEAL,
            "Removes one Bone Meal from player inventory when Bone Meal gets applied over Sneaky Tree Growing\nDefault value: "
                + DEFAULT_USE_INVENTORY_BONE_MEAL);
        removeHunger = configuration.getBoolean(
            "Remove-Hunger",
            CATEGORY,
            DEFAULT_REMOVE_HUNGER,
            "Removes more Hunger when sneaking and effect gets applied\nDefault value: " + DEFAULT_REMOVE_HUNGER);

        cropsNHEnabled = configuration.getBoolean(
            "Enable-CropsNH-Support",
            CATEGORY_CROPSNH,
            DEFAULT_CROPSNH_ENABLED,
            "Master toggle for CropsNH crop sticks integration\nDefault value: " + DEFAULT_CROPSNH_ENABLED);
        cropsNHAdvanceGrowth = configuration.getBoolean(
            "Advance-Growth",
            CATEGORY_CROPSNH,
            DEFAULT_CROPSNH_ADVANCE_GROWTH,
            "Advances growthProgress on planted CropsNH crops while sneaking (respects growth requirements and skips nutrient-starved crops)\nDefault value: "
                + DEFAULT_CROPSNH_ADVANCE_GROWTH);
        cropsNHGrowthMultiplier = configuration.getFloat(
            "Growth-Multiplier",
            CATEGORY_CROPSNH,
            DEFAULT_CROPSNH_GROWTH_MULTIPLIER,
            0.1F,
            100.0F,
            "Multiplier applied to a crop's calculated growth rate per sneak trigger\nDefault value: "
                + DEFAULT_CROPSNH_GROWTH_MULTIPLIER);
        cropsNHApplyBoneMealFertilizer = configuration.getBoolean(
            "Apply-Bone-Meal-Fertilizer",
            CATEGORY_CROPSNH,
            DEFAULT_CROPSNH_APPLY_BONE_MEAL_FERTILIZER,
            "Also applies bone meal fertilizer to CropsNH crop sticks using CropsNH's FertilizerRegistry potency and cap\nDefault value: "
                + DEFAULT_CROPSNH_APPLY_BONE_MEAL_FERTILIZER);
        cropsNHAccelerateCrossCropBreeding = configuration.getBoolean(
            "Accelerate-Cross-Crop-Breeding",
            CATEGORY_CROPSNH,
            DEFAULT_CROPSNH_ACCELERATE_CROSS_CROP_BREEDING,
            "Accelerates breeding/spreading attempts on empty double crop sticks with eligible neighbours (without spawning weeds)\nDefault value: "
                + DEFAULT_CROPSNH_ACCELERATE_CROSS_CROP_BREEDING);
    }

    public static Configuration getConfiguration() {
        return configuration;
    }

    public static int getTreeMealRadius() {
        return treeMealRadius;
    }

    public static int getTreeMealChance() {
        return treeMealChance;
    }

    public static boolean isUseInventoryBoneMeal() {
        return useInventoryBoneMeal;
    }

    public static boolean isRemoveHunger() {
        return removeHunger;
    }

    public static boolean isCropsNHEnabled() {
        return cropsNHEnabled;
    }

    public static boolean isCropsNHAdvanceGrowth() {
        return cropsNHAdvanceGrowth;
    }

    public static float getCropsNHGrowthMultiplier() {
        return cropsNHGrowthMultiplier;
    }

    public static boolean isCropsNHApplyBoneMealFertilizer() {
        return cropsNHApplyBoneMealFertilizer;
    }

    public static boolean isCropsNHAccelerateCrossCropBreeding() {
        return cropsNHAccelerateCrossCropBreeding;
    }
}
