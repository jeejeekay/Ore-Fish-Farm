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
 * A fish caught alive without a bucket for it (config catchAlive) comes out of the water as the living mob, lobbed
 * high in a comical arc that comes down on the angler, and lands as a mob to be bucketed. This works for every fish
 * whose bucket holds a mob (cod, salmon, this mod's fish, other mods' fish). It takes no fall damage on the way.
 * <p>The catch is marked in the loot; the item entity the bobber makes for it is swapped for the mob as it joins the
 * world (Forge: EntityJoinLevelEvent; Fabric: ServerLevelMixin). The lava and void bobber flings it itself. The mob is
 * the one its bucket would let out, so it is made by the bucket's own code. While it flies, {@link #tick} gives it
 * the lob's speed at the start of every tick, so it follows the arc exactly and lands at the angler's feet.
 */
public final class LiveCatch {
    private LiveCatch() {}

    public static final String TAG = "OreFishFlying";

    /** Ticks a flight can last, and ticks after landing it still takes no fall damage. */
    private static final int MAX_FLIGHT = 120, GRACE = 10;

    /** Gravity of the lob (a mob's own), so it goes up high and comes down on the angler: plainly a fish flung out. */
    private static final double GRAVITY = 0.08D;

    private static final class Flight {
        Vec3 speed;
        int age, landed = -1;
        /** Ticks the lob takes to come down at the angler. */
        final int time;

        Flight(Vec3 speed, int time) {
            this.speed = speed;
            this.time = time;
        }
    }

    private static final Map<Entity, Flight> FLYING = new WeakHashMap<>();

    /** The mob a bucket lets out, caught as it joins the world. */
    @Nullable private static Entity captured;
    private static boolean capturing;

    public static void mark(ItemStack stack) {
        IGoByJake.orefishfarm.data.StackData.edit(stack, t -> t.putBoolean(TAG, true));
    }

    public static boolean marked(ItemStack stack) {
        CompoundTag t = IGoByJake.orefishfarm.data.StackData.get(stack);
        return t != null && t.getBooleanOr(TAG, false);
    }

    /** Takes the mark and the stats off: a catch that stays an item is dead, an ordinary fish item. */
    public static void unmark(ItemStack stack) {
        IGoByJake.orefishfarm.data.StackData.edit(stack, t -> {
            t.remove(TAG);
            t.remove(FishGenes.KEY);
        });
    }

    /** Whether this fish's bucket holds a living mob. */
    public static boolean hasMob(FishData.Fish f) {
        return FishData.bucketOf(f).getItem() instanceof MobBucketItem;
    }

    /** Ticks of flight from {@code from} to {@code to}: longer for longer throws, so the lob stays high. */
    static int flightTime(Vec3 from, Vec3 to) {
        double d = Math.sqrt((to.x - from.x) * (to.x - from.x) + (to.z - from.z) * (to.z - from.z));
        return (int) Math.max(18, Math.min(44, Math.round(16 + d * 1.4)));
    }

    /** The starting speed of a lob that comes down at {@code to} after {@code time} ticks (no drag, GRAVITY a tick). */
    static Vec3 lob(Vec3 from, Vec3 to, int time) {
        return new Vec3((to.x - from.x) / time, (to.y - from.y) / time + GRAVITY * (time - 1) / 2D, (to.z - from.z) / time);
    }

    public static boolean flying(Entity e) {
        Flight f = FLYING.get(e);
        return f != null && f.landed < 0;
    }

    /**
     * Each fish in this marked stack as a flying mob at {@code pos} with this speed. Returns true if all became
     * mobs; what didn't is left in the stack, unmarked.
     */
    public static boolean fling(ServerLevel level, ItemStack stack, Vec3 pos, Vec3 target) {
        int time = flightTime(pos, target);
        Vec3 speed = lob(pos, target, time);
        while (!stack.isEmpty()) {
            Entity e = release(level, stack, pos);
            if (e == null) break;
            e.snapTo(pos.x, pos.y, pos.z, e.getYRot(), 0F);
            e.setDeltaMovement(speed);
            e.fallDistance = 0F;
            FLYING.put(e, new Flight(speed, time));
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
        FishGenes.copyData(fish, bucket); // its stats and genes only, not the mark
        FishBucketItem.setHabitat(bucket, FishData.habitats(f).isEmpty() ? null : FishData.habitats(f).get(0));
        return releaseBucket(level, bucket, BlockPos.containing(pos));
    }

    /** The mob in this bucket let out at this block, or null if it holds none. */
    @Nullable
    public static Entity releaseBucket(ServerLevel level, ItemStack bucket, BlockPos at) {
        if (!(bucket.getItem() instanceof MobBucketItem mb)) return null;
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
        if (fling(level, stack, item.position(), target(level, item))) return true;
        item.setItem(stack); // the rest stays an item
        return false;
    }

    /**
     * Where a caught item was flying to: the nearest player (the angler, at whom vanilla aims the catch), else
     * where its speed points (vanilla gives a tenth of the distance as speed).
     */
    private static Vec3 target(ServerLevel level, ItemEntity item) {
        net.minecraft.world.entity.player.Player p = level.getNearestPlayer(item, 64D);
        if (p != null) return p.position();
        Vec3 v = item.getDeltaMovement();
        return item.position().add(v.x * 10D, 0D, v.z * 10D);
    }

    /** Start of each server level tick: flying fish get the item's speed for this tick; landed ones are let go. */
    public static void tick(ServerLevel level) {
        FishGenes.ensureInventories(level);
        FishingEvents.acidCasts(level);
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
            // It starts in the water: liquid only ends the flight on the way down, after the top of the arc.
            boolean falling = f.age > f.time / 2;
            if (f.age > 2 && (e.onGround() || e.horizontalCollision || falling && (e.isInWater() || e.isInLava())) || ++f.age > MAX_FLIGHT) {
                f.landed = 0;
                continue;
            }
            // The mob moves by this speed this tick; its own gravity and drag act after the move and are replaced
            // next tick, so it follows the lob exactly.
            e.setDeltaMovement(f.speed);
            e.syncVelocity = true;
            f.speed = f.speed.add(0, -GRAVITY, 0);
        }
    }
}
