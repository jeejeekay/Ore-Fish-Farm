package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.TooltipEvents;
import IGoByJake.orefishfarm.client.ClientSetup;
import IGoByJake.orefishfarm.client.FishBucketRenderer;
import IGoByJake.orefishfarm.client.PipeClient;
import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import IGoByJake.orefishfarm.client.TankOutline;
import IGoByJake.orefishfarm.data.StatBars;
import IGoByJake.orefishfarm.fabric.FabricPlatform;
import IGoByJake.orefishfarm.voidliquid.VoidLiquid;
import IGoByJake.orefishfarm.voidliquid.VoidLiquidRenderer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourceReloadListenerKeys;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Hooks Fabric's client events up to the shared client code. */
public class OreFishFarmFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Messages from the server, and the way to send to it.
        for (var m : FabricPlatform.TO_CLIENT) listen(m);
        FabricPlatform.clientSender = ClientPlayNetworking::send;

        ClientSetup.screens();
        ClientSetup.renderers(new ClientSetup.Renderers() {
            @Override
            public <E extends Entity> void entity(EntityType<? extends E> type, EntityRendererProvider<E> provider) {
                EntityRendererRegistry.register(type, provider);
            }

            @Override
            @SuppressWarnings("deprecation")
            public <B extends BlockEntity> void blockEntity(BlockEntityType<? extends B> type, BlockEntityRendererProvider<B> provider) {
                BlockEntityRendererRegistry.register(type, provider);
            }
        });
        BuiltinItemRendererRegistry.INSTANCE.register(Registry.FISH_BUCKET.get(),
                (stack, mode, pose, buffers, light, overlay) -> FishBucketRenderer.get().renderByItem(stack, mode, pose, buffers, light, overlay));
        TooltipComponentCallback.EVENT.register(data -> data instanceof StatBars bars ? new StatBarsTooltip(bars) : null);
        ItemTooltipCallback.EVENT.register((stack, context, lines) -> TooltipEvents.addLines(stack, lines));

        // The tank: glass outside on the tripwire layer (drawn after the translucent one), the rest set per quad.
        BlockRenderLayerMap.INSTANCE.putBlock(Registry.FISH_TANK.get(), RenderType.tripwire());
        BlockRenderLayerMap.INSTANCE.putBlock(Registry.PIPE_TANK.get(), RenderType.translucent());
        ColorProviderRegistry.BLOCK.register(ClientSetup::tankColor, Registry.FISH_TANK.get());
        ColorProviderRegistry.BLOCK.register((state, level, pos, tint) -> ClientSetup.waterColor(tint), Registry.PIPE_TANK.get());
        ColorProviderRegistry.ITEM.register((stack, tint) -> ClientSetup.waterColor(tint), Registry.FISH_TANK.get(), Registry.PIPE_TANK.get());

        // Models: the fish shapes, bucket pictures and coil baked as extras; the tank's states wrapped.
        PreparableModelLoadingPlugin.register(
                (resources, executor) -> CompletableFuture.supplyAsync(() -> extraModels(resources), executor),
                (extras, plugin) -> {
                    plugin.addModels(extras);
                    Set<ResourceLocation> tankStates = new HashSet<>();
                    for (BlockState s : Registry.FISH_TANK.get().getStateDefinition().getPossibleStates())
                        tankStates.add(BlockModelShaper.stateToModelLocation(s));
                    plugin.modifyModelAfterBake().register((model, ctx) ->
                            model != null && tankStates.contains(ctx.id()) && !(model instanceof FabricTankModel) ? new FabricTankModel(model) : model);
                });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new AfterModels());

        // The void liquid's look: its textures, and the starfield drawn over it.
        FluidRenderHandlerRegistry.INSTANCE.register(VoidLiquid.SOURCE.get(), VoidLiquid.FLOWING.get(), new SimpleFluidRenderHandler(
                new ResourceLocation(OreFishFarm.MODID, "block/void_liquid_still"), new ResourceLocation(OreFishFarm.MODID, "block/void_liquid_flow")));
        CoreShaderRegistrationCallback.EVENT.register(ctx -> ctx.register(VoidLiquidRenderer.SHADER, DefaultVertexFormat.POSITION, VoidLiquidRenderer::setShader));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> VoidLiquidRenderer.tick());
        WorldRenderEvents.BEFORE_ENTITIES.register(ctx -> VoidLiquidRenderer.render(ctx.matrixStack(), ctx.camera().getPosition()));

        // Pipes' fish, the tank outline.
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> PipeClient.render(ctx.matrixStack(), ctx.camera().getPosition(), ctx.tickDelta()));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> PipeClient.logout());
        WorldRenderEvents.BLOCK_OUTLINE.register((world, outline) -> !TankOutline.skipVanilla(outline.blockPos()));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> TankOutline.render(ctx.matrixStack(), ctx.camera().getPosition()));

        // The tackle bubble on container screens.
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            ScreenEvents.afterRender(screen).register((s, graphics, mx, my, delta) -> TackleBubble.render(s, graphics, mx, my));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, button) -> !TackleBubble.click(s, mx, my));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, mx, my, button) -> !TackleBubble.release(s, mx, my));
        });
    }

    private static <M> void listen(FabricPlatform.Message<M> m) {
        ClientPlayNetworking.registerGlobalReceiver(m.id(), (client, listener, buf, sender) -> {
            M msg = m.read().apply(buf);
            client.execute(() -> m.clientHandle().accept(msg));
        });
    }

    private static Collection<ResourceLocation> extraModels(ResourceManager resources) {
        List<ResourceLocation> out = new ArrayList<>();
        ClientSetup.extraModels(resources, out::add);
        return out;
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
