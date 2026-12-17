package IGoByJake.orefishfarm.fishing;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;

/**
 * Lava and void fishing come from tackle: when a vanilla bobber is cast from any rod whose tackle piece is in
 * {@code #orefishfarm:lava_tackle} or {@code #orefishfarm:void_tackle}, it is swapped for an {@link OreFishingHook},
 * which fishes only that environment (not water). Any mod's tackle can be added to the tags.
 */
public final class FishingEvents {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    private FishingEvents() {}

    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.getEntity().getClass() != FishingHook.class) return;
        FishingHook hook = (FishingHook) event.getEntity();
        if (hook.getPersistentData().getBoolean(OreFishingHook.VANILLA_TAG)) return;
        Player player = hook.getPlayerOwner();
        if (player == null) return;
        ItemStack rod = rodOf(player);
        ItemStack piece = IGoByJake.orefishfarm.tackle.Tackle.get(rod);
        boolean lava = piece.is(IGoByJake.orefishfarm.tackle.Tackle.LAVA_TACKLE), voidOk = piece.is(IGoByJake.orefishfarm.tackle.Tackle.VOID_TACKLE);
        if (!lava && !voidOk) return;
        event.setCanceled(true);
        int lure = EnchantmentHelper.getFishingSpeedBonus(rod);
        int luck = EnchantmentHelper.getFishingLuckBonus(rod);
        event.getLevel().addFreshEntity(new OreFishingHook(player, hook, luck, lure, lava, voidOk));
        LOGGER.debug("{} cast with {} tackle in {} from y {}", player.getName().getString(), lava ? "lava" : "void",
                event.getLevel().dimension().location(), player.getY());
    }

    /** The rod being cast: main hand first, like vanilla. */
    private static ItemStack rodOf(Player player) {
        ItemStack main = player.getMainHandItem();
        if (main.canPerformAction(ToolActions.FISHING_ROD_CAST)) return main;
        ItemStack off = player.getOffhandItem();
        return off.canPerformAction(ToolActions.FISHING_ROD_CAST) ? off : ItemStack.EMPTY;
    }
}
