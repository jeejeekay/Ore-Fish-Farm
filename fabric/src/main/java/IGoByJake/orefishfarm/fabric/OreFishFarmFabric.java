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
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.level.levelgen.Heightmap;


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
        var data = net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(PackType.SERVER_DATA);
        FishData.reloadListeners((id, listener) -> data.registerReloadListener(id, listener));
        net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
            if (!client) IGoByJake.orefishfarm.data.JsonReload.ready();
        });
        data.registerReloadListener(OreFishFarm.id("fish_in_fishing"), new FabricLoot.FishList());

        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> Network.datapackSync(player.level().getServer(), player));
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
            return r == null ? InteractionResult.PASS : r;
        });
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            net.minecraft.world.InteractionResult r = IGoByJake.orefishfarm.entity.Stranded.interact(player, entity, hand);
            return r == null ? net.minecraft.world.InteractionResult.PASS : r;
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> TackleEvents.entityLeft(entity));
        ServerTickEvents.END_LEVEL_TICK.register(PipeNetworks::levelTick);
        ServerTickEvents.START_LEVEL_TICK.register(IGoByJake.orefishfarm.fishing.LiveCatch::tick);
    }
}
