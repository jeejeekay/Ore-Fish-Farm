package IGoByJake.orefishfarm;

import IGoByJake.orefishfarm.block.TankBlock;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.entity.OreFish;
import IGoByJake.orefishfarm.menu.AquariumMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import IGoByJake.orefishfarm.platform.Platform;
import IGoByJake.orefishfarm.platform.Reg;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.List;

public final class Registry {
    /** Registers through the loader (see Platform); the objects are made when the loader registers them. */
    public static <T extends Item> Reg<T> item(String name, java.util.function.Supplier<T> sup) {
        return Platform.get().register(Registries.ITEM, name, named(name, sup));
    }

    public static <T extends Block> Reg<T> block(String name, java.util.function.Supplier<T> sup) {
        return Platform.get().register(Registries.BLOCK, name, named(name, sup));
    }

    /** The name of the item or block being made: its properties carry its id from the start. */
    private static String making;

    private static <T> java.util.function.Supplier<T> named(String name, java.util.function.Supplier<T> sup) {
        return () -> {
            making = name;
            try {
                return sup.get();
            } finally {
                making = null;
            }
        };
    }

    /** Fresh properties for the item being made. */
    private static Item.Properties props() {
        return new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM, OreFishFarm.id(making)));
    }

    /** Fresh properties for the block being made. */
    private static BlockBehaviour.Properties blockProps() {
        return BlockBehaviour.Properties.of().setId(net.minecraft.resources.ResourceKey.create(Registries.BLOCK, OreFishFarm.id(making)));
    }

    private static net.minecraft.resources.ResourceKey<EntityType<?>> entityKey(String name) {
        return net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE, OreFishFarm.id(name));
    }

    private static <T extends EntityType<?>> Reg<T> entity(String name, java.util.function.Supplier<T> sup) {
        return Platform.get().register(Registries.ENTITY_TYPE, name, sup);
    }

    /** Creative tab order. */
    private static final List<Reg<? extends Item>> TAB_ORDER = new ArrayList<>();

    private static Reg<Item> fish(String name) {
        Reg<Item> r = Registry.<Item>item(name, () -> new FishItem(props()));
        TAB_ORDER.add(r);
        return r;
    }

    private static Reg<Item> tabbed(String name, java.util.function.Supplier<Item> sup) {
        Reg<Item> r = item(name, sup);
        TAB_ORDER.add(r);
        return r;
    }

    private static Reg<Item> item(String name) {
        Reg<Item> r = Registry.<Item>item(name, () -> new Item(props()));
        TAB_ORDER.add(r);
        return r;
    }

    // Fish
    public static final Reg<Item> OBSIDMARLIN = fish("obsidmarlin");
    public static final Reg<Item> IRONPAIMA = fish("ironpaima");
    public static final Reg<Item> DORADO = fish("dorado");
    // Only when another mod adds the metal (see Metals); null otherwise.
    public static final Reg<Item> STURGZINC = Metals.ZINC ? fish("sturgzinc") : null;
    public static final Reg<Item> CUPRUM_EEL = fish("cuprum_eel");
    public static final Reg<Item> SEA_BRASS = Metals.BRASS ? fish("sea_brass") : null;
    // Fish without a mob of their own (drawn by the shared data fish), moved here from Quicreate in 2.20.0
    public static final Reg<Item> GLASS_EEL = fish("glass_eel");
    public static final Reg<Item> FUR_BEARING_TROUT = fish("fur_bearing_trout");
    public static final Reg<Item> STONEFISH = fish("stonefish");
    public static final Reg<Item> MUDSKIPPER = fish("mudskipper");
    public static final Reg<Item> SANDSHARK = fish("sandshark");
    public static final Reg<Item> RED_LAMPFISH = fish("red_lampfish");
    public static final Reg<Item> BARKACUDA = fish("barkacuda");
    public static final Reg<Item> PEARL_EYE = fish("pearl_eye"); // a barreleye of the void (void fishing)
    public static final Reg<Item> ANGLOWFISH = fish("anglowfish");
    public static final Reg<Item> LAZULIONFISH = fish("lazulionfish");
    // Snails: crawl along the floor and glass (#orefishfarm:crawlers)
    public static final Reg<Item> SLIME_SNAIL = fish("slime_snail");
    public static final Reg<Item> DEBRIS_SNAIL = tabbed("debris_snail", () -> new FishItem(props().fireResistant()));
    /** Only when another mod has an item tagged as rubber (see Metals); null otherwise. */
    public static final Reg<Item> RUBBER_SNAIL = Metals.RUBBER ? fish("rubber_snail") : null;
    // Only with the mod they belong to; null otherwise.
    public static final Reg<Item> DESH_SNAPPER = Metals.AD_ASTRA ? fish("desh_snapper") : null;
    public static final Reg<Item> OARSTRUM = Metals.AD_ASTRA ? fish("oarstrum") : null;
    public static final Reg<Item> CALORCANTH = Metals.AD_ASTRA ? fish("calorcanth") : null;
    public static final Reg<Item> SHARDINE = Metals.AD_ASTRA ? fish("shardine") : null;
    public static final Reg<Item> STURGANIUM = Metals.ALEXS_CAVES ? fish("sturganium") : null;

    // Living fish: same ids as the items.
    private static Reg<EntityType<OreFish>> fishMob(String name) {
        return entity(name, () -> EntityType.Builder.<OreFish>of(OreFish::new, MobCategory.WATER_AMBIENT)
                .sized(0.5F, 0.35F).clientTrackingRange(4).build(entityKey(name)));
    }

    public static final Reg<EntityType<OreFish>> OBSIDMARLIN_MOB = fishMob("obsidmarlin");
    public static final Reg<EntityType<OreFish>> IRONPAIMA_MOB = fishMob("ironpaima");
    public static final Reg<EntityType<OreFish>> DORADO_MOB = fishMob("dorado");
    public static final Reg<EntityType<OreFish>> STURGZINC_MOB = Metals.ZINC ? fishMob("sturgzinc") : null;
    public static final Reg<EntityType<OreFish>> CUPRUM_EEL_MOB = fishMob("cuprum_eel");
    public static final Reg<EntityType<OreFish>> SEA_BRASS_MOB = Metals.BRASS ? fishMob("sea_brass") : null;
    /** One mob for every fish species without its own (data-pack and other mods' fish). */
    public static final Reg<EntityType<IGoByJake.orefishfarm.entity.DataFish>> DATA_FISH_MOB = entity("data_fish",
            () -> EntityType.Builder.<IGoByJake.orefishfarm.entity.DataFish>of((t, l) -> Platform.get().newDataFish(t, l), MobCategory.WATER_AMBIENT)
                    .sized(0.5F, 0.35F).clientTrackingRange(4).build(entityKey("data_fish")));
    /** The fish with mobs of their own that are registered (the Sturgzinc and Sea Brass only with their metal). */
    public static final List<Reg<EntityType<OreFish>>> FISH_MOBS = java.util.stream.Stream.of(
            OBSIDMARLIN_MOB, IRONPAIMA_MOB, DORADO_MOB, STURGZINC_MOB, CUPRUM_EEL_MOB, SEA_BRASS_MOB).filter(java.util.Objects::nonNull).toList();

    // What they make
    public static final Reg<Item> OBSIDIAN_SCALE = item("obsidian_scale");
    public static final Reg<Item> IRON_SCALE = item("iron_scale");
    public static final Reg<Item> GOLD_SCALE = item("gold_scale");
    public static final Reg<Item> ZINC_SCALE = Metals.ZINC ? item("zinc_scale") : null;
    public static final Reg<Item> COPPER_TOOTH = item("copper_tooth");
    public static final Reg<Item> BRASS_SCALE = Metals.BRASS ? item("brass_scale") : null;
    public static final Reg<Item> GLASS_TOOTH = item("glass_tooth");
    public static final Reg<Item> PEBBLED_SCALE = item("pebbled_scale");
    public static final Reg<Item> MUD_BLOB = item("mud_blob");
    public static final Reg<Item> SANDY_TEETH = item("sandy_teeth");
    // The Barkacuda sheds one of these at random; 9 make that tree's log.
    public static final List<Reg<Item>> BARK_SCALES = java.util.stream.Stream.of(
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry").map(w -> item(w + "_bark_scale")).toList();
    public static final Reg<Item> FISH_FOOD = item("fish_food");
    public static final Reg<Item> BRINE_FLAKES = item("brine_flakes");
    public static final Reg<Item> EMBER_PELLETS = item("ember_pellets");
    public static final Reg<Item> VOID_FLAKES = item("void_flakes");
    /** Only with Alex's Caves, like the acid tank; null otherwise. */
    public static final Reg<Item> ACID_FLAKES = Metals.ALEXS_CAVES ? item("acid_flakes") : null;
    public static final Reg<Item> FISH_BONE = item("fish_bone");

    // The bobber any rod casts with lava or void tackle on it (see fishing/FishingEvents).
    public static final Reg<EntityType<IGoByJake.orefishfarm.fishing.OreFishingHook>> ORE_FISHING_HOOK = entity("fishing_hook",
            () -> EntityType.Builder.<IGoByJake.orefishfarm.fishing.OreFishingHook>of(IGoByJake.orefishfarm.fishing.OreFishingHook::new, MobCategory.MISC)
                    .noSave().noSummon().fireImmune().sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(5)
                    .build(entityKey("fishing_hook")));


    /** The tackle piece clipped on a rod (see tackle/Tackle): a whole item, so its wear and enchantments stay with it. */
    public static final Reg<net.minecraft.core.component.DataComponentType<net.minecraft.world.item.component.ItemContainerContents>> ROD_TACKLE =
            Platform.get().register(Registries.DATA_COMPONENT_TYPE, "tackle",
                    () -> net.minecraft.core.component.DataComponentType.<net.minecraft.world.item.component.ItemContainerContents>builder()
                            .persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC)
                            .networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC).build());

    // The void habitat's bucket (no liquid in it; see VoidBucket).
    public static final Reg<Item> VOID_BUCKET = Registry.<Item>item("void_bucket", () -> new Item(VoidBucket.properties(props())));

    // A live fish of any species, in its habitat's bucket.
    public static final Reg<FishBucketItem> FISH_BUCKET = item("fish_bucket", () -> Platform.get().newFishBucket(props().stacksTo(1)));

    // Tackle: one piece per rod, one per tech age (see tackle/Tackle)
    private static Reg<Item> tackle(String name, int durability) {
        return tabbed(name, () -> new IGoByJake.orefishfarm.tackle.TackleItem(props().durability(durability)));
    }

    public static final Reg<Item> SQUID_SPINNER = tackle("squid_spinner", 32);
    public static final Reg<Item> SHELL_SINKER = tackle("shell_sinker", 48);
    public static final Reg<Item> PUFFLOATER = tackle("puffloater", 64);
    public static final Reg<Item> SKIM_PICKLE = tackle("skim_pickle", 96);
    // Environment tackle: in #orefishfarm:lava_tackle / #orefishfarm:void_tackle, so the rod fishes only lava / only the void.
    public static final Reg<Item> OBSIDIAN_SINKER = tabbed("obsidian_sinker",
            () -> new IGoByJake.orefishfarm.tackle.TackleItem(props().durability(64).fireResistant()));
    public static final Reg<Item> CHORUS_FLOAT = tackle("chorus_float", 64);

    // Kits and upgrades for the Fish Tank
    public static final Reg<Item> CHARGE_HARVESTER = item("charge_harvester");

    // Spawn eggs (fish colours: body, accent)
    private static void egg(String name, java.util.function.Supplier<? extends EntityType<? extends net.minecraft.world.entity.Mob>> type, int bg, int fg) {
        TAB_ORDER.add(item(name + "_spawn_egg", () -> Platform.get().spawnEgg(type, bg, fg, props())));
    }

    static {
        egg("obsidmarlin", OBSIDMARLIN_MOB, 0x2E1F4F, 0xB67CFF);
        egg("ironpaima", IRONPAIMA_MOB, 0xB4B4B4, 0x6F6F6F);
        egg("dorado", DORADO_MOB, 0xF2C230, 0xE5532A);
        if (Metals.ZINC) egg("sturgzinc", STURGZINC_MOB, 0x9AA9B5, 0xEEF5FA);
        egg("cuprum_eel", CUPRUM_EEL_MOB, 0xD4683F, 0x4FB59A);
        if (Metals.BRASS) egg("sea_brass", SEA_BRASS_MOB, 0xD9A944, 0x8A6A1F);
    }

    // Tanks
    private static BlockBehaviour.Properties tankProps() {
        return blockProps().mapColor(MapColor.WOOD).strength(0.8F).sound(SoundType.GLASS).noOcclusion()
                .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    public static final Reg<Block> FISH_TANK = Registry.<Block>block("fish_tank",
            () -> new TankBlock(tankProps().lightLevel(s -> s.getValue(TankBlock.LOOK).light)));

    static {
        TAB_ORDER.add(0, item("fish_tank", () -> new BlockItem(FISH_TANK.get(), props().useBlockDescriptionPrefix())));
    }

    @SuppressWarnings("ConstantConditions")
    public static final Reg<BlockEntityType<TankBlockEntity>> FISH_TANK_BE = Platform.get().register(Registries.BLOCK_ENTITY_TYPE, "fish_tank",
            () -> Platform.get().blockEntityType((pos, state) -> Platform.get().newTank(pos, state), FISH_TANK.get()));

    public static final Reg<MenuType<AquariumMenu>> AQUARIUM_MENU = Platform.get().register(Registries.MENU, "fish_tank",
            () -> Platform.get().menuType(AquariumMenu::fromNetwork));

    // Pipe Tanks: glass tubes of water that hauling fish carry items through (see pipe/PipeNetworks).
    public static final Reg<Block> PIPE_TANK = Registry.<Block>block("pipe_tank", () -> new IGoByJake.orefishfarm.pipe.PipeTankBlock(
            blockProps().mapColor(MapColor.WATER).strength(0.5F).sound(SoundType.GLASS).noOcclusion()
                    .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
    public static final Reg<Item> PIPE_TANK_ITEM = tabbed("pipe_tank", () -> new BlockItem(PIPE_TANK.get(), props().useBlockDescriptionPrefix()));
    public static final Reg<MenuType<IGoByJake.orefishfarm.pipe.PipeMenu>> PIPE_MENU = Platform.get().register(Registries.MENU, "pipe_network",
            () -> Platform.get().menuType(IGoByJake.orefishfarm.pipe.PipeMenu::fromNetwork));

    public static final Reg<CreativeModeTab> TAB = Platform.get().register(Registries.CREATIVE_MODE_TAB, "main", () -> Platform.get().creativeTab()
            .title(Component.translatable("itemGroup.orefishfarm"))
            .icon(() -> new ItemStack(IRONPAIMA.get()))
            .displayItems((params, out) -> {
                // Every stack once: the tab throws on a repeat (same item and tag).
                java.util.Set<String> seen = new java.util.HashSet<>();
                java.util.function.Consumer<ItemStack> add = st -> {
                    if (!st.isEmpty() && seen.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()) + String.valueOf(st.getComponentsPatch()))) out.accept(st);
                };
                TAB_ORDER.forEach(r -> add.accept(new ItemStack(r.get())));
                add.accept(new ItemStack(VOID_BUCKET.get()));
                // Each of our fish alive in a bucket, ready for a tank.
                for (var m : FISH_MOBS) {
                    Item fish = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(m.getId());
                    if (fish != null && fish != net.minecraft.world.item.Items.AIR) add.accept(FishBucketItem.of(fish));
                }
                // Every other fish the fish files know (other mods' and data-pack fish, e.g. Quicreate's), once they're
                // loaded: the fish, alive in its bucket, and what it sheds (vanilla items left out), so one tab has them all.
                var others = new java.util.ArrayList<>(IGoByJake.orefishfarm.data.FishData.allFish());
                others.sort(java.util.Comparator.comparing(f -> String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(f.item()))));
                for (var f : others) {
                    var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(f.item());
                    if (id == null || id.getNamespace().equals(OreFishFarm.MODID)) continue;
                    add.accept(new ItemStack(f.item()));
                    add.accept(IGoByJake.orefishfarm.data.FishData.bucketOf(f));
                    var product = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(f.product().getItem());
                    if (f.makesProduct() && product != null && !product.getNamespace().equals("minecraft")) add.accept(new ItemStack(f.product().getItem()));
                }
                IGoByJake.orefishfarm.data.FishData.extraBuckets().forEach(add);
            })
            .build());

    /** Loads this class, which registers everything above (called from OreFishFarm.init). */
    static void init() {
    }

    private Registry() {}
}
