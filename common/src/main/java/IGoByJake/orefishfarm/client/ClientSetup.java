package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.data.FishData;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;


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

        <B extends BlockEntity, S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState> void blockEntity(BlockEntityType<? extends B> type, BlockEntityRendererProvider<B, S> provider);
    }

    public static void renderers(Renderers r) {
        r.blockEntity(Registry.FISH_TANK_BE.get(), AquariumRenderer::new);
        r.entity(Registry.ORE_FISHING_HOOK.get(), TackleBobberRenderer::new);
        // vanilla's bobber: swapped where Minecraft makes its renderers (each loader's EntityRenderersMixin), a renderer can only be registered once
        for (var fish : Registry.FISH_MOBS) r.entity(fish.get(), own(OreFishRenderer::new));
        r.entity(Registry.DATA_FISH_MOB.get(), OreFishRenderer::new);
    }

    /** A factory of its own for each mob: Minecraft won't register the same object twice. */
    private static <E extends Entity> EntityRendererProvider<E> own(EntityRendererProvider<E> provider) {
        return context -> provider.create(context);
    }

    /** The item model types used in assets/orefishfarm/items. */
    public static void itemModels(java.util.function.BiConsumer<net.minecraft.resources.Identifier, com.mojang.serialization.MapCodec<? extends net.minecraft.client.renderer.item.ItemModel.Unbaked>> r) {
        r.accept(IGoByJake.orefishfarm.OreFishFarm.id("layers"), LayeredItemModel.Unbaked.CODEC);
        r.accept(IGoByJake.orefishfarm.OreFishFarm.id("fish_bucket"), FishBucketModel.Unbaked.CODEC);
    }

    /** After models are baked again. */
    public static void modelsBaked() {
        FishRender.clearCache();
        TankExtrasModel.clearCache();
    }

    /** The fish tank's tint: the water-look fill takes its colour from the tank's habitat file. */
    public static net.minecraft.client.color.block.BlockTintSource tankTint() {
        return new net.minecraft.client.color.block.BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return 0xFF000000 | WATER;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return level.getBlockEntity(pos) instanceof TankBlockEntity t ? 0xFF000000 | FishData.habitat(t.habitat()).color() : color(state);
            }
        };
    }

    /** The pipe tank's water. */
    public static net.minecraft.client.color.block.BlockTintSource waterTint() {
        return state -> TankExtrasModel.WATER << 24 | WATER;
    }
}
