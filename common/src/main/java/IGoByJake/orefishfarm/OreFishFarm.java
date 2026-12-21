package IGoByJake.orefishfarm;

/**
 * Jake's Ore Fish Farm: ore fish you keep in tanks. Fish in a Fish Tank eat fish food and, every bite, may drop
 * their product (scales, teeth). With breeding on, pairs sometimes make a new fish. Power fish (the Cuprum Eel)
 * can run a tank in power mode and make energy. Each live fish has stats and genes (see FishGenes). Fish,
 * foods, crossbreeds and gene colours are datapack files (see FishData).
 *
 * <p>The shared part of the mod: each loader's entry point (forge/, neoforge/ or fabric/) calls {@link #init()} first,
 * then hooks the loader's events up to the handlers in here.
 */
public final class OreFishFarm {
    public static final String MODID = "orefishfarm";

    private OreFishFarm() {}

    /** Registers everything and reads the config. Call once, from the loader's entry point. */
    public static void init() {
        Config.load();
        IGoByJake.orefishfarm.voidliquid.VoidLiquid.init();
        Registry.init();
        Network.register();
    }

    public static net.minecraft.resources.ResourceLocation id(String path) {
        return new net.minecraft.resources.ResourceLocation(MODID, path);
    }
}
