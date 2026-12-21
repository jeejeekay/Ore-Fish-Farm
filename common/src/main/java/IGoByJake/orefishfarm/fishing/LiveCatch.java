package IGoByJake.orefishfarm.fishing;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.FishItem;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.entity.OreFish;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A fish caught alive without a bucket for it (config catchAlive) comes out of the water as the living mob, on the
 * arc the item would have flown to the angler, and lands as a mob to be bucketed. It takes no fall damage on the way.
 * The catch is marked in the loot; the item entity the bobber makes for it is swapped for the mob as it joins the
 * world (Forge: EntityJoinLevelEvent; Fabric: ServerLevelMixin). The lava and void bobber flings it itself.
 */
public final class LiveCatch {
    private LiveCatch() {}

    public static final String TAG = "OreFishFlying";

    public static void mark(ItemStack stack) {
        stack.getOrCreateTag().putBoolean(TAG, true);
    }

    public static boolean marked(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().getBoolean(TAG);
    }

    /** Takes the mark off (a catch that stays an item is an ordinary live fish item). */
    public static void unmark(ItemStack stack) {
        CompoundTag t = stack.getTag();
        if (t == null) return;
        t.remove(TAG);
        if (t.isEmpty()) stack.setTag(null);
    }

    /** The speed vanilla gives a caught item at {@code from} so it lands at the angler's feet. */
    public static Vec3 arc(Vec3 from, Entity angler) {
        double dx = angler.getX() - from.x, dy = angler.getY() - from.y, dz = angler.getZ() - from.z;
        return new Vec3(dx * 0.1D, dy * 0.1D + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08D, dz * 0.1D);
    }

    /**
     * Each fish in this marked stack as a flying mob at {@code pos} with this speed. Returns true if all became
     * mobs; what didn't is left in the stack, unmarked.
     */
    public static boolean fling(ServerLevel level, ItemStack stack, Vec3 pos, Vec3 speed) {
        while (!stack.isEmpty() && FishData.fish(stack) != null) {
            ItemStack bucket = FishItem.bucketUp(stack, FishData.habitats(FishData.fish(stack)).get(0));
            unmark(bucket);
            Entity e = FishBucketItem.release(level, bucket, BlockPos.containing(pos));
            if (e == null) break;
            e.moveTo(pos.x, pos.y, pos.z, e.getYRot(), 0F);
            e.setDeltaMovement(speed);
            if (e instanceof OreFish fish) fish.startFlight();
            stack.shrink(1);
        }
        if (stack.isEmpty()) return true;
        unmark(stack);
        return false;
    }

    /** A marked catch's item entity joining the world: true if it was swapped for the mob (don't add the item). */
    public static boolean replaceItem(@Nullable Entity entity) {
        if (!(entity instanceof ItemEntity item) || !(entity.level() instanceof ServerLevel level) || !marked(item.getItem())) return false;
        ItemStack stack = item.getItem().copy();
        boolean all = fling(level, stack, item.position(), item.getDeltaMovement());
        if (all) return true;
        item.setItem(stack); // the rest stays an item, a live fish item
        return false;
    }
}
