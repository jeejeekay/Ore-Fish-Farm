package IGoByJake.orefishfarm.fishing;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Lava and void fishing come from tackle: when a vanilla bobber is cast from any rod whose tackle piece is in
 * {@code #orefishfarm:lava_tackle} or {@code #orefishfarm:void_tackle}, it is swapped for an {@link OreFishingHook},
 * which fishes only that environment (not water). Any mod's tackle can be added to the tags.
 */
public final class FishingEvents {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    private FishingEvents() {}

    /**
     * A bobber is about to join the world: if it is a vanilla one cast from a rod with lava or void tackle, returns our
     * bobber to add instead (the loader then cancels the vanilla one); else null.
     */
    @org.jetbrains.annotations.Nullable
    public static OreFishingHook replaceHook(net.minecraft.world.entity.Entity entity) {
        if (!(entity.level() instanceof net.minecraft.server.level.ServerLevel level) || entity.getClass() != FishingHook.class) return null;
        FishingHook hook = (FishingHook) entity;
        if (hook.entityTags().contains(OreFishingHook.VANILLA_TAG)) return null;
        Player player = hook.getPlayerOwner();
        if (player == null) return null;
        ItemStack rod = rodOf(player);
        ItemStack piece = IGoByJake.orefishfarm.tackle.Tackle.get(rod);
        boolean lava = piece.is(IGoByJake.orefishfarm.tackle.Tackle.LAVA_TACKLE), voidOk = piece.is(IGoByJake.orefishfarm.tackle.Tackle.VOID_TACKLE);
        if (!lava && !voidOk) return null;
        int lure = (int) (EnchantmentHelper.getFishingTimeReduction(level, rod, player) * 20F); // ticks off the wait (Lure), as vanilla
        int luck = EnchantmentHelper.getFishingLuckBonus(level, rod, player);
        LOGGER.debug("{} cast with {} tackle in {} from y {}", player.getName().getString(), lava ? "lava" : "void",
                entity.level().dimension().identifier(), player.getY());
        return new OreFishingHook(player, hook, luck, lure, lava, voidOk);
    }

    /**
     * Vanilla bobbers don't float in Alex's Caves' acid: one that lands in it is swapped for ours, which does and fishes
     * it. Any rod, any dimension (lava and void tackle still only fish their own). Checked once a tick per angler.
     */
    public static void acidCasts(net.minecraft.server.level.ServerLevel level) {
        if (!IGoByJake.orefishfarm.Metals.ALEXS_CAVES) return;
        for (Player player : level.players()) {
            FishingHook hook = player.fishing;
            if (hook == null || hook.getClass() != FishingHook.class || hook.isRemoved()) continue;
            if (!OreFishingHook.isAcid(level.getFluidState(hook.blockPosition()))) continue;
            ItemStack rod = rodOf(player);
            int luck = EnchantmentHelper.getFishingLuckBonus(level, rod, player), lure = (int) (EnchantmentHelper.getFishingTimeReduction(level, rod, player) * 20F);
            hook.discard(); // first: letting go of the old bobber clears the player's line
            level.addFreshEntity(OreFishingHook.inAcid(player, hook, luck, lure));
        }
    }

    /** The rod being cast: main hand first, like vanilla. */
    private static ItemStack rodOf(Player player) {
        ItemStack main = player.getMainHandItem();
        if (IGoByJake.orefishfarm.platform.Platform.get().isFishingRod(main)) return main;
        ItemStack off = player.getOffhandItem();
        return IGoByJake.orefishfarm.platform.Platform.get().isFishingRod(off) ? off : ItemStack.EMPTY;
    }
}
