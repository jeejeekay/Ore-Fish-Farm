package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.platform.Reg;
import IGoByJake.orefishfarm.voidliquid.VoidLiquid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/**
 * The void liquid on Fabric: its own flowing fluid (Forge's comes with a fluid type). It flows like the Forge one
 * (see {@link VoidLiquid}'s numbers); its look is registered by the client entry point.
 */
public abstract class FabricVoidLiquid extends FlowingFluid {
    static FlowingFluid SOURCE, FLOWING;
    static LiquidBlock BLOCK;
    static Item BUCKET;

    static VoidLiquid.Parts register() {
        SOURCE = net.minecraft.core.Registry.register(BuiltInRegistries.FLUID, OreFishFarm.id("void_liquid"), new Source());
        FLOWING = net.minecraft.core.Registry.register(BuiltInRegistries.FLUID, OreFishFarm.id("flowing_void_liquid"), new Flowing());
        BLOCK = net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK, OreFishFarm.id("void_liquid"), new LiquidBlock(SOURCE, VoidLiquid.blockProperties()));
        BUCKET = net.minecraft.core.Registry.register(BuiltInRegistries.ITEM, OreFishFarm.id("void_bucket"), new BucketItem(SOURCE, VoidLiquid.bucketProperties()));
        return new VoidLiquid.Parts(new Reg<>(OreFishFarm.id("void_liquid"), () -> SOURCE), new Reg<>(OreFishFarm.id("flowing_void_liquid"), () -> FLOWING),
                new Reg<>(OreFishFarm.id("void_liquid"), () -> BLOCK), new Reg<>(OreFishFarm.id("void_bucket"), () -> BUCKET));
    }

    @Override
    public Fluid getFlowing() {
        return FLOWING;
    }

    @Override
    public Fluid getSource() {
        return SOURCE;
    }

    @Override
    public Item getBucket() {
        return BUCKET;
    }

    @Override
    public boolean isSame(Fluid fluid) {
        return fluid == SOURCE || fluid == FLOWING;
    }

    @Override
    protected boolean canConvertToSource(Level level) {
        return false;
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
    }

    @Override
    protected int getSlopeFindDistance(LevelReader level) {
        return VoidLiquid.SLOPE_DISTANCE;
    }

    @Override
    protected int getDropOff(LevelReader level) {
        return VoidLiquid.LEVEL_DECREASE;
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return VoidLiquid.TICK_RATE;
    }

    @Override
    protected float getExplosionResistance() {
        return VoidLiquid.EXPLOSION_RESISTANCE;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction dir) {
        return false;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        return BLOCK.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
    }

    public static final class Source extends FabricVoidLiquid {
        @Override
        public boolean isSource(FluidState state) {
            return true;
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }
    }

    public static final class Flowing extends FabricVoidLiquid {
        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }
    }
}
