package IGoByJake.orefishfarm;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** The mod's own fish items (no description line: a fish's stats show on its bucket). */
public class FishItem extends Item {
    public FishItem(Properties props) {
        super(props);
    }

    /** Fish that run a Power Tank. Tags reach the client, so any mod's fish added here gets the ⚡ tooltip too. */
    public static final TagKey<Item> POWER_FISH = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "power_fish"));
    public static final TagKey<Item> HYBRID_FISH = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "hybrid_fish"));
}
