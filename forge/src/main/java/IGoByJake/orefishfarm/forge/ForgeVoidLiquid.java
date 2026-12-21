package IGoByJake.orefishfarm.forge;

import IGoByJake.orefishfarm.voidliquid.VoidLiquid;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The void liquid's Forge parts: its fluid type (look, physics, sounds), fluids, block and bucket. */
final class ForgeVoidLiquid {
    private ForgeVoidLiquid() {}

    static final RegistryObject<FluidType> TYPE = ForgePlatform.registerFor(ForgeRegistries.Keys.FLUID_TYPES).register("void_liquid", () -> new VoidFluidType(
            FluidType.Properties.create()
                    .descriptionId("block.orefishfarm.void_liquid")
                    .density(3000).viscosity(6000).temperature(0)
                    .motionScale(0.0023D).canSwim(false).canDrown(true).canExtinguish(true)
                    .canConvertToSource(false).supportsBoating(false).fallDistanceModifier(0F)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));

    static final RegistryObject<FlowingFluid> SOURCE = ForgePlatform.<Fluid>registerFor(Registries.FLUID).register("void_liquid", () -> new ForgeFlowingFluid.Source(props()));
    static final RegistryObject<FlowingFluid> FLOWING = ForgePlatform.<Fluid>registerFor(Registries.FLUID).register("flowing_void_liquid", () -> new ForgeFlowingFluid.Flowing(props()));
    static final RegistryObject<LiquidBlock> BLOCK = ForgePlatform.<Block>registerFor(Registries.BLOCK).register("void_liquid",
            () -> new LiquidBlock(SOURCE, VoidLiquid.blockProperties()));
    static final RegistryObject<Item> BUCKET = ForgePlatform.<Item>registerFor(Registries.ITEM).register("void_bucket",
            () -> new BucketItem(SOURCE, VoidLiquid.bucketProperties()));

    private static ForgeFlowingFluid.Properties props() {
        return new ForgeFlowingFluid.Properties(TYPE, SOURCE, FLOWING)
                .bucket(BUCKET).block(BLOCK)
                .levelDecreasePerBlock(VoidLiquid.LEVEL_DECREASE).slopeFindDistance(VoidLiquid.SLOPE_DISTANCE)
                .tickRate(VoidLiquid.TICK_RATE).explosionResistance(VoidLiquid.EXPLOSION_RESISTANCE);
    }

    static VoidLiquid.Parts parts() {
        return new VoidLiquid.Parts(ForgePlatform.reg(SOURCE), ForgePlatform.reg(FLOWING), ForgePlatform.reg(BLOCK), ForgePlatform.reg(BUCKET));
    }
}
