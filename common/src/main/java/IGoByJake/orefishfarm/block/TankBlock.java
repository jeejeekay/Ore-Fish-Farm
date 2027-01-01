package IGoByJake.orefishfarm.block;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.data.FishData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The one Fish Tank block. Kits change it in place: a habitat kit (water bucket, Heating Coil, Void Lens, or any
 * item a habitat file names) changes what it is filled with; a Charge Harvester makes it a power tank
 * (sneak-use with an empty hand takes it back out). A new tank placed against a tank takes on that one's habitat and
 * role, so it grows that aquarium. Tanks of the same habitat and role that touch join into one aquarium,
 * up to 8x8x8; the six connection properties hide the glass and frame between joined blocks. Inside corners and
 * steps (where an aquarium turns inward, sideways or upward) get extra pieces from the block entity's model data
 * ({@link TankBlockEntity#extras}), so they don't multiply the block states.
 */
public class TankBlock extends BaseEntityBlock {
    public static final EnumProperty<TankRole> ROLE = EnumProperty.create("role", TankRole.class);
    public static final EnumProperty<TankLook> LOOK = EnumProperty.create("look", TankLook.class);
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    public static final com.mojang.serialization.MapCodec<TankBlock> CODEC = simpleCodec(TankBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    public TankBlock(Properties props) {
        super(props);
        registerDefaultState(this.stateDefinition.any().setValue(ROLE, TankRole.FISH).setValue(LOOK, TankLook.WATER)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(UP, false).setValue(DOWN, false));
    }

    public static BooleanProperty side(Direction d) {
        return switch (d) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(ROLE, LOOK, NORTH, EAST, SOUTH, WEST, UP, DOWN);
        // With Create installed: its Blaze Burner heat property, so Basins and boilers read the aquarium's heat.
        net.minecraft.world.level.block.state.properties.Property<?> heat = IGoByJake.orefishfarm.compat.CreateHeat.property();
        if (heat != null) b.add(heat);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return IGoByJake.orefishfarm.platform.Platform.get().newTank(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> t) {
        return level.isClientSide ? null : createTickerHelper(t, Registry.FISH_TANK_BE.get(), TankBlockEntity::serverTick);
    }

    // ---- growing a converted aquarium: a new tank placed against one is filled and fitted like it

    /** Where a tank is being placed and the tank it was placed against (server thread; placing is one go). */
    @Nullable private static BlockPos placing, against;

    @Nullable
    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        BlockPos on = ctx.replacingClickedOnBlock() ? null : ctx.getClickedPos().relative(ctx.getClickedFace().getOpposite());
        BlockState there = on == null ? null : ctx.getLevel().getBlockState(on);
        boolean tank = state != null && there != null && there.is(this);
        if (!ctx.getLevel().isClientSide) {
            placing = tank ? ctx.getClickedPos().immutable() : null;
            against = tank ? on : null;
        }
        return tank ? state.setValue(ROLE, there.getValue(ROLE)).setValue(LOOK, there.getValue(LOOK)) : state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || !pos.equals(placing)) return;
        // (The two are joined a tick later, by the tick onPlace asked for.)
        if (level.getBlockEntity(pos) instanceof TankBlockEntity now && level.getBlockEntity(against) instanceof TankBlockEntity old) now.setHabitat(old.habitat());
        placing = against = null;
    }

    // ---- joining: re-worked a tick after a tank appears or disappears, so the block entities all exist

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Aquarium.rebuild(level, List.of(pos));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof TankBlockEntity be) {
            // Its fish swim to the nearest free fish slots in the rest of the aquarium; those without one flop
            // out alive (Stranded). If it was running the aquarium, the shared food, upgrades and output
            // pass to a neighbour that was part of it (the rebuild then hands them to the new controller); else they drop.
            for (int i = 0; i < TankBlockEntity.FISH; i++) {
                ItemStack f = be.fish.getStackInSlot(i);
                if (f.isEmpty()) continue;
                if (FishData.isLive(f)) {
                    if (!rehome(level, pos, be, f) && level instanceof net.minecraft.server.level.ServerLevel sl)
                        IGoByJake.orefishfarm.entity.Stranded.letOut(sl, pos, f);
                } else drop(level, pos, f);
            }
            for (ItemStack b : be.takeOldBuckets()) drop(level, pos, b);
            if (be.coil && be.role() == TankRole.POWER) Aquarium.dropHarvester(level, pos); // the rest loses its power
            TankBlockEntity heir = null;
            for (Direction d : Direction.values()) {
                if (be.isMemberOfSameGroup(pos.relative(d)) && level.getBlockEntity(pos.relative(d)) instanceof TankBlockEntity n) {
                    heir = n;
                    break;
                }
            }
            for (int i = 0; i < TankBlockEntity.SHARED; i++) {
                ItemStack s = be.shared.getStackInSlot(i).copy();
                if (s.isEmpty()) continue;
                if (heir != null) s = heir.placeShared(i, s);
                drop(level, pos, s);
            }
            if (heir != null && be.isController()) heir.takeEnergy(be.energy);
            for (Direction d : Direction.values()) {
                BlockPos n = pos.relative(d);
                if (level.getBlockState(n).is(this)) level.scheduleTick(n, this, 1);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Puts a fish into the nearest empty fish slot of another block of the same aquarium; false if there is none. */
    private static boolean rehome(Level level, BlockPos pos, TankBlockEntity be, ItemStack fish) {
        TankBlockEntity c = be.controllerBE();
        if (c == null) return false;
        List<BlockPos> others = new java.util.ArrayList<>(c.members());
        others.remove(pos);
        others.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(pos)));
        for (BlockPos p : others) {
            if (!(level.getBlockEntity(p) instanceof TankBlockEntity n)) continue;
            for (int s = 0; s < TankBlockEntity.FISH; s++) {
                if (n.fish.getStackInSlot(s).isEmpty() && n.canHoldFish(s, fish)) {
                    n.fish.setStackInSlot(s, fish.copy());
                    return true;
                }
            }
        }
        return false;
    }

    private static void drop(Level level, BlockPos pos, ItemStack s) {
        if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TankBlockEntity be) {
            TankBlockEntity c = be.controllerBE();
            if (c != null) c.sinksDirty = true;
        }
    }

    // ---- right-click

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return switch (use(state, level, pos, player, hand, hit)) {
            case SUCCESS, SUCCESS_NO_ITEM_USED -> net.minecraft.world.ItemInteractionResult.SUCCESS;
            case CONSUME, CONSUME_PARTIAL -> net.minecraft.world.ItemInteractionResult.CONSUME;
            case FAIL -> net.minecraft.world.ItemInteractionResult.FAIL;
            case PASS -> net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        };
    }

    /** Every right-click, with or without an item in the hand. */
    private InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TankBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        TankBlockEntity c = be.controllerOrSelf();
        ItemStack held = player.getItemInHand(hand);
        boolean sneak = player.isShiftKeyDown();

        // A bucket of fish: into the first free slot of the aquarium.
        if (!sneak && FishData.isFish(held)) {
            if (!c.insertFishAnywhere(held.copyWithCount(1))) {
                player.displayClientMessage(Component.translatable("message.orefishfarm.tank_full"), true);
                return InteractionResult.CONSUME;
            }
            if (!player.getAbilities().instabuild) {
                ItemStack left = FishData.bucketLeft(held);
                held.shrink(1);
                if (held.isEmpty()) player.setItemInHand(hand, left);
                else if (!left.isEmpty()) give(player, left);
            }
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.BLOCKS, 1F, 1F);
            return InteractionResult.CONSUME;
        }
        FishData.Habitat h = FishData.habitatForKit(held);
        // Habitat kits: refill the whole aquarium. Its own habitat's bucket just opens the screen (below).
        if (h != null && !h.id().equals(c.habitat())) {
            FishData.Habitat old = FishData.habitat(c.habitat());
            Aquarium.convert(level, c, h.id(), null);
            // The habitat's bucket is poured in (a lava or void bucket comes back empty); an empty bucket is kept.
            if (!held.is(net.minecraft.world.item.Items.BUCKET)) useUp(player, hand, held);
            if (old.kit() != null && old.kit() != net.minecraft.world.item.Items.BUCKET
                    && IGoByJake.orefishfarm.platform.Platform.get().craftingRemainder(new ItemStack(old.kit())).isEmpty()) give(player, new ItemStack(old.kit()));
            level.playSound(null, pos, h.look().equals("lava") ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1F, 1F);
            player.displayClientMessage(Component.translatable("message.orefishfarm.now_habitat", FishData.habitatName(h.id())), true);
            return InteractionResult.CONSUME;
        }
        // Charge Harvester: power role. Sneak with an empty hand to take it back out.
        if (held.is(Registry.CHARGE_HARVESTER.get()) && !sneak && state.getValue(ROLE) == TankRole.FISH) {
            Aquarium.convert(level, c, null, TankRole.POWER);
            Aquarium.placeCoil(level, pos); // the harvester stands in the clicked tank
            useUp(player, hand, held);
            level.playSound(null, pos, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 1F, 1F);
            return InteractionResult.CONSUME;
        }
        if (held.isEmpty() && sneak && state.getValue(ROLE) == TankRole.POWER) {
            boolean had = Aquarium.hasHarvester(level, c);
            Aquarium.convert(level, c, null, TankRole.FISH);
            if (had) give(player, new ItemStack(Registry.CHARGE_HARVESTER.get()));
            level.playSound(null, pos, SoundEvents.COPPER_BREAK, SoundSource.BLOCKS, 1F, 1F);
            return InteractionResult.CONSUME;
        }
        if (!sneak && !held.isEmpty()) {
            // A plain (dead) fish can't go in: say so.
            if (FishData.loaded() && FishData.fish(held) != null) {
                player.displayClientMessage(Component.translatable("message.orefishfarm.needs_live_fish"), true);
                return InteractionResult.CONSUME;
            }
            // Food: straight into the shared slots.
            if (FishData.loaded() && FishData.foodTicks(held) > 0 && FishData.fish(held) == null) {
                ItemStack rest = c.insertShared(held.copy());
                if (rest.getCount() != held.getCount()) {
                    if (!player.getAbilities().instabuild) held.setCount(rest.getCount());
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 1.2F);
                    return InteractionResult.CONSUME;
                }
            }
        }
        c.giveOldBuckets(player);
        if (player instanceof ServerPlayer sp) IGoByJake.orefishfarm.platform.Platform.get().openMenu(sp, c, c::writeMenu);
        return InteractionResult.CONSUME;
    }

    private static void useUp(Player player, InteractionHand hand, ItemStack held) {
        if (player.getAbilities().instabuild) return;
        ItemStack rem = IGoByJake.orefishfarm.platform.Platform.get().craftingRemainder(held);
        held.shrink(1);
        if (rem.isEmpty()) return;
        if (held.isEmpty()) player.setItemInHand(hand, rem);
        else give(player, rem);
    }

    private static void give(Player player, ItemStack s) {
        if (!player.getInventory().add(s)) player.drop(s, false);
    }

    /** Every tank position joined with this one (just itself when alone). */
    public static List<BlockPos> group(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof TankBlockEntity be) return be.controllerOrSelf().members();
        return new ArrayList<>(List.of(pos));
    }
}
