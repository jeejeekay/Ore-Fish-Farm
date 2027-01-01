package IGoByJake.orefishfarm;

import IGoByJake.orefishfarm.data.FishData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/**
 * A live fish in a bucket: the one bucket item for every species that has no bucket of its own (another mod's
 * fish can name its own bucket in its fish file instead). The species is stored as the fish item's id under
 * "Fish"; the rest of the tag is the mob's bucket data, so whatever the fish carries travels with it.
 *
 * <p>Emptied into the world it places water and lets the fish out (if the species has a mob with the same id).
 * Fish Tanks hold these buckets as they are. Only a fish in a bucket is alive, so it is what recipes, tanks and
 * (later) the Fish Checker use.
 */
public class FishBucketItem extends MobBucketItem {
    public static final String KEY = "Fish";
    /** The habitat whose bucket the fish is in, when that isn't its species' own (see {@link FishData#bucketHabitat}). */
    public static final String HABITAT = "Habitat";

    /**
     * The mob type given here is never used: emptying lets the species' own mob out (see {@link #checkExtraContent}),
     * and the look in a tank comes from the species too. Each loader subclasses this for its own extras (the bucket's
     * drawn look, the empty bucket left by crafting).
     */
    public FishBucketItem(Properties props) {
        super(EntityType.COD, Fluids.WATER, SoundEvents.BUCKET_EMPTY_FISH, props);
    }

    /** A bucket holding a fresh fish of this species. */
    public static ItemStack of(Item species) {
        ItemStack s = new ItemStack(Registry.FISH_BUCKET.get());
        IGoByJake.orefishfarm.data.StackData.edit(s, t -> t.putString(KEY, String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(species))));
        return s;
    }

    /** The species in a Fish Bucket, or null for any other stack. */
    @Nullable
    public static Item species(ItemStack stack) {
        if (!(stack.getItem() instanceof FishBucketItem)) return null;
        CompoundTag tag = IGoByJake.orefishfarm.data.StackData.get(stack);
        if (tag == null || !tag.contains(KEY)) return null;
        ResourceLocation id = Renamed.fix(ResourceLocation.tryParse(tag.getString(KEY)));
        if (id == null) return null;
        Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
        return item == null || item == net.minecraft.world.item.Items.AIR ? null : item;
    }

    /** Drops what only a Fish Bucket needs to know (its species, its habitat) from a fish that left it. */
    public static void forget(ItemStack stack) {
        IGoByJake.orefishfarm.data.StackData.edit(stack, tag -> {
            tag.remove(KEY);
            tag.remove(HABITAT);
        });
    }

    /** The habitat saved on this Fish Bucket, or null (the species' own). */
    @Nullable
    public static ResourceLocation habitat(ItemStack stack) {
        if (!(stack.getItem() instanceof FishBucketItem)) return null;
        CompoundTag tag = IGoByJake.orefishfarm.data.StackData.get(stack);
        ResourceLocation id = tag == null || !tag.contains(HABITAT) ? null : ResourceLocation.tryParse(tag.getString(HABITAT));
        return id == null ? null : FishData.habitatId(id);
    }

    /** Puts the fish in this habitat's bucket (only a Fish Bucket can change; its species' own habitat is not saved). */
    public static void setHabitat(ItemStack stack, @Nullable ResourceLocation habitat) {
        if (!(stack.getItem() instanceof FishBucketItem)) return;
        FishData.Fish f = FishData.fish(stack);
        if (habitat == null || f == null || habitat.equals(f.habitat())) {
            IGoByJake.orefishfarm.data.StackData.edit(stack, t -> t.remove(HABITAT));
        } else IGoByJake.orefishfarm.data.StackData.edit(stack, t -> t.putString(HABITAT, habitat.toString()));
    }

    /**
     * Emptying a fish out of another liquid's bucket (an Obsidmarlin in a lava bucket) places that liquid, with that
     * bucket's own rules, then lets the fish out. A water fish bucket is vanilla's.
     */
    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        FishData.Habitat in = FishData.habitat(FishData.bucketHabitat(stack));
        if (!(in.bucket() instanceof net.minecraft.world.item.BucketItem liquid)) {
            // a bucket with no liquid to pour (the Void Bucket): its fish only goes into a Fish Tank
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.orefishfarm.cant_release")
                    .withStyle(net.minecraft.ChatFormatting.GRAY), true);
            return net.minecraft.world.InteractionResultHolder.fail(stack);
        }
        if (IGoByJake.orefishfarm.platform.Platform.get().bucketFluid(liquid) == Fluids.WATER
                || IGoByJake.orefishfarm.platform.Platform.get().bucketFluid(liquid) == Fluids.EMPTY)
            return super.use(level, player, hand);
        net.minecraft.world.phys.BlockHitResult hit = getPlayerPOVHitResult(level, player, net.minecraft.world.level.ClipContext.Fluid.NONE);
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return net.minecraft.world.InteractionResultHolder.pass(stack);
        BlockPos pos = hit.getBlockPos();
        BlockPos next = pos.relative(hit.getDirection());
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(next, hit.getDirection(), stack))
            return net.minecraft.world.InteractionResultHolder.fail(stack);
        if (!liquid.emptyContents(player, level, next, hit)) return net.minecraft.world.InteractionResultHolder.fail(stack);
        this.checkExtraContent(player, level, stack, next);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) net.minecraft.advancements.CriteriaTriggers.PLACED_BLOCK.trigger(sp, next, stack);
        player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
        ItemStack left = player.getAbilities().instabuild ? stack : new ItemStack(in.empty());
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(left, level.isClientSide());
    }

    @Override
    public Component getName(ItemStack stack) {
        Item species = species(stack);
        return species == null ? super.getName(stack) : Component.translatable("item.orefishfarm.fish_bucket.of", species.getDescription());
    }

    /** Let the fish out where the water went, if the species has a mob. */
    @Override
    public void checkExtraContent(@Nullable Player player, Level level, ItemStack stack, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return;
        Entity e = release(server, stack, pos);
        if (e != null) level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
    }

    /** The fish in this bucket as a living mob at pos (its stats and genes go with it), or null if it has none. */
    @Nullable
    public static Entity release(ServerLevel server, ItemStack stack, BlockPos pos) {
        Item species = species(stack);
        if (species == null) return null;
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(species);
        if (id == null) return null;
        // The species' own mob, or the shared data fish for species without one.
        EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(id) ? net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(id) : Registry.DATA_FISH_MOB.get();
        if (type == null) return null;
        Entity e = type.spawn(server, stack, null, pos, MobSpawnType.BUCKET, true, false);
        if (e instanceof Bucketable b) {
            b.loadFromBucketTag(IGoByJake.orefishfarm.data.StackData.bucketTag(stack));
            b.setFromBucket(true);
        }
        return e;
    }

    /**
     * A live fish has its stats and genes from the moment it is in an inventory (a bucket from the creative tab, a
     * recipe or a command too), so its tooltip shows them before it ever goes into a tank.
     */
    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity holder, int slot, boolean selected) {
        if (!level.isClientSide && FishData.loaded() && !IGoByJake.orefishfarm.data.FishGenes.has(stack) && FishData.fish(stack) != null)
            IGoByJake.orefishfarm.data.FishGenes.ensure(stack, level.random);
    }

    /** Crafting with a fish bucket (into its raw ore, say) leaves the empty bucket of its habitat. */
    public static ItemStack craftingRemainder(ItemStack stack) {
        return new ItemStack(FishData.habitat(FishData.bucketHabitat(stack)).empty());
    }

    /** The habitat bucket this fish's bucket looks like (water, lava or void). */
    public static ItemStack look(ItemStack stack) {
        return new ItemStack(FishData.habitat(FishData.bucketHabitat(stack)).bucket());
    }
}
