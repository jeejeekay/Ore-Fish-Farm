package IGoByJake.orefishfarm.fishing;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.data.FishGenes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A fish caught alive without a bucket for it (config catchAlive) comes out of the water as the living mob, on the
 * arc the item would have flown to the angler, and lands as a mob to be bucketed. This works for every fish whose
 * bucket holds a mob (cod, salmon, this mod's fish, other mods' fish). It takes no fall damage on the way.
 * <p>The catch is marked in the loot; the item entity the bobber makes for it is swapped for the mob as it joins the
 * world (Forge: EntityJoinLevelEvent; Fabric: ServerLevelMixin). The lava and void bobber flings it itself. The mob is
 * the one its bucket would let out, so it is made by the bucket's own code. While it flies, {@link #tick} gives it
 * the item's speed at the start of every tick (item gravity and drag), so it follows the item's arc exactly.
 */
public final class LiveCatch {
    private LiveCatch() {}

    public static final String TAG = "OreFishFlying";

    /** Ticks a flight can last, and ticks after landing it still takes no fall damage. */
    private static final int MAX_FLIGHT = 200, GRACE = 10;

    private static final class Flight {
        Vec3 speed;
        int age, landed = -1;

        Flight(Vec3 speed) {
            this.speed = speed;
        }
    }

    private static final Map<Entity, Flight> FLYING = new WeakHashMap<>();

    /** The mob a bucket lets out, caught as it joins the world. */
    @Nullable private static Entity captured;
    private static boolean capturing;

    public static void mark(ItemStack stack) {
        stack.getOrCreateTag().putBoolean(TAG, true);
    }

    public static boolean marked(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().getBoolean(TAG);
    }

    /** Takes the mark and the stats off: a catch that stays an item is dead, an ordinary fish item. */
    public static void unmark(ItemStack stack) {
        CompoundTag t = stack.getTag();
        if (t == null) return;
        t.remove(TAG);
        t.remove(FishGenes.KEY);
        if (t.isEmpty()) stack.setTag(null);
    }

    /** Whether this fish's bucket holds a living mob. */
    public static boolean hasMob(FishData.Fish f) {
        return FishData.bucketOf(f).getItem() instanceof MobBucketItem;
    }

    /** The speed vanilla gives a caught item at {@code from} so it lands at the angler's feet. */
    public static Vec3 arc(Vec3 from, Entity angler) {
        double dx = angler.getX() - from.x, dy = angler.getY() - from.y, dz = angler.getZ() - from.z;
        return new Vec3(dx * 0.1D, dy * 0.1D + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08D, dz * 0.1D);
    }

    public static boolean flying(Entity e) {
        Flight f = FLYING.get(e);
        return f != null && f.landed < 0;
    }

    /**
     * Each fish in this marked stack as a flying mob at {@code pos} with this speed. Returns true if all became
     * mobs; what didn't is left in the stack, unmarked.
     */
    public static boolean fling(ServerLevel level, ItemStack stack, Vec3 pos, Vec3 speed) {
        while (!stack.isEmpty()) {
            Entity e = release(level, stack, pos);
            if (e == null) break;
            e.moveTo(pos.x, pos.y, pos.z, e.getYRot(), 0F);
            e.setDeltaMovement(speed);
            e.fallDistance = 0F;
            FLYING.put(e, new Flight(speed));
            stack.shrink(1);
        }
        if (stack.isEmpty()) return true;
        unmark(stack);
        return false;
    }

    /** One fish of the stack let out of its bucket at pos: the mob that bucket makes, with the fish's stats. */
    @Nullable
    private static Entity release(ServerLevel level, ItemStack fish, Vec3 pos) {
        FishData.Fish f = FishData.fish(fish);
        if (f == null) return null;
        ItemStack bucket = FishData.bucketOf(f);
        if (!(bucket.getItem() instanceof MobBucketItem mb)) return null;
        FishGenes.copyData(fish, bucket);
        unmark(bucket);
        FishBucketItem.setHabitat(bucket, FishData.habitats(f).isEmpty() ? null : FishData.habitats(f).get(0));
        BlockPos at = BlockPos.containing(pos);
        if (mb instanceof FishBucketItem) return FishBucketItem.release(level, bucket, at);
        captured = null;
        capturing = true;
        try {
            mb.checkExtraContent(null, level, bucket, at);
        } finally {
            capturing = false;
        }
        Entity e = captured;
        captured = null;
        return e;
    }

    /**
     * Every entity joining a server level passes here: a marked catch's item entity is swapped for the mob (true =
     * don't add the item). Also notes the mob a bucket lets out while {@link #release} asks for it.
     */
    public static boolean replaceItem(@Nullable Entity entity) {
        if (entity == null) return false;
        if (capturing && captured == null && !(entity instanceof ItemEntity)) {
            captured = entity;
            return false;
        }
        if (!(entity instanceof ItemEntity item) || !(entity.level() instanceof ServerLevel level) || !marked(item.getItem())) return false;
        ItemStack stack = item.getItem().copy();
        if (fling(level, stack, item.position(), item.getDeltaMovement())) return true;
        item.setItem(stack); // the rest stays an item
        return false;
    }

    /** Start of each server level tick: flying fish get the item's speed for this tick; landed ones are let go. */
    public static void tick(ServerLevel level) {
        FishGenes.ensureInventories(level);
        if (FLYING.isEmpty()) return;
        for (Iterator<Map.Entry<Entity, Flight>> it = FLYING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Entity, Flight> en = it.next();
            Entity e = en.getKey();
            Flight f = en.getValue();
            if (e.level() != level) continue;
            if (e.isRemoved()) {
                it.remove();
                continue;
            }
            e.fallDistance = 0F;
            if (f.landed >= 0) {
                if (++f.landed > GRACE) it.remove();
                continue;
            }
            if (f.age > 0 && (e.onGround() || e.isInWater() || e.isInLava() || e.horizontalCollision) || ++f.age > MAX_FLIGHT) {
                f.landed = 0;
                continue;
            }
            // An item's tick: gravity, move, drag. The mob moves by this speed; its own gravity and drag act after
            // the move and are replaced next tick.
            Vec3 v = f.speed.add(0, -0.04D, 0);
            e.setDeltaMovement(v);
            e.hurtMarked = true;
            f.speed = v.scale(0.98D);
        }
    }
}
