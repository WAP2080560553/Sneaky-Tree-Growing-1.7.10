package net.qubikstudios.sneakytreegrowing.functions;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.IGrowable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.FoodStats;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.qubikstudios.sneakytreegrowing.compat.CropsNHCompat;
import net.qubikstudios.sneakytreegrowing.config.AllowedBlockListConfig;
import net.qubikstudios.sneakytreegrowing.config.MainConfig;

import cpw.mods.fml.common.Loader;

/**
 * 1.7.10 port of the upstream {@code net.qubikstudios.sneakytreegrowingforge.functions.Core}.
 * <p>
 * Behaviour kept identical to upstream:
 * <ul>
 * <li>only runs when the player starts sneaking;</li>
 * <li>{@code Tree-Meal-Chance} is a percentage (0–100, default 100) rolled once per sneak;</li>
 * <li>a cube of side {@code Tree-Meal-Radius} is scanned around the player, offset one block up;</li>
 * <li>every allowed block gets a Bone Meal effect applied;</li>
 * <li>one Bone Meal per applied effect is taken from the inventory when
 * {@code Use-Inventory-Bone-Meal} is on, with a chat message when the player runs out;</li>
 * <li>hunger is drained when {@code Remove-Hunger} is on.</li>
 * </ul>
 * <p>
 * Differences forced by 1.7.10:
 * <ul>
 * <li>there are no block tags, so {@code Tag-List} entries are resolved through the
 * Ore Dictionary plus the {@code minecraft:saplings} / {@code minecraft:crops}
 * compatibility pseudo-tags;</li>
 * <li>blocks are matched by their registry name instead of {@code BlockState#toString()};</li>
 * <li>{@code FoodStats#setFoodLevel} is client only in 1.7.10, so hunger is drained with
 * {@code FoodStats#addStats} using a negative amount.</li>
 * </ul>
 */
public final class Core {

    /** 1.7.10 metadata wildcard for Ore Dictionary lookups. */
    private static final int WILDCARD = OreDictionary.WILDCARD_VALUE;

    /** Bone Meal is dye with metadata 15 in 1.7.10. */
    private static final ItemStack BONE_MEAL_STACK = new ItemStack(Items.dye, 1, 15);

    private static final String NBT_SNEAKED = "isSneaked";

    /** Ore Dictionary crop names that some mods register for their crop blocks. */
    private static final String[] CROP_ORE_NAMES = new String[] { "cropWheat", "cropPotato", "cropCarrot" };

    private static Boolean cropsNHLoaded;

    private Core() {}

    private static boolean isCropsNHLoaded() {
        if (cropsNHLoaded == null) {
            cropsNHLoaded = Loader.isModLoaded("cropsnh");
        }
        return cropsNHLoaded.booleanValue();
    }

    /**
     * Entry point called once per player tick, server side.
     *
     * @param world  the player's world
     * @param player the player being processed
     */
    public static void execute(World world, EntityPlayer player) {
        if (world == null || player == null || world.isRemote) {
            return;
        }

        NBTTagCompound data = player.getEntityData();

        if (!player.isSneaking()) {
            data.setBoolean(NBT_SNEAKED, false);
            return;
        }

        if (data.getBoolean(NBT_SNEAKED)) {
            return;
        }
        data.setBoolean(NBT_SNEAKED, true);

        int chance = MainConfig.getTreeMealChance();
        if (chance <= 0 || (chance < 100 && Math.random() * 100.0D >= chance)) {
            return;
        }

        List<String> blockList = AllowedBlockListConfig.getBlockList();
        List<String> tagList = AllowedBlockListConfig.getTagList();
        if (blockList.isEmpty() && tagList.isEmpty()) {
            return;
        }

        double halfValueRaw = MainConfig.getTreeMealRadius() / 2.0D;
        boolean removeItem = MainConfig.isUseInventoryBoneMeal();

        // A single scan can touch dozens of blocks; without this the player would get one
        // "not enough Bone Meal" message per block instead of one per scan.
        boolean warnedNoBoneMeal = false;

        // Same double stepping as upstream, so an odd radius produces the same half-block
        // offsets (and therefore the same set of affected block positions).
        for (double x = -halfValueRaw; x < halfValueRaw; x++) {
            for (double y = -halfValueRaw; y < halfValueRaw; y++) {
                for (double z = -halfValueRaw; z < halfValueRaw; z++) {
                    int posX = floor(player.posX + x);
                    int posY = floor(player.posY + y + 1.0D);
                    int posZ = floor(player.posZ + z);

                    if (world.isAirBlock(posX, posY, posZ)) {
                        continue;
                    }

                    Block block = world.getBlock(posX, posY, posZ);
                    if (block == null) {
                        continue;
                    }
                    int meta = world.getBlockMetadata(posX, posY, posZ);

                    // Upstream re-ran mealLocation() once per matching list entry, applying
                    // Bone Meal several times to the same block. Match once, apply once.
                    if (!isAllowed(block, meta, blockList, tagList)) {
                        continue;
                    }

                    if (removeItem && !hasBoneMeal(player)) {
                        if (!warnedNoBoneMeal) {
                            sendMessage(player, "sneakytreegrowing.message.insufficient.bone_meal");
                            warnedNoBoneMeal = true;
                        }
                        continue;
                    }

                    mealLocation(world, player, posX, posY, posZ);
                }
            }
        }
    }

    private static boolean isAllowed(Block block, int meta, List<String> blockList, List<String> tagList) {
        String registryName = Block.blockRegistry.getNameForObject(block);
        if (registryName == null) {
            return false;
        }

        for (int i = 0; i < blockList.size(); i++) {
            if (matchesName(registryName, blockList.get(i))) {
                return true;
            }
        }

        for (int i = 0; i < tagList.size(); i++) {
            if (matchesTag(block, meta, registryName, tagList.get(i))) {
                return true;
            }
        }

        return false;
    }

    private static boolean matchesName(String registryName, String target) {
        if (target == null) {
            return false;
        }
        String trimmed = target.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        return registryName.equals(trimmed) || registryName.contains(trimmed);
    }

    /**
     * Resolves a {@code Tag-List} entry.
     * <p>
     * 1.7.10 has no block tags, so the two tags the upstream default list ships with are
     * emulated from how modded crops are actually built in 1.7.10:
     * <ul>
     * <li>{@code minecraft:crops}: any {@link BlockCrops} subclass. That alone covers
     * vanilla wheat/carrots/potatoes and every mod that builds crops the normal way,
     * including Pam's HarvestCraft, whose 120 crops are all {@code BlockPamCrop
     *         extends BlockCrops}. Blocks registered under a {@code crop*} Ore Dictionary name
     * and classes whose name says "crop" are matched too, for mods that go their own
     * way. Fruit blocks are matched here as well, so the default configuration
     * fertilises hanging tree fruit without any extra setup.</li>
     * <li>{@code minecraft:fruits}: fruit blocks only, for players who want to fertilise
     * fruit but not crops.</li>
     * <li>{@code minecraft:saplings}: any {@link BlockSapling} subclass, plus the
     * {@code treeSapling} Ore Dictionary name, plus classes named "*Sapling" (Pam's
     * fruit saplings extend {@code BlockFlower} for flower-pot support).</li>
     * </ul>
     * Every other entry is treated as an Ore Dictionary name, the closest 1.7.10 equivalent of
     * a tag, so {@code Tag-List} is also the place to add cross-mod compatibility.
     * <p>
     * Fruit blocks need the class-name heuristic because they are not crops at all: Pam's
     * {@code BlockPamFruit extends Block} and {@code BlockPamFruitingLog extends
     * BlockRotatedPillar}, neither of which is a {@link BlockCrops} or {@link IGrowable}. They
     * still answer {@code BonemealEvent} through HarvestCraft's own handler, so once they are
     * selected here {@code ItemDye#applyBonemeal} grows them normally.
     */
    private static boolean matchesTag(Block block, int meta, String registryName, String tag) {
        if (tag == null) {
            return false;
        }
        String trimmed = tag.trim();
        if (trimmed.isEmpty()) {
            return false;
        }

        if ("cropsnh:crops".equals(trimmed)) {
            return isCropsNHLoaded() && CropsNHCompat.isCropStickBlock(block);
        }

        if ("minecraft:fruits".equals(trimmed) || "fruits".equals(trimmed)) {
            return isFruitBlock(block);
        }

        if ("minecraft:crops".equals(trimmed) || "crops".equals(trimmed)) {
            if (block instanceof BlockCrops || classNameContains(block, "crop")
                || isFruitBlock(block)
                || (isCropsNHLoaded() && CropsNHCompat.isCropStickBlock(block))) {
                return true;
            }
            for (int i = 0; i < CROP_ORE_NAMES.length; i++) {
                if (matchesOreDictionary(block, meta, CROP_ORE_NAMES[i])) {
                    return true;
                }
            }
            return false;
        }

        if ("minecraft:saplings".equals(trimmed) || "saplings".equals(trimmed)) {
            if (block instanceof BlockSapling || classNameContains(block, "sapling")) {
                return true;
            }
            return matchesOreDictionary(block, meta, "treeSapling");
        }

        return matchesOreDictionary(block, meta, trimmed);
    }

    /**
     * Whether a block is a fruit hanging on a tree.
     * <p>
     * 1.7.10 gives no way to ask this: HarvestCraft's fruit is a plain {@code Block} with no
     * interface, no Ore Dictionary entry and no shared base class beyond {@code Block}. The
     * class name is the only signal available, and it is the same heuristic already used for
     * crops and saplings above. It catches both {@code BlockPamFruit} (the hanging fruit) and
     * {@code BlockPamFruitingLog} (cinnamon, maple, paperbark).
     */
    private static boolean isFruitBlock(Block block) {
        return classNameContains(block, "fruit");
    }

    /**
     * Checks the simple class name of a block, ignoring case.
     * <p>
     * Some 1.7.10 mods cannot extend {@code BlockCrops} or {@code BlockSapling} because they
     * need another base class, so a class-name check catches those. It is a heuristic, but a
     * conservative one: it only ever runs inside the two pseudo-tags above, never for the
     * explicit {@code Block-List}.
     */
    private static boolean classNameContains(Block block, String needle) {
        String name = block.getClass()
            .getSimpleName();
        return name.toLowerCase()
            .contains(needle);
    }

    private static boolean matchesOreDictionary(Block block, int meta, String oreName) {
        if (!OreDictionary.doesOreNameExist(oreName)) {
            return false;
        }

        Item item = Item.getItemFromBlock(block);
        if (item == null) {
            return false;
        }

        ArrayList<ItemStack> ores = OreDictionary.getOres(oreName);
        for (int i = 0; i < ores.size(); i++) {
            ItemStack ore = ores.get(i);
            if (ore == null || ore.getItem() != item) {
                continue;
            }
            if (ore.getItemDamage() == WILDCARD || ore.getItemDamage() == meta) {
                return true;
            }
        }

        return false;
    }

    /**
     * Applies one Bone Meal effect to a single block.
     * <p>
     * Upstream applied the effect first and only then looked at the inventory, so running dry
     * still fertilised for free. Here the caller checks the inventory first (once per scan, so
     * the player is warned once), and the Bone Meal is only consumed when the effect actually
     * fired, so it is never wasted either.
     */
    private static void mealLocation(World world, EntityPlayer player, int x, int y, int z) {
        if (!boneMealEffect(world, player, x, y, z)) {
            return;
        }

        world.playAuxSFX(2005, x, y, z, 0);
        drainHunger(player);

        if (MainConfig.isUseInventoryBoneMeal()) {
            consumeBoneMeal(player);
        }
    }

    /**
     * Sends a localised message to the player.
     * <p>
     * {@code EntityPlayerMP#addChatMessage} dereferences the net handler without a null check,
     * which throws for players that are not fully connected yet (and for fake players), so the
     * handler is verified first.
     */
    private static void sendMessage(EntityPlayer player, String translationKey) {
        if (!(player instanceof EntityPlayerMP)) {
            return;
        }
        ClientLocaleMessenger.sendMessage((EntityPlayerMP) player, translationKey);
    }

    private static boolean boneMealEffect(World world, EntityPlayer player, int x, int y, int z) {
        if (isCropsNHLoaded() && CropsNHCompat.isCropStickTile(world, x, y, z)) {
            return MainConfig.isCropsNHEnabled() && CropsNHCompat.applySneakEffect(world, x, y, z);
        }
        // applyBonemeal() decrements the passed stack on success, so hand it a throwaway copy.
        ItemStack stack = BONE_MEAL_STACK.copy();
        return ItemDye.applyBonemeal(stack, world, x, y, z, player);
    }

    private static boolean hasBoneMeal(EntityPlayer player) {
        return player.inventory.hasItemStack(BONE_MEAL_STACK);
    }

    private static void consumeBoneMeal(EntityPlayer player) {
        for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack == null || !stack.isItemEqual(BONE_MEAL_STACK)) {
                continue;
            }
            player.inventory.decrStackSize(slot, 1);
            return;
        }
    }

    /**
     * Drains hunger when an effect was applied.
     * <p>
     * Upstream computes {@code remove = foodLevel - 1} and only applies it while
     * {@code !food.needsFood()}, i.e. only at a full hunger bar. That quirk is preserved here.
     * 1.7.10's {@code FoodStats#setFoodLevel} is client only, so the same result is produced by
     * feeding {@code addStats} a negative amount.
     */
    private static void drainHunger(EntityPlayer player) {
        if (!MainConfig.isRemoveHunger()) {
            return;
        }

        FoodStats food = player.getFoodStats();
        int foodLevel = food.getFoodLevel();
        int remove = foodLevel - 1;
        if (foodLevel <= remove || remove <= 0 || food.needFood()) {
            return;
        }
        // Same "sometimes skip" gate as upstream.
        if (Math.random() < (Math.random() / 75.0D)) {
            return;
        }
        food.addStats(remove - foodLevel, 0.0F);
    }

    private static int floor(double value) {
        int i = (int) value;
        return value < (double) i ? i - 1 : i;
    }
}
