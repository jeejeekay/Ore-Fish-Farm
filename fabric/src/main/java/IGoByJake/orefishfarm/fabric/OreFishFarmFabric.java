package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.Network;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.pipe.PipeNetworks;
import IGoByJake.orefishfarm.tackle.TackleEvents;
import IGoByJake.orefishfarm.VoidBucket;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Ore Fish Farming and Pipes on Fabric: registers everything through {@link OreFishFarm#init()} and hooks Fabric's events up. */
public class OreFishFarmFabric implements ModInitializer {
    private static boolean createHooked;

    @Override
    public void onInitialize() {
        OreFishFarm.init();

        for (var fish : Registry.FISH_MOBS) {
            FabricDefaultAttributeRegistry.register(fish.get(), AbstractFish.createAttributes());
            SpawnPlacements.register(fish.get(), net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    WaterAnimal::checkSurfaceWaterAnimalSpawnRules);
        }
        FabricDefaultAttributeRegistry.register(Registry.DATA_FISH_MOB.get(), AbstractFish.createAttributes());

        // Inventories and power: what pipes, hoppers and other mods see on a tank.
        ItemStorage.SIDED.registerForBlockEntity((be, side) -> FabricItems.expose(be.automation()), Registry.FISH_TANK_BE.get());
        if (FabricLoader.getInstance().isModLoaded("team_reborn_energy")) FabricEnergy.register(Registry.FISH_TANK_BE.get());

        CustomIngredientSerializer.register(FabricFishIngredient.SERIALIZER);

        // The data files: fish, foods, crossbreeds, habitats, genes, tackle; and the fish_in_fishing list.
        var data = ResourceManagerHelper.get(PackType.SERVER_DATA);
        FishData.reloadListeners((id, listener) -> data.registerReloadListener(new Named(id, listener)));
        data.registerReloadListener(new Named(OreFishFarm.id("fish_in_fishing"), new FabricLoot.FishList()));

        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> Network.datapackSync(player.server, player));
        ServerLifecycleEvents.SERVER_STARTED.register(FabricLoot::indexTables);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, ok) -> FabricLoot.indexTables(server));
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            // With Create: aquariums warmed by heat fish count as boiler heaters.
            if (!createHooked) {
                createHooked = true;
                IGoByJake.orefishfarm.compat.CreateHeat.registerBoilerHeater(Registry.FISH_TANK.get());
            }
        });

        UseItemCallback.EVENT.register((player, level, hand) -> {
            InteractionResult r = TackleEvents.useItem(player, hand);
            if (r == null) r = VoidBucket.useItem(player, level, hand);
            return r == null ? InteractionResultHolder.pass(player.getItemInHand(hand)) : new InteractionResultHolder<>(r, player.getItemInHand(hand));
        });
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            net.minecraft.world.InteractionResult r = IGoByJake.orefishfarm.entity.Stranded.interact(player, entity, hand);
            return r == null ? net.minecraft.world.InteractionResult.PASS : r;
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> TackleEvents.entityLeft(entity));
        ServerTickEvents.END_WORLD_TICK.register(PipeNetworks::levelTick);
        ServerTickEvents.START_WORLD_TICK.register(IGoByJake.orefishfarm.fishing.LiveCatch::tick);
    }

    /** A data reload listener with the id Fabric orders them by. */
    private record Named(ResourceLocation id, PreparableReloadListener inner) implements IdentifiableResourceReloadListener {
        @Override
        public ResourceLocation getFabricId() {
            return this.id;
        }

        @Override
        public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager resources, ProfilerFiller prepare, ProfilerFiller apply,
                                              Executor background, Executor game) {
            return this.inner.reload(barrier, resources, prepare, apply, background, game);
        }

        @Override
        public String getName() {
            return this.inner.getName();
        }
    }
}
