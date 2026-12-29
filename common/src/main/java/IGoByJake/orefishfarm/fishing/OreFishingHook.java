package IGoByJake.orefishfarm.fishing;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The bobber cast by a rod with lava or void tackle on it ({@code #orefishfarm:lava_tackle} /
 * {@code #orefishfarm:void_tackle}; FishingEvents swaps it in for the vanilla bobber). It flies like a normal bobber, then:
 * <ul>
 *   <li>lands in water: reels itself in with an action-bar note (that tackle only fishes its own environment; a bobber
 *       left floating would also start Salvage Fishing's water dive);</li>
 *   <li>lands in lava (lava tackle): floats and fishes the lava table;</li>
 *   <li>drops off an edge over the open void (void tackle; any dimension: the skyblock Overworld, the End, Ad Astra's
 *       orbits): once it is a few blocks below the angler and nothing at all is below it, blocks or liquids, down to
 *       the bottom of the world, it stops, hovers and fishes the void table. Void and space are the same thing here.
 *       A void cast that lands on something, or falls well past the angler with something below it, reels itself in
 *       with an action-bar note. What it saw is written to the debug log.</li>
 * </ul>
 * What it catches: the liquid's plain table, {@code orefishfarm:gameplay/lava_fishing} (cooked cod and cooked salmon,
 * the same baseline as Salvage Fishing's {@code salvagefishing:fishing/lava}) or {@code orefishfarm:gameplay/void_fishing},
 * with the tackle's fish added on top by the tackle loot modifier. A pack can give a dimension its own table at
 * {@code <table>/<dim ns>/<dim path>} (for example {@code .../lava_fishing/minecraft/the_nether}). With Salvage Fishing
 * installed a lava cast becomes a dive instead ({@code salvagefishing_pools/lava.json}), which rolls that mod's base
 * lava table. Bite timing is vanilla's (100-600 ticks, minus Lure); Luck of the Sea
 * counts. Catches go straight to the player, since nothing could be pulled out of lava or the void.
 */
public class OreFishingHook extends FishingHook {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final ResourceLocation LAVA_TABLE = ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "gameplay/lava_fishing");
    public static final ResourceLocation VOID_TABLE = ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "gameplay/void_fishing");
    /** Alex's Caves' acid: any rod fishes it (see {@link FishingEvents#acidCasts}). Its fish and scraps come from tags, so the table is empty without that mod. */
    public static final ResourceLocation ACID_TABLE = ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "gameplay/acid_fishing");

    /** The details a fishing table is rolled with. NeoForge wants the angler too (from 1.20.2); vanilla's fishing tables refuse to be told. */
    public static LootParams fishingParams(ServerLevel level, FishingHook hook, ItemStack rod, Player player, float luck) {
        LootParams.Builder b = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, hook.position())
                .withParameter(LootContextParams.TOOL, rod)
                .withParameter(LootContextParams.THIS_ENTITY, hook)
                .withLuck(luck);
        if (LootContextParamSets.FISHING.allowed().contains(LootContextParams.ATTACKING_ENTITY)) b.withParameter(LootContextParams.ATTACKING_ENTITY, player);
        return b.create(LootContextParamSets.FISHING);
    }

    /** Whether this is Alex's Caves' acid (still or flowing). */
    public static boolean isAcid(FluidState fluid) {
        if (fluid.isEmpty()) return false;
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid.getType());
        return id.getNamespace().equals("alexscaves") && (id.getPath().equals("acid") || id.getPath().endsWith("_acid") || id.getPath().startsWith("acid_"));
    }

    /** Takes over a bobber that has just landed in acid. */
    public static OreFishingHook inAcid(Player player, FishingHook from, int luck, int lure) {
        OreFishingHook hook = new OreFishingHook(player, from, luck, lure, false, false);
        hook.entityData.set(MODE, ACID);
        return hook;
    }

    /** Persistent-data flag on a vanilla bobber this hook handed over to, so it isn't swapped again. */
    public static final String VANILLA_TAG = "orefishfarm_vanilla";
    /** How far below the cast a void bobber falls before it settles. */
    private static final double VOID_DROP = 4;
    /** How far below the cast a void bobber may fall without finding open void before it is reeled in. */
    private static final double VOID_GIVE_UP = 16;

    private static final EntityDataAccessor<Boolean> BITING = SynchedEntityData.defineId(OreFishingHook.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(OreFishingHook.class, EntityDataSerializers.BYTE);
    private static final byte FLYING = 0, LAVA = 1, VOID = 2, ACID = 3;

    private boolean lavaOk, voidOk;
    private int luck, lure;
    private double castY, anchorY;
    private int life, nibble, timeUntilLured, timeUntilHooked;
    private float fishAngle;

    public OreFishingHook(EntityType<? extends FishingHook> type, Level level) {
        super(type, level);
    }

    /** Takes over from a vanilla bobber that was just cast: same place, same speed. */
    public OreFishingHook(Player player, FishingHook from, int luck, int lure, boolean lavaOk, boolean voidOk) {
        this(Registry.ORE_FISHING_HOOK.get(), player.level());
        this.luck = Math.max(0, luck);
        this.lure = Math.max(0, lure);
        this.lavaOk = lavaOk;
        this.voidOk = voidOk;
        this.setOwner(player); // also sets player.fishing
        this.snapTo(from.getX(), from.getY(), from.getZ(), from.getYRot(), from.getXRot());
        this.setDeltaMovement(from.getDeltaMovement());
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
        this.castY = player.getY();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BITING, false);
        builder.define(MODE, FLYING);
    }

    private byte mode() { return this.entityData.get(MODE); }

    private boolean holdsRod(Player player) {
        return IGoByJake.orefishfarm.platform.Platform.get().isFishingRod(player.getMainHandItem()) || IGoByJake.orefishfarm.platform.Platform.get().isFishingRod(player.getOffhandItem());
    }

    private boolean shouldStop(Player player) {
        if (!player.isRemoved() && player.isAlive() && holdsRod(player) && this.distanceToSqr(player) <= 1024.0D) return false;
        this.discard();
        return true;
    }

    @Override
    public void tick() {
        this.baseTick();
        Player player = this.getPlayerOwner();
        if (player == null) {
            if (!this.level().isClientSide()) this.discard();
            return;
        }
        if (!this.level().isClientSide() && shouldStop(player)) return;
        if (this.getY() < this.level().getMinY() - 64) {
            if (!this.level().isClientSide()) this.discard();
            return;
        }

        if (this.onGround()) {
            if (++this.life >= 1200) {
                this.discard();
                return;
            }
        } else {
            this.life = 0;
        }

        BlockPos pos = this.blockPosition();
        FluidState fluid = this.level().getFluidState(pos);
        byte mode = mode();

        if (mode == FLYING && !this.level().isClientSide()) {
            if (fluid.is(FluidTags.WATER)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        this.lavaOk ? "tooltip.orefishfarm.lava_tackle" : "tooltip.orefishfarm.void_tackle")
                        .withStyle(net.minecraft.ChatFormatting.GOLD), true);
                this.discard();
                return;
            }
            if (this.lavaOk && fluid.is(FluidTags.LAVA)) {
                this.setDeltaMovement(this.getDeltaMovement().multiply(0.3D, 0.2D, 0.3D));
                this.entityData.set(MODE, LAVA);
                return;
            }
            if (this.voidOk && this.getY() < this.castY - VOID_DROP) {
                BlockPos below = blockBelow();
                if (below == null) {
                    this.anchorY = this.getY();
                    this.setDeltaMovement(this.getDeltaMovement().multiply(0.2D, 0.0D, 0.2D));
                    this.entityData.set(MODE, VOID);
                    LOGGER.debug("Void bobber settled over open void in {} at {} (cast from y {})", this.level().dimension().location(), this.blockPosition(), this.castY);
                    return;
                }
                if (this.getY() < this.castY - VOID_GIVE_UP) {
                    missedVoid(player, "fell " + Math.round(this.castY - this.getY()) + " blocks with " + this.level().getBlockState(below) + " below at " + below);
                    return;
                }
            }
            if (this.voidOk && this.onGround()) {
                missedVoid(player, "landed on " + this.level().getBlockState(this.getOnPos()) + " at " + this.getOnPos());
                return;
            }
        }

        if (mode == LAVA || mode == ACID) {
            float height = (mode == ACID ? isAcid(fluid) : fluid.is(FluidTags.LAVA)) ? fluid.getHeight(this.level(), pos) : 0.0F;
            Vec3 v = this.getDeltaMovement();
            double d = this.getY() + v.y - pos.getY() - height;
            if (Math.abs(d) < 0.01D) d += Math.signum(d) * 0.1D;
            this.setDeltaMovement(v.x * 0.9D, v.y - d * this.random.nextFloat() * 0.2D, v.z * 0.9D);
            if (height > 0.0F) {
                if (biting()) this.setDeltaMovement(this.getDeltaMovement().add(0, -0.1D * this.random.nextFloat() * this.random.nextFloat(), 0));
                if (!this.level().isClientSide()) catching(mode == LAVA, mode == ACID);
            }
        } else if (mode == VOID) {
            // Hover at the settle height with a slow bob; a bite tugs it down.
            Vec3 v = this.getDeltaMovement();
            double target = this.anchorY + Mth.sin(this.tickCount * 0.08F) * 0.08 - (biting() ? 0.25 : 0);
            this.setDeltaMovement(v.x * 0.8D, (target - this.getY()) * 0.2D, v.z * 0.8D);
            if (!this.level().isClientSide()) catching(false, false);
        }

        boolean floats = (mode == LAVA && fluid.is(FluidTags.LAVA)) || (mode == ACID && isAcid(fluid)) || mode == VOID;
        if (!floats) this.setDeltaMovement(this.getDeltaMovement().add(0, -0.03D, 0));
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.updateRotation();
        if (mode == FLYING && (this.onGround() || this.horizontalCollision)) this.setDeltaMovement(Vec3.ZERO);
        this.setDeltaMovement(this.getDeltaMovement().scale(0.92D));
        this.reapplyPosition();
    }

    /**
     * The first block or liquid below the bobber, down to the bottom of the world, or null when there is none: the
     * open void. Only what is below counts (an overhang above doesn't), and a chunk that isn't loaded counts as empty
     * (nothing is loaded for it). Any dimension.
     */
    @org.jetbrains.annotations.Nullable
    private BlockPos blockBelow() {
        Level level = this.level();
        int x = Mth.floor(this.getX()), z = Mth.floor(this.getZ());
        int min = level.getMinY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, Mth.floor(this.getY()), z);
        if (!level.hasChunkAt(pos)) return null;
        if (level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) <= min) return null; // the whole column is empty
        for (; pos.getY() >= min; pos.move(net.minecraft.core.Direction.DOWN)) {
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
            if (!state.isAir() || !state.getFluidState().isEmpty()) return pos.immutable();
        }
        return null;
    }

    /** A void cast that found no open void: say so (like a cast into water) and reel in. */
    private void missedVoid(Player player, String why) {
        LOGGER.debug("Void bobber in {} found no open void: {} (cast from y {})", this.level().dimension().location(), why, this.castY);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.orefishfarm.void_miss")
                .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
        this.discard();
    }


    private boolean biting() {
        return this.entityData.get(BITING);
    }

    /** Vanilla's bite timer, with lava, acid or void particles. */
    private void catching(boolean lava, boolean acid) {
        ServerLevel level = (ServerLevel) this.level();
        ParticleOptions trail = acid ? ParticleTypes.ITEM_SLIME : lava ? ParticleTypes.SMOKE : ParticleTypes.PORTAL;
        ParticleOptions spark = acid ? ParticleTypes.SNEEZE : lava ? ParticleTypes.LAVA : ParticleTypes.REVERSE_PORTAL;
        if (this.nibble > 0) {
            if (--this.nibble <= 0) {
                this.timeUntilLured = 0;
                this.timeUntilHooked = 0;
                this.entityData.set(BITING, false);
            }
        } else if (this.timeUntilHooked > 0) {
            if (--this.timeUntilHooked > 0) {
                this.fishAngle += (float) this.random.triangle(0.0D, 9.188D);
                float a = this.fishAngle * ((float) Math.PI / 180F);
                double r = this.timeUntilHooked * 0.1F;
                double x = this.getX() + Mth.sin(a) * r;
                double z = this.getZ() + Mth.cos(a) * r;
                double y = lava || acid ? this.blockPosition().getY() + 1.0D : this.getY();
                if (this.random.nextFloat() < 0.15F) level.sendParticles(trail, x, y, z, 1, 0, 0, 0, 0.0D);
                if (this.random.nextFloat() < 0.05F) level.sendParticles(spark, x, y, z, 1, 0, 0, 0, 0.0D);
            } else {
                double y = this.getY() + 0.5D;
                if (acid) {
                    this.playSound(SoundEvents.FISHING_BOBBER_SPLASH, 0.4F, 0.8F + this.random.nextFloat() * 0.4F);
                    level.sendParticles(ParticleTypes.ITEM_SLIME, this.getX(), y, this.getZ(), 10, 0.2, 0, 0.2, 0.05D);
                } else if (lava) {
                    this.playSound(SoundEvents.LAVA_POP, 1.0F, 0.8F + this.random.nextFloat() * 0.4F);
                    level.sendParticles(ParticleTypes.LAVA, this.getX(), y, this.getZ(), 4, 0.1, 0, 0.1, 0.0D);
                    level.sendParticles(ParticleTypes.FLAME, this.getX(), y, this.getZ(), 8, 0.2, 0, 0.2, 0.02D);
                } else {
                    this.playSound(SoundEvents.CHORUS_FRUIT_TELEPORT, 0.8F, 1.2F + this.random.nextFloat() * 0.4F);
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), y, this.getZ(), 12, 0.2, 0.2, 0.2, 0.05D);
                }
                this.nibble = Mth.nextInt(this.random, 20, 40);
                this.entityData.set(BITING, true);
            }
        } else if (this.timeUntilLured > 0) {
            if (--this.timeUntilLured <= 0) {
                this.fishAngle = Mth.nextFloat(this.random, 0.0F, 360.0F);
                this.timeUntilHooked = Mth.nextInt(this.random, 20, 80);
            } else if (this.random.nextFloat() < 0.02F) {
                level.sendParticles(trail, this.getX(), this.getY() + 0.3, this.getZ(), 1, 0.2, 0, 0.2, 0.01D);
            }
        } else {
            this.timeUntilLured = Math.max(20, Mth.nextInt(this.random, 100, 600) - this.lure);
        }
    }

    @Override
    public int retrieve(ItemStack rod) {
        Player player = this.getPlayerOwner();
        if (this.level().isClientSide() || player == null || shouldStop(player)) return 0;
        int damage = 0;
        byte mode = mode();
        if (this.nibble > 0 && (mode == LAVA || mode == VOID || mode == ACID)) {
            ServerLevel level = (ServerLevel) this.level();
            LootParams params = fishingParams(level, this, rod, player, this.luck + player.getLuck());
            ResourceLocation tableId = tableId(level, mode == LAVA ? LAVA_TABLE : mode == ACID ? ACID_TABLE : VOID_TABLE);
            LootTable table = table(level, tableId);
            List<ItemStack> loot = IGoByJake.orefishfarm.platform.Platform.get().afterFishingRoll(tableId, table.getRandomItems(params), params);
            int cancelled = IGoByJake.orefishfarm.platform.Platform.get().fished(loot, this.onGround() ? 2 : 1, this);
            if (cancelled >= 0) {
                this.discard();
                return cancelled;
            }
            CriteriaTriggers.FISHING_ROD_HOOKED.trigger((ServerPlayer) player, rod, this, loot);
            for (ItemStack stack : loot) {
                if (stack.is(ItemTags.FISHES)) player.awardStat(Stats.FISH_CAUGHT, 1);
                // Caught alive without a bucket: the fish itself flies out of the lava or void to the angler.
                if (LiveCatch.marked(stack) && LiveCatch.fling(level, stack, this.position(), player.position())) {
                    level.addFreshEntity(new ExperienceOrb(level, player.getX(), player.getY() + 0.5D, player.getZ() + 0.5D, this.random.nextInt(6) + 1));
                    continue;
                }
                if (!player.getInventory().add(stack)) {
                    ItemEntity drop = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack);
                    drop.setNoPickUpDelay();
                    level.addFreshEntity(drop);
                }
                level.addFreshEntity(new ExperienceOrb(level, player.getX(), player.getY() + 0.5D, player.getZ() + 0.5D, this.random.nextInt(6) + 1));
            }
            player.playSound(SoundEvents.ITEM_PICKUP, 0.3F, 1.0F);
            damage = 1;
        }
        if (this.onGround()) damage = 2;
        this.discard();
        return damage;
    }

    /** The dimension's own table for this liquid if a datapack has one, else the liquid's plain table. */
    /** The table to roll: {@code <base>/<dimension namespace>/<dimension path>} when it exists, else the base table. */
    private static ResourceLocation tableId(ServerLevel level, ResourceLocation base) {
        ResourceLocation dim = level.dimension().location();
        ResourceLocation own = ResourceLocation.fromNamespaceAndPath(base.getNamespace(), base.getPath() + "/" + dim.getNamespace() + "/" + dim.getPath());
        return table(level, own) != LootTable.EMPTY ? own : base;
    }

    private static LootTable table(ServerLevel level, ResourceLocation id) {
        return level.getServer().reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, id));
    }
}
