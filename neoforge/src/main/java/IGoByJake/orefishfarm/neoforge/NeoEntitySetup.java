package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = OreFishFarm.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class NeoEntitySetup {
    private NeoEntitySetup() {}

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        for (var fish : Registry.FISH_MOBS) event.put(fish.get(), AbstractFish.createAttributes().build());
        event.put(Registry.DATA_FISH_MOB.get(), AbstractFish.createAttributes().build());
    }

    @SubscribeEvent
    public static void onSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        // Natural spawns come from biome modifiers (data/orefishfarm/forge/biome_modifier); this is where they may appear.
        for (var fish : Registry.FISH_MOBS) {
            event.register(fish.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    WaterAnimal::checkSurfaceWaterAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

}
