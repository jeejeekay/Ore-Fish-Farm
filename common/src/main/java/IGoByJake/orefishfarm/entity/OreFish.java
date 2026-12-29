package IGoByJake.orefishfarm.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * A living ore fish. Each fish item has a matching mob with the same id (orefishfarm:ironpaima, ...). It swims
 * like a cod; scooping it with a water bucket gives you a Fish Bucket, ready for a tank.
 *
 * <p>A lava fish (a species with a lava habitat, {@link IGoByJake.orefishfarm.data.FishData#lavaFish}) also lives in
 * lava: it does not burn, breathes there, swims and finds its way through lava as through water, and is scooped out
 * with a lava bucket. A void fish ({@link IGoByJake.orefishfarm.data.FishData#voidFish}, the Pearl-eye) has no liquid of
 * its own in the world: it lives in void tanks and the Void Bucket. A fish that can't live in water can't be scooped
 * with a water bucket.
 */
public class OreFish extends AbstractFish {
    public OreFish(EntityType<? extends AbstractFish> type, Level level) {
        super(type, level);
        refreshDimensions(); // the type gives the unscaled size; use the fish file's scale from the start
    }

    /** Fish file "scale": the mob (hitbox and model) is that many times bigger. Tanks fit the mob by its hitbox, so they stay the same. */
    public float sizeScale() {
        ItemStack fish = fishItem();
        return fish.isEmpty() ? 1F : IGoByJake.orefishfarm.data.FishData.scale(fish.getItem());
    }

    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        float s = sizeScale();
        return s == 1F ? super.getDefaultDimensions(pose) : super.getDefaultDimensions(pose).scale(s);
    }

    // ---------------------------------------------------------------- lava and void fish

    private int homeCheckedAt = -1000;
    private boolean lava, voidFish, acid, crawler;

    /** Looks the species' habitats up again every two seconds (fish data can change). */
    private void checkHome() {
        if (this.tickCount < 2 || this.tickCount - this.homeCheckedAt >= 40) {
            this.homeCheckedAt = this.tickCount;
            ItemStack fish = fishItem();
            this.lava = !fish.isEmpty() && IGoByJake.orefishfarm.data.FishData.lavaFish(fish.getItem());
            this.voidFish = !fish.isEmpty() && IGoByJake.orefishfarm.data.FishData.voidFish(fish.getItem());
            this.acid = !fish.isEmpty() && IGoByJake.orefishfarm.data.FishData.acidFish(fish.getItem());
            this.crawler = !fish.isEmpty() && IGoByJake.orefishfarm.data.FishData.crawls(fish);
        }
    }

    /** A species with a lava habitat: lives in lava as in water, doesn't burn. */
    public boolean lavaFish() {
        checkHome();
        return this.lava;
    }

    /** A species with a void habitat (it can't live in water, so a water bucket doesn't scoop it). */
    public boolean voidFish() {
        checkHome();
        return this.voidFish;
    }

    /** An acid fish (Alex's Caves): acid is as good as water to it. */
    public boolean acidFish() {
        checkHome();
        return this.acid;
    }

    /** A snail: creeps along the ground and up walls, in or out of its liquid, instead of swimming. */
    public boolean crawls() {
        checkHome();
        return this.crawler;
    }

    /** Whether it can live in this liquid: water always, lava if a lava fish, acid if an acid fish. */
    public boolean livesIn(net.minecraft.world.level.material.FluidState fluid) {
        if (fluid.isEmpty()) return false;
        if (fluid.is(net.minecraft.tags.FluidTags.WATER)) return true;
        if (IGoByJake.orefishfarm.fishing.OreFishingHook.isAcid(fluid)) return acidFish();
        return fluid.is(net.minecraft.tags.FluidTags.LAVA) && lavaFish();
    }

    /** In a liquid of its own other than water (lava for a lava fish); water wins where both touch it. */
    private boolean inHomeLiquid() {
        if (isInWater()) return false;
        return isInLava() && lavaFish() || acidFish() && IGoByJake.orefishfarm.fishing.OreFishingHook.isAcid(level().getFluidState(blockPosition()));
    }

    /** In a liquid it swims in: water, or lava for a lava fish. */
    public boolean swimming() {
        return isInWater() || inHomeLiquid();
    }

    @Override
    public boolean fireImmune() {
        return super.fireImmune() || lavaFish();
    }

    /** Its own liquid (lava) is as good as water to it: no drowning in it. */
    @Override
    protected void handleAirSupply(net.minecraft.server.level.ServerLevel level, int air) {
        if (isAlive() && (crawls() || inHomeLiquid())) setAirSupply(getMaxAirSupply());
        else super.handleAirSupply(level, air);
    }

    /** Swims through its own liquid the way a fish swims through water (vanilla's fish travel, minus the slow sinking). */
    @Override
    public void travel(net.minecraft.world.phys.Vec3 input) {
        // in mid-air (thrown out by a live catch, off a ledge) a snail flies like any other fish
        if (isEffectiveAi() && crawls() && (swimming() || this.verticalCollisionBelow || this.horizontalCollision)) creep();
        else if (isEffectiveAi() && inHomeLiquid()) {
            moveRelative(0.01F, input);
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.9D));
        } else super.travel(input);
    }

    @Override
    public void aiStep() {
        if (crawls()) getNavigation().stop();
        if (crawls() || inHomeLiquid()) setOnGround(false); // resting on the floor of its own liquid is not being stranded: no flopping
        super.aiStep();
    }

    // ---------------------------------------------------------------- crawling

    /** Blocks a tick; a slow species (fish file "slow") creeps slower. */
    private static final double CREEP = 0.012;
    private float creepYaw;
    private int creepFor, climbLeft;
    private boolean creeping;
    private float tilt, tiltO;

    /** Creeps one way for a while, stops for a while, turns and goes on; up any wall it meets, then lets go. */
    private void creep() {
        double pace = CREEP / Math.sqrt(IGoByJake.orefishfarm.data.FishData.slow(fishItem().getItem()));
        if (--this.creepFor <= 0) {
            this.creeping = !this.creeping || this.random.nextInt(3) > 0;
            this.creepFor = 60 + this.random.nextInt(this.creeping ? 200 : 100);
            if (this.creeping) this.creepYaw = getYRot() + (this.random.nextFloat() - 0.5F) * 240F;
            this.climbLeft = 40 + this.random.nextInt(200);
        }
        net.minecraft.world.phys.Vec3 v = getDeltaMovement();
        double x = v.x * 0.6, z = v.z * 0.6, y = swimming() ? Math.max(-0.08, v.y * 0.8 - 0.02) : (v.y - 0.08) * 0.98;
        if (this.creeping) {
            setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), this.creepYaw, 3F));
            double a = Math.toRadians(getYRot());
            x -= Math.sin(a) * pace * 0.4;
            z += Math.cos(a) * pace * 0.4;
            if (this.horizontalCollision && this.climbLeft-- > 0) y = pace;
        }
        this.yBodyRot = this.yHeadRot = getYRot();
        setDeltaMovement(x, y, z);
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
    }

    /** How far it has tipped up a wall: 0 flat, 1 straight up (client). */
    public float climbTilt(float partial) {
        return net.minecraft.util.Mth.lerp(partial, this.tiltO, this.tilt);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return !crawls() && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new HomeSwimNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(3, new HomeSwimGoal(this));
    }

    /** Vanilla's swimming paths, with its own liquid (lava) counting as water. */
    private static class HomeSwimNavigation extends net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation {
        HomeSwimNavigation(net.minecraft.world.entity.Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected net.minecraft.world.level.pathfinder.PathFinder createPathFinder(int maxNodes) {
            this.nodeEvaluator = new net.minecraft.world.level.pathfinder.SwimNodeEvaluator(false) {
                @Override
                public net.minecraft.world.level.pathfinder.PathType getPathTypeOfMob(net.minecraft.world.level.pathfinder.PathfindingContext context, int x, int y, int z, net.minecraft.world.entity.Mob mob) {
                    if (!(mob instanceof OreFish fish) || !fish.lavaFish() && !fish.acidFish()) return super.getPathTypeOfMob(context, x, y, z, mob);
                    net.minecraft.core.BlockPos.MutableBlockPos pos = new net.minecraft.core.BlockPos.MutableBlockPos();
                    for (int i = x; i < x + this.entityWidth; i++) {
                        for (int j = y; j < y + this.entityHeight; j++) {
                            for (int k = z; k < z + this.entityDepth; k++) {
                                net.minecraft.world.level.material.FluidState fluid = context.level().getFluidState(pos.set(i, j, k));
                                if (!fish.livesIn(fluid))
                                    return net.minecraft.world.level.pathfinder.PathType.BLOCKED;
                            }
                        }
                    }
                    return net.minecraft.world.level.pathfinder.PathType.WATER;
                }
            };
            return new net.minecraft.world.level.pathfinder.PathFinder(this.nodeEvaluator, maxNodes);
        }
    }

    /** Picks somewhere in its own liquid to swim to (vanilla's random swimming only looks for water). */
    private static class HomeSwimGoal extends net.minecraft.world.entity.ai.goal.RandomSwimmingGoal {
        private final OreFish fish;

        HomeSwimGoal(OreFish fish) {
            super(fish, 1.0D, 40);
            this.fish = fish;
        }

        @Override
        public boolean canUse() {
            return !this.fish.crawls() && this.fish.inHomeLiquid() && super.canUse();
        }

        @Override
        @org.jetbrains.annotations.Nullable
        protected net.minecraft.world.phys.Vec3 getPosition() {
            net.minecraft.core.BlockPos at = this.fish.blockPosition();
            net.minecraft.util.RandomSource random = this.fish.getRandom();
            for (int i = 0; i < 12; i++) {
                net.minecraft.core.BlockPos to = at.offset(random.nextInt(21) - 10, random.nextInt(9) - 4, random.nextInt(21) - 10);
                if (this.fish.livesIn(this.fish.level().getFluidState(to))) return net.minecraft.world.phys.Vec3.atCenterOf(to);
            }
            return null;
        }
    }

    /**
     * Scooped with the bucket of another habitat it can live in (a lava bucket for a lava fish): a Fish Bucket in
     * that liquid. A water bucket is vanilla's fish bucketing.
     */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack fish = fishItem();
        if (isAlive() && !fish.isEmpty() && held.is(Items.WATER_BUCKET)
                && IGoByJake.orefishfarm.data.FishData.scoopHabitat(fish, held) == null)
            return net.minecraft.world.InteractionResult.PASS; // not a water fish (a void-only Pearl-eye): needs its own bucket
        if (isAlive() && !fish.isEmpty() && !held.is(Items.WATER_BUCKET)) {
            net.minecraft.resources.Identifier into = IGoByJake.orefishfarm.data.FishData.scoopHabitat(fish, held);
            if (into != null) {
                playSound(getPickupSound(), 1.0F, 1.0F);
                ItemStack bucket = getBucketItemStack();
                saveToBucketTag(bucket);
                IGoByJake.orefishfarm.FishBucketItem.setHabitat(bucket, into);
                player.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(held, player, bucket, false));
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) net.minecraft.advancements.triggers.CriteriaTriggers.FILLED_BUCKET.trigger(sp, bucket);
                discard();
                return net.minecraft.world.InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void tick() {
        // Fish data (and so the scale) can arrive after the mob was made, or change on /reload.
        if (this.tickCount % 40 == 1 && Math.abs(getBbWidth() - getType().getWidth() * sizeScale()) > 1.0E-3) refreshDimensions();
        super.tick();
        if (this.level().isClientSide()) {
            this.tiltO = this.tilt;
            if (crawls()) this.tilt = net.minecraft.util.Mth.approach(this.tilt, getY() - this.yo > 1.0E-3 ? 1F : 0F, 0.08F);
        }
    }

    /** The fish item with this mob's id. */
    public ItemStack fishItem() {
        Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(getType()));
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** Scooped with a water bucket (vanilla's fish bucketing): a Fish Bucket of this species, with the mob's data. */
    @Override
    public ItemStack getBucketItemStack() {
        ItemStack fish = fishItem();
        return fish.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET) : IGoByJake.orefishfarm.FishBucketItem.of(fish.getItem());
    }

    /** Stats and genes carried by a fish let out of a bucket, so scooping it again keeps them. */
    @org.jetbrains.annotations.Nullable private net.minecraft.nbt.CompoundTag genes;

    /** Scooped: the bucket gets the fish's stats and genes (rolled now if it never had any). */
    @Override
    public void saveToBucketTag(ItemStack bucket) {
        super.saveToBucketTag(bucket);
        if (this.genes != null) IGoByJake.orefishfarm.data.StackData.edit(bucket, t -> t.put(IGoByJake.orefishfarm.data.FishGenes.KEY, this.genes.copy()));
        IGoByJake.orefishfarm.data.FishGenes.ensure(bucket, getRandom());
    }

    @Override
    public void loadFromBucketTag(net.minecraft.nbt.CompoundTag tag) {
        super.loadFromBucketTag(tag);
        if (tag.contains(IGoByJake.orefishfarm.data.FishGenes.KEY)) this.genes = tag.getCompoundOrEmpty(IGoByJake.orefishfarm.data.FishGenes.KEY).copy();
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
        super.addAdditionalSaveData(out);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        if (this.genes != null) tag.put(IGoByJake.orefishfarm.data.FishGenes.KEY, this.genes);
        IGoByJake.orefishfarm.data.StackData.write(out, tag);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
        super.readAdditionalSaveData(in);
        net.minecraft.nbt.CompoundTag tag = IGoByJake.orefishfarm.data.StackData.read(in);
        if (tag.contains(IGoByJake.orefishfarm.data.FishGenes.KEY)) this.genes = tag.getCompoundOrEmpty(IGoByJake.orefishfarm.data.FishGenes.KEY);
    }

    @Override
    protected SoundEvent getFlopSound() {
        return SoundEvents.COD_FLOP;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.COD_DEATH;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.COD_HURT;
    }
}
