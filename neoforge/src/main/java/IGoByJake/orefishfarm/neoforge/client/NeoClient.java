package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.TooltipEvents;
import IGoByJake.orefishfarm.client.ClientSetup;
import IGoByJake.orefishfarm.client.GlassOrder;
import IGoByJake.orefishfarm.client.PipeClient;
import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import IGoByJake.orefishfarm.client.TankOutline;
import IGoByJake.orefishfarm.data.StatBars;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;


/** Hooks NeoForge's client events up to the shared client code. */
public final class NeoClient {
    private NeoClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterEvent e) -> {
            e.register(ClientRegistries.ITEM_MODEL_TYPE, r -> ClientSetup.itemModels(r::register));
            e.register(ClientRegistries.MENU_SCREEN, r -> ClientSetup.screens(new ClientSetup.Screens() {
                @Override
                public <M extends net.minecraft.world.inventory.AbstractContainerMenu, U extends net.minecraft.client.gui.screens.Screen & net.minecraft.client.gui.screens.inventory.MenuAccess<M>>
                void register(net.minecraft.world.inventory.MenuType<? extends M> type, net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<M, U> screen) {
                    r.register(BuiltInRegistries.MENU.getKey(type), screen);
                }
            }));
            e.register(ClientRegistries.ENTITY_RENDERER, r -> ClientSetup.renderers(new ClientSetup.Renderers() {
                @Override
                public <E extends Entity> void entity(EntityType<? extends E> type, EntityRendererProvider<E> provider) {
                    r.register(BuiltInRegistries.ENTITY_TYPE.getKey(type), provider);
                }

                @Override
                public <B extends BlockEntity, S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState> void blockEntity(BlockEntityType<? extends B> type, BlockEntityRendererProvider<B, S> provider) {}
            }));
            e.register(ClientRegistries.BLOCK_ENTITY_RENDERER, r -> ClientSetup.renderers(new ClientSetup.Renderers() {
                @Override
                public <E extends Entity> void entity(EntityType<? extends E> type, EntityRendererProvider<E> provider) {}

                @Override
                public <B extends BlockEntity, S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState> void blockEntity(BlockEntityType<? extends B> type, BlockEntityRendererProvider<B, S> provider) {
                    r.register(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), provider);
                }
            }));
        });
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent e) -> e.register(StatBars.class, StatBarsTooltip::new));
        modBus.addListener(NeoTankModel::register);
        modBus.addListener(NeoTankModel::wrap);
        modBus.addListener((ModelEvent.BakingCompleted e) -> ClientSetup.modelsBaked());
        modBus.addListener((RegisterColorHandlersEvent.BlockTintSources e) -> {
            e.register(java.util.List.of(ClientSetup.tankTint()), Registry.FISH_TANK.get());
            e.register(java.util.List.of(ClientSetup.waterTint()), Registry.PIPE_TANK.get());
        });

        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener((ItemTooltipEvent e) -> TooltipEvents.addLines(e.getItemStack(), e.getToolTip()));
        bus.addListener((RenderTooltipEvent.GatherComponents e) -> TooltipEvents.swapStatBars(e.getTooltipElements()));
        bus.addListener((net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent e) -> {
            if (TankOutline.skipVanilla(e.getBlockPos())) e.setCanceled(true);
        });
        bus.addListener((net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent e) -> PipeClient.render(e.getPoseStack(), e.getSubmitNodeCollector(), e.getLevelRenderState().cameraRenderState, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)));
        bus.addListener((net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent e) -> TankOutline.render(e.getPoseStack(), e.getSubmitNodeCollector(), e.getLevelRenderState().cameraRenderState.pos));
        bus.addListener((net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent e) -> GlassOrder.frame(e.getLevelRenderState().cameraRenderState.pos));
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> PipeClient.logout());
        bus.addListener((ScreenEvent.Render.Post e) -> TackleBubble.render(e.getScreen(), e.getGuiGraphics(), e.getGuiGraphics().mouseX(), e.getGuiGraphics().mouseY()));
        bus.addListener((RenderTooltipEvent.Pre e) -> {
            if (TackleBubble.hideTooltip(e.getX(), e.getY())) e.setCanceled(true);
        });
        bus.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
            if (TackleBubble.click(e.getScreen(), e.getMouseX(), e.getMouseY())) e.setCanceled(true);
        });
        bus.addListener((ScreenEvent.MouseScrolled.Pre e) -> {
            if (TackleBubble.scroll(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getScrollDeltaY())) e.setCanceled(true);
        });
        bus.addListener((ScreenEvent.MouseButtonReleased.Pre e) -> {
            if (TackleBubble.release(e.getScreen(), e.getMouseX(), e.getMouseY())) e.setCanceled(true);
        });
    }
}
