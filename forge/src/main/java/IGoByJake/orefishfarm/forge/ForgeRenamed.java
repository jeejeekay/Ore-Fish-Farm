package IGoByJake.orefishfarm.forge;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.Renamed;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.MissingMappingsEvent;

/** Saved items, blocks and mobs under old ids load as the new ones (see {@link Renamed}). */
@Mod.EventBusSubscriber(modid = OreFishFarm.MODID)
public final class ForgeRenamed {
    private ForgeRenamed() {}

    @SubscribeEvent
    public static void onMissing(MissingMappingsEvent event) {
        remap(event, ForgeRegistries.Keys.ITEMS, ForgeRegistries.ITEMS, "quicreate");
        remap(event, ForgeRegistries.Keys.ITEMS, ForgeRegistries.ITEMS, OreFishFarm.MODID);
        remap(event, ForgeRegistries.Keys.ENTITY_TYPES, ForgeRegistries.ENTITY_TYPES, OreFishFarm.MODID);
        for (var m : event.getMappings(ForgeRegistries.Keys.ITEMS, OreFishFarm.MODID)) {
            if (Renamed.OLD_TANKS.contains(m.getKey().getPath())) m.remap(Registry.FISH_TANK.get().asItem());
            else if (Renamed.GONE.contains(m.getKey().getPath())) m.ignore();
        }
        for (var m : event.getMappings(ForgeRegistries.Keys.BLOCKS, OreFishFarm.MODID))
            if (Renamed.OLD_TANKS.contains(m.getKey().getPath())) m.remap(Registry.FISH_TANK.get());
    }

    private static <T> void remap(MissingMappingsEvent event, net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<T>> key,
                                  IForgeRegistry<T> registry, String namespace) {
        for (var m : event.getMappings(key, namespace)) {
            ResourceLocation to = Renamed.fix(m.getKey());
            if (!to.equals(m.getKey()) && registry.containsKey(to)) m.remap(registry.getValue(to));
        }
    }
}
