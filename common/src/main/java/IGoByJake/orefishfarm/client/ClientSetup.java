package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.data.FishData;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** The client's setup, called by each loader's own client entry point at the matching moment. */
public final class ClientSetup {
    /** Tank water in the item: vanilla's animated water texture, tinted a clear aquarium blue. */
    private static final int WATER = 0x3F9FE4;

    private ClientSetup() {}

    /** Where menu screens are registered (MenuScreens.register, or the loader's own event where that is closed). */
    public interface Screens {
        <M extends net.minecraft.world.inventory.AbstractContainerMenu, U extends net.minecraft.client.gui.screens.Screen & net.minecraft.client.gui.screens.inventory.MenuAccess<M>>
        void register(net.minecraft.world.inventory.MenuType<? extends M> type, MenuScreens.ScreenConstructor<M, U> screen);
    }

    public static void screens(Screens r) {
        r.register(Registry.AQUARIUM_MENU.get(), AquariumScreen::new);
        r.register(Registry.PIPE_MENU.get(), PipeScreen::new);
    }

    /** Where renderers are registered. */
    public interface Renderers {
        <E extends Entity> void entity(EntityType<? extends E> type, EntityRendererProvider<E> provider);

        <B extends BlockEntity> void blockEntity(BlockEntityType<? extends B> type, BlockEntityRendererProvider<B> provider);
    }

    public static void renderers(Renderers r) {
        r.blockEntity(Registry.FISH_TANK_BE.get(), AquariumRenderer::new);
        r.entity(Registry.ORE_FISHING_HOOK.get(), TackleBobberRenderer::new);
        r.entity(EntityType.FISHING_BOBBER, TackleBobberRenderer::new);
        for (var fish : Registry.FISH_MOBS) r.entity(fish.get(), OreFishRenderer::new);
        r.entity(Registry.DATA_FISH_MOB.get(), OreFishRenderer::new);
    }

    /** The extra models to bake (the tank's coil; items' models come from assets/orefishfarm/items). */
    public static void extraModels(Consumer<ResourceLocation> add) {
        TankExtrasModel.registerModels(add);
    }

    /** The item model types used in assets/orefishfarm/items. */
    public static void itemModels(java.util.function.BiConsumer<net.minecraft.resources.ResourceLocation, com.mojang.serialization.MapCodec<? extends net.minecraft.client.renderer.item.ItemModel.Unbaked>> r) {
        r.accept(IGoByJake.orefishfarm.OreFishFarm.id("layers"), LayeredItemModel.Unbaked.CODEC);
        r.accept(IGoByJake.orefishfarm.OreFishFarm.id("fish_bucket"), FishBucketModel.Unbaked.CODEC);
    }

    /** After models are baked again. */
    public static void modelsBaked() {
        FishRender.clearCache();
        TankExtrasModel.clearCache();
    }

    /** The fish tank's tint: the water-look fill takes its colour from the tank's habitat file. */
    public static int tankColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tint) {
        if (tint != 0) return -1;
        if (level != null && pos != null && level.getBlockEntity(pos) instanceof TankBlockEntity t) return FishData.habitat(t.habitat()).color();
        return WATER;
    }

    /** The pipe tank's water. */
    public static int waterColor(int tint) {
        return tint == 0 ? WATER : -1;
    }
}
