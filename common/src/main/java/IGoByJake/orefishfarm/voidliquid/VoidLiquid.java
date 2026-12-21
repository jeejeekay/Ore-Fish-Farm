package IGoByJake.orefishfarm.voidliquid;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import IGoByJake.orefishfarm.platform.Platform;
import IGoByJake.orefishfarm.platform.Reg;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

import java.util.function.Supplier;

/**
 * Void Liquid: the void, scooped up. You get the first Void Bucket by aiming an empty bucket straight down into the
 * void (nothing below you all the way to the bottom of the world); after that, void liquid can be bucketed like
 * any other liquid. It spreads 2 blocks, and anything alive in it is hurt exactly like the void hurts (4 a tick,
 * through armor). Creative and spectator players and void fish (the Pearl-eye) are left alone. The Void Bucket is the void habitat's bucket.
 */
public final class VoidLiquid {
    /** The void liquid's parts. Each loader registers its own fluid classes (Forge's need a fluid type, Fabric's not). */
    public record Parts(Reg<? extends FlowingFluid> source, Reg<? extends FlowingFluid> flowing, Reg<? extends LiquidBlock> block, Reg<? extends Item> bucket) {}

    private static final Parts PARTS = Platform.get().registerVoidLiquid();
    public static final Supplier<FlowingFluid> SOURCE = () -> PARTS.source().get();
    public static final Supplier<FlowingFluid> FLOWING = () -> PARTS.flowing().get();
    public static final Supplier<LiquidBlock> BLOCK = () -> PARTS.block().get();
    public static final Supplier<Item> BUCKET = () -> PARTS.bucket().get();

    /** How it flows (both loaders): levels drop 3 a block from a source (8 -> 5 -> 2), so it reaches 2 blocks out. */
    public static final int LEVEL_DECREASE = 3, SLOPE_DISTANCE = 2, TICK_RATE = 10;
    public static final float EXPLOSION_RESISTANCE = 100F;

    public static BlockBehaviour.Properties blockProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).replaceable().noCollission().strength(100F)
                .pushReaction(PushReaction.DESTROY).noLootTable().liquid();
    }

    public static Item.Properties bucketProperties() {
        return new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1);
    }

    /** Loads this class, which registers the parts (called from OreFishFarm.init). */
    public static void init() {
    }

    public static boolean isVoid(FluidState f) {
        return !f.isEmpty() && (f.getType() == SOURCE.get() || f.getType() == FLOWING.get());
    }

    /** Whether any of the entity's box is in void liquid (as deep as the liquid stands in each block). */
    public static boolean isIn(Entity e) {
        AABB box = e.getBoundingBox().deflate(0.001D);
        Level level = e.level();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = (int) Math.floor(box.minX); x < Math.ceil(box.maxX); x++) {
            for (int y = (int) Math.floor(box.minY); y < Math.ceil(box.maxY); y++) {
                for (int z = (int) Math.floor(box.minZ); z < Math.ceil(box.maxZ); z++) {
                    FluidState f = level.getFluidState(p.set(x, y, z));
                    if (isVoid(f) && y + f.getHeight(level, p) >= box.minY) return true;
                }
            }
        }
        return false;
    }

    /** Living things in void liquid take the void's damage. */
    public static void livingTick(LivingEntity e) {
        if (e.level().isClientSide || !isIn(e)) return;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        if (e instanceof IGoByJake.orefishfarm.entity.OreFish fish && fish.voidFish()) return; // void fish live in it
        e.hurt(e.damageSources().fellOutOfWorld(), 4.0F);
    }

    /** An empty bucket aimed into the void comes back full of it. */
    /** Returns the result when it fills a bucket (the loader then cancels the normal use), else null. */
    @org.jetbrains.annotations.Nullable
    public static InteractionResult useItem(Player player, Level level, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.BUCKET)) return null;
        if (!aimsIntoVoid(level, player)) return null;
        if (!level.isClientSide) {
            ItemStack filled = ItemUtils.createFilledResult(held, player, new ItemStack(BUCKET.get()));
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

    private VoidLiquid() {}
}
