package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.TooltipEvents;
import IGoByJake.orefishfarm.client.ClientSetup;
import IGoByJake.orefishfarm.client.GlassOrder;
import IGoByJake.orefishfarm.client.PipeClient;
import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import IGoByJake.orefishfarm.client.TankOutline;
import IGoByJake.orefishfarm.data.StatBars;
import IGoByJake.orefishfarm.fabric.FabricPlatform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Collection;
import java.util.List;

/** Hooks Fabric's client events up to the shared client code. */
public class OreFishFarmFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Messages from the server, and the way to send to it.
        for (var m : FabricPlatform.TO_CLIENT) listen(m);
        FabricPlatform.clientSender = ClientPlayNetworking::send;

        ClientSetup.screens(net.minecraft.client.gui.screens.MenuScreens::register);
        ClientSetup.renderers(new ClientSetup.Renderers() {
            @Override
            public <E extends Entity> void entity(EntityType<? extends E> type, EntityRendererProvider<E> provider) {
                EntityRendererRegistry.register(type, provider);
            }

            @Override
            @SuppressWarnings("deprecation")
            public <B extends BlockEntity, S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState> void blockEntity(BlockEntityType<? extends B> type, BlockEntityRendererProvider<B, S> provider) {
                BlockEntityRenderers.register(type, provider);
            }
        });
        ClientSetup.itemModels(net.minecraft.client.renderer.item.ItemModels.ID_MAPPER::put);
        ClientTooltipComponentCallback.EVENT.register(data -> data instanceof StatBars bars ? new StatBarsTooltip(bars) : null);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> TooltipEvents.addLines(stack, lines));

        BlockColorRegistry.register(List.of(ClientSetup.tankTint()), Registry.FISH_TANK.get());
        BlockColorRegistry.register(List.of(ClientSetup.waterTint()), Registry.PIPE_TANK.get());

        // Models: the coil baked as an extra; the tank's states wrapped.
        net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(plugin -> {
            plugin.addModel(FabricTankModel.COIL, net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel.blockStateModel(IGoByJake.orefishfarm.client.TankExtrasModel.COIL));
            plugin.modifyBlockModelAfterBake().register((model, ctx) -> {
                if (ctx.state().is(Registry.FISH_TANK.get()) && !(model instanceof FabricTankModel)) return new FabricTankModel(model);
                return model;
            });
        });
        var assets = net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(PackType.CLIENT_RESOURCES);
        assets.registerReloadListener(OreFishFarm.id("after_models"), (ResourceManagerReloadListener) resources -> ClientSetup.modelsBaked());
        assets.addListenerOrdering(net.fabricmc.fabric.api.resource.v1.reloader.ResourceReloaderKeys.Client.MODELS, OreFishFarm.id("after_models"));

        // Pipes' fish, the tank outline.
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> PipeClient.render(ctx.poseStack(), ctx.submitNodeCollector(), ctx.levelState().cameraRenderState, net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)));
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> GlassOrder.frame(ctx.levelState().cameraRenderState.pos));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> PipeClient.logout());
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, outline) -> !TankOutline.skipVanilla(outline.pos()));
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> TankOutline.render(ctx.poseStack(), ctx.submitNodeCollector(), ctx.levelState().cameraRenderState.pos));

        // The tackle bubble on container screens.
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            ScreenEvents.afterExtract(screen).register((s, graphics, mx, my, delta) -> TackleBubble.render(s, graphics, mx, my));
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !TackleBubble.click(s, click.x(), click.y()));
            ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, across, delta) -> !TackleBubble.scroll(s, mx, my, delta));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, click) -> !TackleBubble.release(s, click.x(), click.y()));
        });
    }

    @SuppressWarnings("unchecked")
    private static <M> void listen(FabricPlatform.Message<M> m) {
        // (handlers run on the client's own thread)
        ClientPlayNetworking.registerGlobalReceiver(m.type(), (p, ctx) -> m.clientHandle().accept((M) p.message()));
    }
}
