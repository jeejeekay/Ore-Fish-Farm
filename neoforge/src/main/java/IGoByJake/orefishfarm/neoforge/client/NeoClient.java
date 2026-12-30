package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.TooltipEvents;
import IGoByJake.orefishfarm.client.ClientSetup;
import IGoByJake.orefishfarm.client.PipeClient;
import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import IGoByJake.orefishfarm.client.TankOutline;
import IGoByJake.orefishfarm.data.StatBars;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;


/** Hooks NeoForge's client events up to the shared client code. */
public final class NeoClient {
    private NeoClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return IGoByJake.orefishfarm.client.FishBucketRenderer.get();
            }
        }, Registry.FISH_BUCKET.get()));
        modBus.addListener((RegisterMenuScreensEvent e) -> ClientSetup.screens(e::register));
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent e) -> e.register(StatBars.class, StatBarsTooltip::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> ClientSetup.renderers(new ClientSetup.Renderers() {
            @Override
            public <E extends Entity> void entity(EntityType<? extends E> type, EntityRendererProvider<E> provider) {
                e.registerEntityRenderer(type, provider);
            }

            @Override
            public <B extends BlockEntity> void blockEntity(BlockEntityType<? extends B> type, BlockEntityRendererProvider<B> provider) {
                e.registerBlockEntityRenderer(type, provider);
            }
        }));
        modBus.addListener((ModelEvent.RegisterAdditional e) -> ClientSetup.extraModels(Minecraft.getInstance().getResourceManager(), id -> e.register(net.minecraft.client.resources.model.ModelResourceLocation.standalone(id))));
        // the pipes' glass: their models name this layer
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterNamedRenderTypesEvent e) -> e.register(IGoByJake.orefishfarm.OreFishFarm.id("glass"),
                IGoByJake.orefishfarm.client.GlassMode.NOW == IGoByJake.orefishfarm.client.GlassMode.OWN_LAYER ? net.minecraft.client.renderer.RenderType.tripwire() : net.minecraft.client.renderer.RenderType.translucent(),
                net.neoforged.neoforge.client.NeoForgeRenderTypes.ITEM_LAYERED_TRANSLUCENT.get()));
        modBus.addListener(NeoTankModel::wrap);
        modBus.addListener(NeoPipeModel::wrap);
        modBus.addListener((ModelEvent.BakingCompleted e) -> ClientSetup.modelsBaked());
        modBus.addListener((RegisterColorHandlersEvent.Block e) -> {
            e.register(ClientSetup::tankColor, Registry.FISH_TANK.get());
            e.register((state, level, pos, tint) -> ClientSetup.waterColor(tint), Registry.PIPE_TANK.get());
        });
        modBus.addListener((RegisterColorHandlersEvent.Item e) ->
                e.register((stack, tint) -> 0xFF000000 | ClientSetup.waterColor(tint), // item tints carry alpha from 1.21
                        Registry.FISH_TANK.get(), Registry.PIPE_TANK.get()));

        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener((ItemTooltipEvent e) -> TooltipEvents.addLines(e.getItemStack(), e.getToolTip()));
        bus.addListener((RenderTooltipEvent.GatherComponents e) -> TooltipEvents.swapStatBars(e.getTooltipElements()));
        bus.addListener((RenderHighlightEvent.Block e) -> {
            if (TankOutline.skipVanilla(e.getTarget().getBlockPos())) e.setCanceled(true);
        });
        bus.addListener((RenderLevelStageEvent e) -> {
            var stage = e.getStage();
            if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) PipeClient.render(e.getPoseStack(), e.getCamera().getPosition(), e.getPartialTick().getGameTimeDeltaPartialTick(false));
            else if (stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) TankOutline.render(e.getPoseStack(), e.getCamera().getPosition());
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> PipeClient.logout());
        bus.addListener((ScreenEvent.Render.Post e) -> TackleBubble.render(e.getScreen(), e.getGuiGraphics(), e.getMouseX(), e.getMouseY()));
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
