package net.qubikstudios.sneakytreegrowing.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.qubikstudios.sneakytreegrowing.SneakyTreeGrowingMod;
import net.qubikstudios.sneakytreegrowing.config.MainConfig;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.gtnewhorizon.cropsnh.api.ICropCard;
import com.gtnewhorizon.cropsnh.api.ICropMutation;
import com.gtnewhorizon.cropsnh.api.ICropStickTile;
import com.gtnewhorizon.cropsnh.api.IMutationPool;
import com.gtnewhorizon.cropsnh.api.IPotencyData;
import com.gtnewhorizon.cropsnh.api.ISeedData;
import com.gtnewhorizon.cropsnh.blocks.BlockCropSticks;
import com.gtnewhorizon.cropsnh.crops.CropMigrator;
import com.gtnewhorizon.cropsnh.farming.registries.FertilizerRegistry;
import com.gtnewhorizon.cropsnh.farming.registries.MutationRegistry;
import com.gtnewhorizon.cropsnh.handler.ConfigurationHandler;
import com.gtnewhorizon.cropsnh.tileentity.TileEntityCropSticks;

/**
 * Optional integration for GTNH's CropsNH mod.
 * <p>
 * Must only be referenced after confirming {@code Loader.isModLoaded("cropsnh")} so the mod keeps
 * running without CropsNH installed.
 */
public final class CropsNHCompat {

    private static final Logger LOG = LogManager.getLogger(SneakyTreeGrowingMod.MODID);

    /** Matches {@code TileEntityCropSticks.MANUAL_FERTILIZER_MIN_THRESHOLD}. */
    private static final int MANUAL_FERTILIZER_MIN_THRESHOLD = 10;

    private static final ItemStack BONE_MEAL_STACK = new ItemStack(Items.dye, 1, 15);

    private static boolean attemptBreedingLookupDone;
    private static Method attemptBreedingMethod;
    private static boolean loggedReflectionError;

    private CropsNHCompat() {}

    public static boolean isCropStickBlock(Block block) {
        return block instanceof BlockCropSticks;
    }

    public static boolean isCropStickTile(World world, int x, int y, int z) {
        return world.getTileEntity(x, y, z) instanceof ICropStickTile;
    }

    /**
     * Applies sneaking acceleration and/or bone-meal fertilization to a CropsNH crop stick tile.
     *
     * @return {@code true} if at least one effect was applied
     */
    public static boolean applySneakEffect(World world, int x, int y, int z) {
        TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof ICropStickTile)) {
            return false;
        }
        ICropStickTile crop = (ICropStickTile) te;

        if (crop.hasCrop()) {
            return handlePlantedCrop(crop);
        }
        if (crop.isCrossCrop()) {
            return handleCrossCrop(crop);
        }
        return false;
    }

    private static boolean handlePlantedCrop(ICropStickTile crop) {
        if (crop.hasWeed()) {
            return false;
        }
        ISeedData seed = crop.getSeed();
        if (seed == null || seed.getCrop() == null || seed.getCrop() instanceof CropMigrator) {
            return false;
        }

        boolean acted = false;

        // Fertilize first so nutrient-starved higher-tier crops can immediately benefit on the same trigger,
        // and mature parent crops next to cross-crops can build up bone-meal fertilizer up to the cap.
        if (MainConfig.isCropsNHApplyBoneMealFertilizer() && applyBoneMealFertilizer(crop)) {
            acted = true;
        }

        if (MainConfig.isCropsNHAdvanceGrowth() && advanceGrowth(crop)) {
            acted = true;
        }

        return acted;
    }

    private static boolean handleCrossCrop(ICropStickTile crop) {
        boolean hasParents = hasEligibleBreedingParents(crop);
        if (!hasParents) {
            return false;
        }

        boolean acted = false;

        if (MainConfig.isCropsNHApplyBoneMealFertilizer() && applyBoneMealFertilizer(crop)) {
            acted = true;
        }

        if (MainConfig.isCropsNHAccelerateCrossCropBreeding() && attemptCrossCropBreeding(crop)) {
            acted = true;
        }

        return acted;
    }

    /**
     * Applies bone meal using CropsNH's own {@link FertilizerRegistry} potency and cap rules.
     */
    private static boolean applyBoneMealFertilizer(ICropStickTile crop) {
        IPotencyData data = FertilizerRegistry.instance.getPotency(BONE_MEAL_STACK);
        if (data == null) {
            return false;
        }
        int potency = data.getPotency();
        if (potency <= 0) {
            return false;
        }
        int maxStorage = data.getMaxStorage(TileEntityCropSticks.MANUAL_FERTILIZER_MAX_STORAGE);
        int threshold = Math.max(maxStorage - MANUAL_FERTILIZER_MIN_THRESHOLD, maxStorage - potency);
        return crop.addFertilizer(potency, threshold, maxStorage, false);
    }

    /**
     * Safely advances {@code growthProgress} without triggering sickness, weed spread, or water/fertilizer drain.
     */
    private static boolean advanceGrowth(ICropStickTile crop) {
        if (crop.isSick() || crop.isMature() || !crop.canGrow()) {
            return false;
        }
        int growthRate = crop.calcGrowthRate();
        if (growthRate <= 0) {
            return false;
        }
        double scaled = growthRate * (double) ConfigurationHandler.growthMultiplier
            * MainConfig.getCropsNHGrowthMultiplier();
        if (scaled <= 0.0D) {
            return false;
        }
        int delta = Math.max(1, (int) Math.round(scaled));
        int before = crop.getGrowthProgress();
        crop.setGrowthProgress(before + delta);
        return crop.getGrowthProgress() > before;
    }

    private static boolean hasEligibleBreedingParents(ICropStickTile crop) {
        List<ICropStickTile> neighbours = crop.getNeighbours();
        if (neighbours == null || neighbours.isEmpty()) {
            return false;
        }

        ArrayList<ICropCard> breedableParents = null;
        for (int i = 0; i < neighbours.size(); i++) {
            ICropStickTile neighbour = neighbours.get(i);
            if (neighbour == null || !neighbour.hasCrop() || neighbour.hasWeed()) {
                continue;
            }
            ISeedData seed = neighbour.getSeed();
            if (seed == null || seed.getCrop() == null) {
                continue;
            }
            ICropCard card = seed.getCrop();
            if (neighbour.canCross() && crop.isValidSoilForCrop(card)) {
                return true;
            }
            if (neighbour.canBreed()) {
                if (breedableParents == null) {
                    breedableParents = new ArrayList<ICropCard>();
                }
                breedableParents.add(card);
            }
        }

        if (breedableParents == null || breedableParents.size() < 2) {
            return false;
        }

        List<ICropMutation> deterministic = MutationRegistry.instance
            .getPossibleDeterministicMutations(breedableParents);
        if (deterministic != null && !deterministic.isEmpty()) {
            return true;
        }
        List<IMutationPool> pools = MutationRegistry.instance.getPossiblePoolMutations(breedableParents);
        return pools != null && !pools.isEmpty();
    }

    /**
     * Invokes {@code TileEntityCropSticks#attemptBreeding()} directly so cross-crop breeding is accelerated
     * without triggering random weed spawning on empty crop sticks.
     */
    private static boolean attemptCrossCropBreeding(ICropStickTile crop) {
        if (!(crop instanceof TileEntityCropSticks)) {
            return false;
        }
        Method method = getAttemptBreedingMethod();
        if (method == null) {
            return false;
        }
        try {
            method.invoke(crop);
            return true;
        } catch (Exception e) {
            if (!loggedReflectionError) {
                loggedReflectionError = true;
                LOG.warn("Failed to invoke TileEntityCropSticks#attemptBreeding()", e);
            }
            return false;
        }
    }

    private static Method getAttemptBreedingMethod() {
        if (!attemptBreedingLookupDone) {
            attemptBreedingLookupDone = true;
            try {
                Method method = TileEntityCropSticks.class.getDeclaredMethod("attemptBreeding");
                method.setAccessible(true);
                attemptBreedingMethod = method;
            } catch (Exception e) {
                LOG.warn("Could not find TileEntityCropSticks#attemptBreeding(); cross-crop acceleration disabled.", e);
            }
        }
        return attemptBreedingMethod;
    }
}
