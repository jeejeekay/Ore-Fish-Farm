package IGoByJake.orefishfarm;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.MissingMappingsEvent;

import java.util.Map;
import java.util.Set;

/**
 * Old ids that still load. Two moves:
 * <ul>
 *   <li>Fish and products that moved here from Quicreate (2.20.0): {@code quicreate:<id>} loads as
 *       {@code orefishfarm:<id>}.</li>
 *   <li>Fish ids renamed to match their names (before the 1.0.0 release): {@code obsidian_fish} is now {@code obsidmarlin},
 *       {@code ferrofin} {@code ironpaima}, {@code gilded_carp} {@code dorado}, {@code zincray} and later {@code sturginc} {@code sturgzinc},
 *       {@code brass_bream} and later {@code brasszino} {@code sea_brass}, {@code furry_trout} {@code fur_bearing_trout},
 *       {@code stone_fish} {@code stonefish} (and their mobs and spawn eggs).</li>
 *   <li>The Charge Harvester's id now matches its name: {@code dynamo_coil} loads as {@code charge_harvester}.</li>
 * </ul>
 * Also the test builds' old Breeding and Power Tanks (blocks and items) load as Fish Tanks.
 * Saved items and mobs remap through missing mappings; species names saved inside fish buckets and data fish are
 * read through {@link #fix}.
 */
@Mod.EventBusSubscriber(modid = OreFishFarm.MODID)
public final class Renamed {
    static final Set<String> FROM_QUICREATE = Set.of("glass_eel", "glass_tooth", "furry_trout", "stone_fish", "pebbled_scale",
            "mudskipper", "mud_blob", "sandshark", "sandy_teeth", "red_lampfish");

    /** Old id paths (test builds before 1.0.0) to the new ones: the fish, and the Charge Harvester. */
    static final Map<String, String> RENAMED = Map.ofEntries(
            Map.entry("obsidian_fish", "obsidmarlin"),
            Map.entry("ferrofin", "ironpaima"),
            Map.entry("gilded_carp", "dorado"),
            Map.entry("zincray", "sturgzinc"),
            Map.entry("sturginc", "sturgzinc"),
            Map.entry("brass_bream", "sea_brass"),
            Map.entry("brasszino", "sea_brass"),
            Map.entry("furry_trout", "fur_bearing_trout"),
            Map.entry("stone_fish", "stonefish"),
            Map.entry("dynamo_coil", "charge_harvester"));

    /** Pre-1.0 test-build Lava and Void Rods: gone (lava/void fishing is tackle now); dropped without a warning. */
    static final Set<String> GONE = Set.of("lava_rod", "void_rod");

    /** Pre-1.0 test-build Breeding and Power Tanks (blocks and items): now plain Fish Tanks. */
    static final Set<String> OLD_TANKS = Set.of("breeding_tank", "power_tank");

    private Renamed() {}

    /** The new path for an old one (also the spawn eggs: {@code <old>_spawn_egg}), or the path unchanged. */
    static String path(String p) {
        String n = RENAMED.get(p);
        if (n != null) return n;
        if (p.endsWith("_spawn_egg")) {
            n = RENAMED.get(p.substring(0, p.length() - "_spawn_egg".length()));
            if (n != null) return n + "_spawn_egg";
        }
        return p;
    }

    /** The id a saved name stands for now. */
    public static ResourceLocation fix(ResourceLocation id) {
        if (id == null) return null;
        if (id.getNamespace().equals("quicreate") && FROM_QUICREATE.contains(id.getPath()))
            return new ResourceLocation(OreFishFarm.MODID, path(id.getPath()));
        if (id.getNamespace().equals(OreFishFarm.MODID)) {
            String p = path(id.getPath());
            if (!p.equals(id.getPath())) return new ResourceLocation(OreFishFarm.MODID, p);
        }
        return id;
    }

    public static String fix(String id) {
        ResourceLocation r = ResourceLocation.tryParse(id);
        return r == null ? id : fix(r).toString();
    }

    @SubscribeEvent
    public static void onMissing(MissingMappingsEvent event) {
        remap(event, ForgeRegistries.Keys.ITEMS, ForgeRegistries.ITEMS, "quicreate");
        remap(event, ForgeRegistries.Keys.ITEMS, ForgeRegistries.ITEMS, OreFishFarm.MODID);
        remap(event, ForgeRegistries.Keys.ENTITY_TYPES, ForgeRegistries.ENTITY_TYPES, OreFishFarm.MODID);
        for (var m : event.getMappings(ForgeRegistries.Keys.ITEMS, OreFishFarm.MODID)) {
            if (OLD_TANKS.contains(m.getKey().getPath())) m.remap(Registry.FISH_TANK.get().asItem());
            else if (GONE.contains(m.getKey().getPath())) m.ignore();
        }
        for (var m : event.getMappings(ForgeRegistries.Keys.BLOCKS, OreFishFarm.MODID))
            if (OLD_TANKS.contains(m.getKey().getPath())) m.remap(Registry.FISH_TANK.get());
    }

    private static <T> void remap(MissingMappingsEvent event, net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<T>> key,
                                  IForgeRegistry<T> registry, String namespace) {
        for (var m : event.getMappings(key, namespace)) {
            ResourceLocation to = fix(m.getKey());
            if (!to.equals(m.getKey()) && registry.containsKey(to)) m.remap(registry.getValue(to));
        }
    }
}
