package IGoByJake.orefishfarm.forge.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.TooltipEvents;
import IGoByJake.orefishfarm.client.ClientSetup;
import IGoByJake.orefishfarm.client.PipeClient;
import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import IGoByJake.orefishfarm.client.TankOutline;
import IGoByJake.orefishfarm.data.StatBars;
import IGoByJake.orefishfarm.voidliquid.VoidLiquidRenderer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.IOException;

/** Hooks Forge's client events up to the shared client code. */
public final class ForgeClient {
    private ForgeClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(ClientSetup::screens));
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
        modBus.addListener((ModelEvent.RegisterAdditional e) -> ClientSetup.extraModels(Minecraft.getInstance().getResourceManager(), e::register));
        modBus.addListener(ForgeTankModel::wrap);
        modBus.addListener((ModelEvent.BakingCompleted e) -> ClientSetup.modelsBaked());
        modBus.addListener((RegisterColorHandlersEvent.Block e) -> {
            e.register(ClientSetup::tankColor, Registry.FISH_TANK.get());
            e.register((state, level, pos, tint) -> ClientSetup.waterColor(tint), Registry.PIPE_TANK.get());
        });
        modBus.addListener((RegisterColorHandlersEvent.Item e) ->
                e.register((stack, tint) -> ClientSetup.waterColor(tint), Registry.FISH_TANK.get(), Registry.PIPE_TANK.get()));
        modBus.addListener((RegisterShadersEvent e) -> {
            try {
                e.registerShader(new ShaderInstance(e.getResourceProvider(), VoidLiquidRenderer.SHADER, DefaultVertexFormat.POSITION),
                        VoidLiquidRenderer::setShader);
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        });

        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener((ItemTooltipEvent e) -> TooltipEvents.addLines(e.getItemStack(), e.getToolTip()));
        bus.addListener((RenderTooltipEvent.GatherComponents e) -> TooltipEvents.swapStatBars(e.getItemStack(), e.getTooltipElements()));
        bus.addListener((RenderHighlightEvent.Block e) -> {
            if (TankOutline.skipVanilla(e.getTarget().getBlockPos())) e.setCanceled(true);
        });
        bus.addListener((RenderLevelStageEvent e) -> {
            var stage = e.getStage();
            if (stage == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) VoidLiquidRenderer.render(e.getPoseStack(), e.getCamera().getPosition());
            else if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) PipeClient.render(e.getPoseStack(), e.getCamera().getPosition(), e.getPartialTick());
            else if (stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) TankOutline.render(e.getPoseStack(), e.getCamera().getPosition());
        });
        bus.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) VoidLiquidRenderer.tick();
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> PipeClient.logout());
        bus.addListener((ScreenEvent.Render.Post e) -> TackleBubble.render(e.getScreen(), e.getGuiGraphics(), e.getMouseX(), e.getMouseY()));
        bus.addListener((RenderTooltipEvent.Pre e) -> {
            if (TackleBubble.hideTooltip(e.getX(), e.getY())) e.setCanceled(true);
        });
        bus.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
            if (TackleBubble.click(e.getScreen(), e.getMouseX(), e.getMouseY())) e.setCanceled(true);
        });
        bus.addListener((ScreenEvent.MouseButtonReleased.Pre e) -> {
            if (TackleBubble.release(e.getScreen(), e.getMouseX(), e.getMouseY())) e.setCanceled(true);
        });
    }
}
