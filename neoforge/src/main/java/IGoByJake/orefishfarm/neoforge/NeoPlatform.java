package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.Network;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.entity.DataFish;
import IGoByJake.orefishfarm.platform.Platform;
import IGoByJake.orefishfarm.platform.Reg;
import IGoByJake.orefishfarm.platform.items.IItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.loot.LootParams;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** {@link Platform} on NeoForge. */
public final class NeoPlatform implements Platform {
    /** The mod's event bus: set by {@link OreFishFarmNeo} before anything registers. */
    static IEventBus modBus;
    private static final Map<ResourceKey<?>, DeferredRegister<?>> REGISTERS = new LinkedHashMap<>();

    /** A message of this mod: what it carries and which kind it is (NeoForge sends payload objects). */
    record Payload(Kind kind, Object message) implements CustomPacketPayload {
        @Override
        public Type<Payload> type() {
            return this.kind.type();
        }
    }

    record Kind(CustomPacketPayload.Type<Payload> type, BiConsumer<Object, RegistryFriendlyByteBuf> writer) {}

    /** How a kind of message is written and read. */
    private static <M> StreamCodec<RegistryFriendlyByteBuf, Payload> codec(Kind k, Function<RegistryFriendlyByteBuf, M> read) {
        return StreamCodec.of((buf, p) -> k.writer().accept(p.message(), buf), buf -> new Payload(k, read.apply(buf)));
    }

    private static final Map<Class<?>, Kind> KINDS = new LinkedHashMap<>();
    private static final List<Consumer<net.neoforged.neoforge.network.registration.PayloadRegistrar>> CHANNELS = new ArrayList<>();

    private static Field fishType;
    private static java.lang.reflect.Method waterTracker;
    private static Field waterHeight;

    /** One DeferredRegister per registry, hooked to the mod bus when first asked for. */
    @SuppressWarnings("unchecked")
    static <B> DeferredRegister<B> registerFor(ResourceKey<? extends net.minecraft.core.Registry<B>> key) {
        return (DeferredRegister<B>) REGISTERS.computeIfAbsent(key, k -> {
            if (modBus == null) throw new IllegalStateException("Ore Fish Farm registered something before its mod bus was set");
            DeferredRegister<B> d = DeferredRegister.create(key, OreFishFarm.MODID);
            d.register(modBus);
            return d;
        });
    }

    static <B, T extends B> Reg<T> reg(DeferredHolder<B, T> r) {
        return new Reg<>(r.getId(), r);
    }

    /** The mod bus event where messages are set up. */
    static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(Network.VERSION);
        CHANNELS.forEach(c -> c.accept(registrar));
    }

    @Override
    public String loader() {
        return "neoforge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get() != null && ModList.get().isLoaded(modId);
    }

    @Override
    public Map<String, List<ModFiles>> modFiles() {
        Map<String, List<ModFiles>> out = new LinkedHashMap<>();
        for (var info : ModList.get().getModFiles()) {
            String mod = info.getMods().stream().map(m -> m.getModId()).findFirst().orElse("?");
            if (info.getMods().stream().anyMatch(m -> m.getModId().equals(OreFishFarm.MODID) || m.getModId().equals("minecraft"))) continue;
            out.computeIfAbsent(mod, k -> new ArrayList<>()).add(path -> {
                var file = info.getFile().getContents().get(path);
                return file == null ? null : file.bufferedReader();
            });
        }
        return out;
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    // ------------------------------------------------------------------ registration

    @Override
    public <B, T extends B> Reg<T> register(ResourceKey<net.minecraft.core.Registry<B>> registry, String name, Supplier<T> sup) {
        DeferredRegister<B> d = registerFor(registry);
        return reg(d.register(name, sup));
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return CreativeModeTab.builder();
    }

    @Override
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityType<T> blockEntityType(BlockEntityMaker<T> maker, net.minecraft.world.level.block.Block block) {
        return new net.minecraft.world.level.block.entity.BlockEntityType<>(maker::create, block);
    }

    @Override
    public Item spawnEgg(Supplier<? extends EntityType<? extends Mob>> type, Item.Properties props) {
        return new net.minecraft.world.item.SpawnEggItem(props.spawns(type.get()));
    }

    @Override
    public <M extends AbstractContainerMenu> MenuType<M> menuType(MenuFactory<M> factory) {
        return IMenuTypeExtension.create(factory::create);
    }

    @Override
    public void openMenu(ServerPlayer player, MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extra) {
        player.openMenu(new MenuProvider() {
            @Override
            public net.minecraft.network.chat.Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Override
            public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, net.minecraft.world.entity.player.Player p) {
                return provider.createMenu(id, inv, p);
            }

            @Override
            public void writeClientSideData(net.minecraft.world.inventory.AbstractContainerMenu menu, RegistryFriendlyByteBuf buf) {
                extra.accept(buf);
            }
        });
    }

    @Override
    public TankBlockEntity newTank(BlockPos pos, BlockState state) {
        return new NeoTankBlockEntity(pos, state);
    }

    @Override
    public FishBucketItem newFishBucket(Item.Properties props) {
        return new NeoFishBucketItem(props);
    }

    @Override
    public DataFish newDataFish(EntityType<? extends AbstractFish> type, Level level) {
        return new NeoDataFish(type, level);
    }

    // ------------------------------------------------------------------ networking

    @SuppressWarnings("unchecked")
    private static <M> void kind(String name, Class<M> type, BiConsumer<M, RegistryFriendlyByteBuf> write) {
        KINDS.put(type, new Kind(new CustomPacketPayload.Type<>(OreFishFarm.id(name)), (BiConsumer<Object, RegistryFriendlyByteBuf>) (BiConsumer<?, RegistryFriendlyByteBuf>) write));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <M> void serverToClient(String name, Class<M> type, BiConsumer<M, RegistryFriendlyByteBuf> write, Function<RegistryFriendlyByteBuf, M> read, Consumer<M> handle) {
        kind(name, type, write);
        Kind k = KINDS.get(type);
        CHANNELS.add(r -> r.playToClient(k.type(), codec(k, read), (p, ctx) -> ctx.enqueueWork(() -> handle.accept((M) p.message()))));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <M> void clientToServer(String name, Class<M> type, BiConsumer<M, RegistryFriendlyByteBuf> write, Function<RegistryFriendlyByteBuf, M> read, BiConsumer<M, ServerPlayer> handle) {
        kind(name, type, write);
        Kind k = KINDS.get(type);
        CHANNELS.add(r -> r.playToServer(k.type(), codec(k, read), (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) handle.accept((M) p.message(), sp);
        })));
    }

    private static Payload payload(Object message) {
        Kind k = KINDS.get(message.getClass());
        if (k == null) throw new IllegalArgumentException("Ore Fish Farm: unregistered message " + message.getClass());
        return new Payload(k, message);
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        PacketDistributor.sendToPlayer(player, payload(message));
    }

    @Override
    public void sendToAll(MinecraftServer server, Object message) {
        PacketDistributor.sendToAllPlayers(payload(message));
    }

    @Override
    public void sendToServer(Object message) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(payload(message));
    }

    // ------------------------------------------------------------------ the world

    @Override
    public @Nullable IItemHandler itemHandler(Level level, BlockPos pos, @Nullable Direction side) {
        if (level.getBlockEntity(pos) instanceof TankBlockEntity tank) return tank.automation();
        var h = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        return h == null ? null : NeoItems.wrap(h);
    }

    @Override
    public boolean takesEnergy(Level level, BlockPos pos, Direction side) {
        return level.getCapability(Capabilities.Energy.BLOCK, pos, side) != null;
    }

    @Override
    public int giveEnergy(Level level, BlockPos pos, Direction side, int amount, boolean simulate) {
        var e = level.getCapability(Capabilities.Energy.BLOCK, pos, side);
        if (e == null || amount <= 0) return 0;
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int taken = e.insert(amount, tx);
            if (!simulate) tx.commit();
            return taken;
        }
    }

    @Override
    public boolean isFishingRod(ItemStack stack) {
        return stack.canPerformAction(ItemAbilities.FISHING_ROD_CAST);
    }

    @Override
    public ItemStack craftingRemainder(ItemStack stack) {
        var left = stack.getItem().getCraftingRemainder(stack);
        return left == null ? ItemStack.EMPTY : left.create();
    }

    /** The loot modifiers already ran inside the roll (NeoForge applies them to every table). */
    @Override
    public List<ItemStack> afterFishingRoll(Identifier table, List<ItemStack> loot, LootParams params) {
        return loot;
    }

    @Override
    public int fished(List<ItemStack> loot, int rodDamage, FishingHook hook) {
        ItemFishedEvent event = new ItemFishedEvent(loot, rodDamage, hook);
        NeoForge.EVENT_BUS.post(event);
        return event.isCanceled() ? event.getRodDamage() : -1;
    }

    @Override
    public void setTouchingWater(Entity entity, boolean value) {
        try {
            var fluids = entity.getFluidInteraction();
            if (waterTracker == null) {
                waterTracker = net.minecraft.world.entity.EntityFluidInteraction.class.getDeclaredMethod("getOrCreateTrackerFor", net.minecraft.core.Holder.class);
                waterTracker.setAccessible(true);
                waterHeight = waterTracker.getReturnType().getDeclaredField("height");
                waterHeight.setAccessible(true);
            }
            waterHeight.setDouble(waterTracker.invoke(fluids, net.minecraft.world.level.material.Fluids.WATER.builtInRegistryHolder()), value ? 1 : 0);
        } catch (ReflectiveOperationException e) {
            org.slf4j.LoggerFactory.getLogger("orefishfarm").warn("Couldn't put a shown fish in water", e);
        }
    }

    @Override
    public Fluid bucketFluid(BucketItem bucket) {
        return bucket.getContent();
    }

    @Override
    public @Nullable EntityType<?> bucketMob(MobBucketItem bucket) {
        try {
            if (fishType == null) {
                fishType = MobBucketItem.class.getDeclaredField("type");
                fishType.setAccessible(true);
            }
            return (EntityType<?>) fishType.get(bucket);
        } catch (Exception e) {
            return null;
        }
    }
}
