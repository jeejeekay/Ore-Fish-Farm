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
        if (hook.getTags().contains(OreFishingHook.VANILLA_TAG)) return null;
        Player player = hook.getPlayerOwner();
        if (player == null) return null;
        ItemStack rod = rodOf(player);
        ItemStack piece = IGoByJake.orefishfarm.tackle.Tackle.get(rod);
        boolean lava = piece.is(IGoByJake.orefishfarm.tackle.Tackle.LAVA_TACKLE), voidOk = piece.is(IGoByJake.orefishfarm.tackle.Tackle.VOID_TACKLE);
        if (!lava && !voidOk) return null;
        int lure = (int) (EnchantmentHelper.getFishingTimeReduction(level, rod, player) * 20F); // ticks off the wait (Lure), as vanilla
        int luck = EnchantmentHelper.getFishingLuckBonus(level, rod, player);
        LOGGER.debug("{} cast with {} tackle in {} from y {}", player.getName().getString(), lava ? "lava" : "void",
                entity.level().dimension().location(), player.getY());
        return new OreFishingHook(player, hook, luck, lure, lava, voidOk);
    }

    /** The rod being cast: main hand first, like vanilla. */
    private static ItemStack rodOf(Player player) {
        ItemStack main = player.getMainHandItem();
        if (IGoByJake.orefishfarm.platform.Platform.get().isFishingRod(main)) return main;
        ItemStack off = player.getOffhandItem();
        return IGoByJake.orefishfarm.platform.Platform.get().isFishingRod(off) ? off : ItemStack.EMPTY;
    }
}
