package IGoByJake.orefishfarm.entity;

import IGoByJake.orefishfarm.Config;
import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.data.FishGenes;
import IGoByJake.orefishfarm.fishing.LiveCatch;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import org.jetbrains.annotations.Nullable;

/**
 * Fish left on the floor when their tank or pipe is broken: they flop out alive, with much more air than a fish on land
 * usually has (config strandedSeconds), and their habitat's bucket picks them up, stats and all.
 */
public final class Stranded {
    private Stranded() {}

    /** Other mobs (a cod) have nowhere to keep stats: they go along in a tag of this name, which is saved with the mob. */
    private static final String STATS = "orefishfarm_stats:";

    /** Lets a live fish of a tank or pipe out at pos. One with no mob of its own drops as a plain fish item. */
    public static void letOut(ServerLevel level, BlockPos pos, ItemStack fish) {
        if (fish.isEmpty() || !level.isLoaded(pos)) return;
        BlockPos at = free(level, pos);
        Entity e = null;
        FishData.Fish f = FishData.fish(fish);
        if (f != null) {
            ItemStack bucket = FishData.scooped(fish);
            FishBucketItem.setHabitat(bucket, f.habitat());
            e = LiveCatch.releaseBucket(level, bucket, at);
            if (e != null && !(e instanceof OreFish) && FishGenes.has(bucket))
                e.addTag(STATS + IGoByJake.orefishfarm.data.StackData.get(bucket).getCompoundOrEmpty(FishGenes.KEY));
        }
        if (e == null) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, FishData.isLive(fish) ? FishData.deadItem(fish) : fish);
            return;
        }
        e.snapTo(at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        e.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.12, 0.2, (level.getRandom().nextDouble() - 0.5) * 0.12);
        // Out of water a fish loses 1 air a tick, and suffocates once it has none.
        e.setAirSupply(Config.STRANDED_SECONDS.get() * 20);
    }

    /** pos, or if a block fills it (a pipe still standing) an open block beside it. */
    private static BlockPos free(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return pos;
        for (Direction d : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN}) {
            BlockPos n = pos.relative(d);
            if (level.isLoaded(n) && level.getBlockState(n).getCollisionShape(level, n).isEmpty()) return n;
        }
        return pos;
    }

    @Nullable
    private static CompoundTag stats(Entity e) {
        for (String t : e.entityTags()) {
            if (!t.startsWith(STATS)) continue;
            try {
                return TagParser.parseCompoundFully(t.substring(STATS.length()));
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException bad) {
                return null;
            }
        }
        return null;
    }

    /** Right-click on a mob, before the mob's own: a let-out cod goes into the bucket with its stats. Null = not ours. */
    @Nullable
    public static InteractionResult interact(Player player, Entity e, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp) || player.isSpectator() || !(e instanceof LivingEntity mob) || !mob.isAlive() || !(e instanceof Bucketable b)) return null;
        CompoundTag stats = stats(e);
        if (stats == null) return null;
        ItemStack held = player.getItemInHand(hand), bucket = b.getBucketItemStack();
        Identifier into = FishData.scoopHabitat(bucket, held);
        if (into == null) return null;
        b.saveToBucketTag(bucket);
        IGoByJake.orefishfarm.data.StackData.edit(bucket, t -> t.put(FishGenes.KEY, stats));
        FishBucketItem.setHabitat(bucket, into);
        mob.playSound(b.getPickupSound(), 1F, 1F);
        player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, bucket, false));
        CriteriaTriggers.FILLED_BUCKET.trigger(sp, bucket);
        mob.discard();
        return InteractionResult.SUCCESS;
    }
}
