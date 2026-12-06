package net.qubikstudios.sneakytreegrowing;

import net.qubikstudios.sneakytreegrowing.config.AllowedBlockListConfig;
import net.qubikstudios.sneakytreegrowing.config.MainConfig;
import net.qubikstudios.sneakytreegrowing.functions.ClientLocaleMessenger;
import net.qubikstudios.sneakytreegrowing.functions.PlayerTickListener;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/**
 * Sneaky Tree Growing, ported to Minecraft 1.7.10.
 * <p>
 * Sneak near growable blocks to slowly fertilise everything around you. Ported from the
 * 1.19 Forge version of {@code Qubik-Studios/Sneaky-Tree-Growing}.
 */
@Mod(
    modid = SneakyTreeGrowingMod.MODID,
    name = SneakyTreeGrowingMod.NAME,
    version = SneakyTreeGrowingMod.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*")
public final class SneakyTreeGrowingMod {

    public static final String MODID = "sneaky_tree_growing";
    public static final String NAME = "Sneaky Tree Growing";
    public static final String VERSION = Tags.VERSION;

    @Mod.Instance(MODID)
    public static SneakyTreeGrowingMod instance;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MainConfig.init(event);
        AllowedBlockListConfig.init(event);
        event.getModLog()
            .info("Sneaky Tree Growing {} loading for Minecraft 1.7.10", VERSION);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientLocaleMessenger.init();
        // 1.7.10 has no @Mod.EventBusSubscriber, so the listener is registered by hand.
        // TickEvent lives on FML's own bus, NOT on MinecraftForge.EVENT_BUS: registering the
        // player tick listener on the Forge bus silently never fires.
        FMLCommonHandler.instance()
            .bus()
            .register(new PlayerTickListener());
    }
}
