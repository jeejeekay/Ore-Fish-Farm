package IGoByJake.orefishfarm.entity;

import IGoByJake.orefishfarm.FishBucketItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * A living fish for any species that has no mob of its own (fish added by data packs or other mods, like
 * Quicreate's glass eel). One mob type for all of them: it remembers which species it is, looks like that
 * species' tank model ({@code models/fish/<fish>.json}) and goes back into a bucket as that species. Made when
 * such a fish is let out of its bucket, and used to draw it in tanks.
 *
 * <p>A species whose fish file has {@code "shear"} can be sheared like a sheep: it drops the coat's item, looks like
 * {@code models/fish/<fish>_sheared.json} and grows the coat back after the file's regrow time. A sheared fish stays
 * sheared when bucketed and let out again.
 */
public class DataFish extends OreFish implements net.minecraft.world.entity.Shearable {
    private static final EntityDataAccessor<String> SPECIES = SynchedEntityData.defineId(DataFish.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> SHEARED = SynchedEntityData.defineId(DataFish.class, EntityDataSerializers.BOOLEAN);
    private int regrow;

    public DataFish(EntityType<? extends AbstractFish> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SPECIES, "");
        builder.define(SHEARED, false);
    }

    public boolean isSheared() {
        return this.entityData.get(SHEARED);
    }

    /** Whether it has a coat to shear off now. */
    public boolean canShear() {
        return isAlive() && !isSheared() && IGoByJake.orefishfarm.data.FishData.shear(fishItem()) != null;
    }

    /** Takes the coat off (sound, regrow timer) and returns what it drops; nothing on the client. */
    public java.util.List<ItemStack> shearOff(net.minecraft.sounds.SoundSource sound) {
        var sh = IGoByJake.orefishfarm.data.FishData.shear(fishItem());
        if (sh == null || isSheared()) return java.util.List.of();
        this.level().playSound(null, this, net.minecraft.sounds.SoundEvents.SHEEP_SHEAR, sound, 1F, 1F);
        if (this.level().isClientSide()) return java.util.List.of();
        this.entityData.set(SHEARED, true);
        this.regrow = sh.regrow();
        int n = sh.min() + this.random.nextInt(sh.max() - sh.min() + 1);
        return n <= 0 ? java.util.List.of() : java.util.List.of(new ItemStack(sh.drop(), n));
    }

    /** Dispensers (vanilla's shearing). */
    @Override
    public boolean readyForShearing() {
        return canShear();
    }

    @Override
    public void shear(net.minecraft.server.level.ServerLevel level, net.minecraft.sounds.SoundSource sound, ItemStack shears) {
        for (ItemStack s : shearOff(sound)) drop(s);
    }

    private void drop(ItemStack s) {
        var e = spawnAtLocation((net.minecraft.server.level.ServerLevel) level(), s, 0.5F);
        if (e != null) e.setDeltaMovement(e.getDeltaMovement().add((this.random.nextFloat() - this.random.nextFloat()) * 0.1F,
                this.random.nextFloat() * 0.05F, (this.random.nextFloat() - this.random.nextFloat()) * 0.1F));
    }

    /** Shears in hand, like a sheep. */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if ((held.is(Items.SHEARS) || held.getItem() instanceof net.minecraft.world.item.ShearsItem) && canShear()) {
            if (!this.level().isClientSide()) {
                for (ItemStack s : shearOff(net.minecraft.sounds.SoundSource.PLAYERS)) drop(s);
                this.gameEvent(net.minecraft.world.level.gameevent.GameEvent.SHEAR, player);
                held.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                return net.minecraft.world.InteractionResult.SUCCESS;
            }
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide() && isSheared() && --this.regrow <= 0) this.entityData.set(SHEARED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SPECIES.equals(key)) refreshDimensions();
    }

    public void setSpecies(Item item) {
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        this.entityData.set(SPECIES, id == null ? "" : id.toString());
    }

    @Override
    public ItemStack fishItem() {
        ResourceLocation id = ResourceLocation.tryParse(this.entityData.get(SPECIES));
        Item item = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    protected Component getTypeName() {
        ItemStack fish = fishItem();
        return fish.isEmpty() ? super.getTypeName() : fish.getHoverName();
    }

    @Override
    public void saveToBucketTag(ItemStack bucket) {
        super.saveToBucketTag(bucket);
        IGoByJake.orefishfarm.data.StackData.edit(bucket, t -> t.putString(FishBucketItem.KEY, this.entityData.get(SPECIES)));
        if (isSheared()) {
            IGoByJake.orefishfarm.data.StackData.edit(bucket, t -> t.putBoolean("Sheared", true));
            IGoByJake.orefishfarm.data.StackData.edit(bucket, t -> t.putInt("Regrow", this.regrow));
        }
    }

    @Override
    public void loadFromBucketTag(CompoundTag tag) {
        super.loadFromBucketTag(tag);
        if (tag.contains(FishBucketItem.KEY)) this.entityData.set(SPECIES, IGoByJake.orefishfarm.Renamed.fix(tag.getStringOr(FishBucketItem.KEY, "")));
        this.entityData.set(SHEARED, tag.getBooleanOr("Sheared", false));
        this.regrow = tag.getIntOr("Regrow", 0);
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
        super.addAdditionalSaveData(out);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("Species", this.entityData.get(SPECIES));
        tag.putBoolean("Sheared", isSheared());
        tag.putInt("Regrow", this.regrow);
        IGoByJake.orefishfarm.data.StackData.write(out, tag);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
        super.readAdditionalSaveData(in);
        net.minecraft.nbt.CompoundTag tag = IGoByJake.orefishfarm.data.StackData.read(in);
        if (tag.contains("Species")) this.entityData.set(SPECIES, IGoByJake.orefishfarm.Renamed.fix(tag.getStringOr("Species", "")));
        this.entityData.set(SHEARED, tag.getBooleanOr("Sheared", false));
        this.regrow = tag.getIntOr("Regrow", 0);
    }
}
