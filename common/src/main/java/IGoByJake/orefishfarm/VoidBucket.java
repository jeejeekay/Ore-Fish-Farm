package IGoByJake.orefishfarm;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Void Bucket: the void habitat's bucket (void fish are caught alive in it and scooped out of tanks with it,
 * and it turns a tank into a void tank). It holds no liquid and can't be poured out. You get one by aiming an
 * empty bucket straight down into the void, with nothing below you all the way to the bottom of the world.
 */
public final class VoidBucket {
    private VoidBucket() {}

    public static Item.Properties properties() {
        return new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1);
    }

    /** An empty bucket aimed into the void comes back as a Void Bucket. Returns the result when it does (the loader then cancels the normal use), else null. */
    @Nullable
    public static InteractionResult useItem(Player player, Level level, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.BUCKET)) return null;
        if (!aimsIntoVoid(level, player)) return null;
        if (!level.isClientSide) {
            ItemStack filled = ItemUtils.createFilledResult(held, player, new ItemStack(Registry.VOID_BUCKET.get()));
            player.setItemInHand(hand, filled);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1F, 0.6F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.4F, 0.5F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * The player looks well downwards (at least 45 degrees) and nothing is in the way, blocks or liquids, all the
     * way to the bottom of the world. Every chunk along the way must already be loaded.
     */
    static boolean aimsIntoVoid(Level level, Player player) {
        Vec3 look = player.getLookAngle();
        if (look.y > -0.7) return false;
        Vec3 eye = player.getEyePosition();
        double drop = eye.y - (level.getMinBuildHeight() - 1);
        if (drop <= 0) return true;
        Vec3 end = eye.add(look.scale(drop / -look.y));
        for (double t = 0; t <= 1.0001; t += 16.0 / Math.max(16.0, eye.distanceTo(end))) {
            Vec3 p = eye.lerp(end, Math.min(1, t));
            if (!level.hasChunkAt(BlockPos.containing(p))) return false;
        }
        if (!level.hasChunkAt(BlockPos.containing(end))) return false;
        HitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        return hit.getType() == HitResult.Type.MISS;
    }
}
