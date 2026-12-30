package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.TooltipEvents;
import IGoByJake.orefishfarm.client.ClientSetup;
import IGoByJake.orefishfarm.client.GlassMode;
import IGoByJake.orefishfarm.client.PipeClient;
import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import IGoByJake.orefishfarm.client.TankOutline;
import IGoByJake.orefishfarm.data.StatBars;
import IGoByJake.orefishfarm.fabric.FabricPlatform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourceReloadListenerKeys;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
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
            public <B extends BlockEntity> void blockEntity(BlockEntityType<? extends B> type, BlockEntityRendererProvider<B> provider) {
                BlockEntityRenderers.register(type, provider);
            }
        });
        ClientSetup.itemModels(net.minecraft.client.renderer.item.ItemModels.ID_MAPPER::put);
        TooltipComponentCallback.EVENT.register(data -> data instanceof StatBars bars ? new StatBarsTooltip(bars) : null);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> TooltipEvents.addLines(stack, lines));

        // The tank: glass outside on the tripwire layer (drawn after the translucent one), the rest set per quad.
        // Performance mods without that layer get it on the translucent one (GlassMode).
        net.minecraft.client.renderer.chunk.ChunkSectionLayer glass = GlassMode.NOW == GlassMode.OWN_LAYER ? net.minecraft.client.renderer.chunk.ChunkSectionLayer.TRIPWIRE : net.minecraft.client.renderer.chunk.ChunkSectionLayer.TRANSLUCENT;
        BlockRenderLayerMap.putBlock(Registry.FISH_TANK.get(), glass);
        BlockRenderLayerMap.putBlock(Registry.PIPE_TANK.get(), glass);
        ColorProviderRegistry.BLOCK.register(ClientSetup::tankColor, Registry.FISH_TANK.get());
        ColorProviderRegistry.BLOCK.register((state, level, pos, tint) -> ClientSetup.waterColor(tint), Registry.PIPE_TANK.get());

        // Models: the coil baked as an extra; the tank's and pipe's states wrapped.
        net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(plugin -> {
            plugin.addModel(FabricTankModel.COIL, net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel.blockStateModel(IGoByJake.orefishfarm.client.TankExtrasModel.COIL));
            plugin.modifyBlockModelAfterBake().register((model, ctx) -> {
                if (ctx.state().is(Registry.FISH_TANK.get()) && !(model instanceof FabricTankModel)) return new FabricTankModel(model);
                if (ctx.state().is(Registry.PIPE_TANK.get()) && !(model instanceof FabricPipeModel)) return new FabricPipeModel(model);
                return model;
            });
        });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new AfterModels());

        // Pipes' fish, the tank outline.
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> PipeClient.render(ctx.matrixStack(), ctx.camera().getPosition(), ctx.tickCounter().getGameTimeDeltaPartialTick(false)));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> PipeClient.logout());
        WorldRenderEvents.BLOCK_OUTLINE.register((world, outline) -> !TankOutline.skipVanilla(outline.blockPos()));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> TankOutline.render(ctx.matrixStack(), ctx.camera().getPosition()));

        // The tackle bubble on container screens.
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            ScreenEvents.afterRender(screen).register((s, graphics, mx, my, delta) -> TackleBubble.render(s, graphics, mx, my));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, button) -> !TackleBubble.click(s, mx, my));
            ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, across, delta) -> !TackleBubble.scroll(s, mx, my, delta));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, mx, my, button) -> !TackleBubble.release(s, mx, my));
        });
    }

    @SuppressWarnings("unchecked")
    private static <M> void listen(FabricPlatform.Message<M> m) {
        // (handlers run on the client's own thread)
        ClientPlayNetworking.registerGlobalReceiver(m.type(), (p, ctx) -> m.clientHandle().accept((M) p.message()));
    }

    /** After the models are baked again: drop the shared caches of baked parts. */
    private static final class AfterModels implements IdentifiableResourceReloadListener, ResourceManagerReloadListener {
        @Override
        public ResourceLocation getFabricId() {
            return OreFishFarm.id("after_models");
        }

        @Override
        public Collection<ResourceLocation> getFabricDependencies() {
            return List.of(ResourceReloadListenerKeys.MODELS);
        }

        @Override
        public void onResourceManagerReload(ResourceManager resources) {
            ClientSetup.modelsBaked();
        }
    }
}
