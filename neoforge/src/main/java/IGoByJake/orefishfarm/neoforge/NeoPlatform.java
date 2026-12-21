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
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractFish;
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
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.ToolActions;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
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

    /** A message of this mod: what it carries and how it's written (NeoForge sends payload objects). */
    record Payload(ResourceLocation id, Object message, BiConsumer<Object, FriendlyByteBuf> writer) implements CustomPacketPayload {
        @Override
        public void write(FriendlyByteBuf buf) {
            this.writer.accept(this.message, buf);
        }
    }

    private record Kind(ResourceLocation id, BiConsumer<Object, FriendlyByteBuf> writer) {}

    private static final Map<Class<?>, Kind> KINDS = new LinkedHashMap<>();
    private static final List<Consumer<net.neoforged.neoforge.network.registration.IPayloadRegistrar>> CHANNELS = new ArrayList<>();

    private static Method fishType;
    private static Field touchingWater;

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
    static void registerPayloads(RegisterPayloadHandlerEvent event) {
        var registrar = event.registrar(OreFishFarm.MODID).versioned(Network.VERSION);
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
    public Map<String, List<Path>> modRoots() {
        Map<String, List<Path>> out = new LinkedHashMap<>();
        for (var info : ModList.get().getModFiles()) {
            String mod = info.getMods().stream().map(m -> m.getModId()).findFirst().orElse("?");
            if (info.getMods().stream().anyMatch(m -> m.getModId().equals(OreFishFarm.MODID) || m.getModId().equals("minecraft"))) continue;
            try {
                out.computeIfAbsent(mod, k -> new ArrayList<>()).add(info.getFile().findResource(""));
            } catch (Exception ignored) {
            }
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
    public Item spawnEgg(Supplier<? extends EntityType<? extends Mob>> type, int background, int highlight, Item.Properties props) {
        return new DeferredSpawnEggItem(type, background, highlight, props);
    }

    @Override
    public <M extends AbstractContainerMenu> MenuType<M> menuType(MenuFactory<M> factory) {
        return IMenuTypeExtension.create(factory::create);
    }

    @Override
    public void openMenu(ServerPlayer player, MenuProvider provider, Consumer<FriendlyByteBuf> extra) {
        player.openMenu(provider, extra);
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
    private static <M> void kind(String name, Class<M> type, BiConsumer<M, FriendlyByteBuf> write) {
        KINDS.put(type, new Kind(OreFishFarm.id(name), (BiConsumer<Object, FriendlyByteBuf>) (BiConsumer<?, FriendlyByteBuf>) write));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <M> void serverToClient(String name, Class<M> type, BiConsumer<M, FriendlyByteBuf> write, Function<FriendlyByteBuf, M> read, Consumer<M> handle) {
        kind(name, type, write);
        Kind k = KINDS.get(type);
        CHANNELS.add(r -> r.play(k.id(), buf -> new Payload(k.id(), read.apply(buf), k.writer()),
                h -> h.client((p, ctx) -> ctx.workHandler().execute(() -> handle.accept((M) p.message())))));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <M> void clientToServer(String name, Class<M> type, BiConsumer<M, FriendlyByteBuf> write, Function<FriendlyByteBuf, M> read, BiConsumer<M, ServerPlayer> handle) {
        kind(name, type, write);
        Kind k = KINDS.get(type);
        CHANNELS.add(r -> r.play(k.id(), buf -> new Payload(k.id(), read.apply(buf), k.writer()),
                h -> h.server((p, ctx) -> ctx.workHandler().execute(() -> {
                    if (ctx.player().orElse(null) instanceof ServerPlayer sp) handle.accept((M) p.message(), sp);
                }))));
    }

    private static Payload payload(Object message) {
        Kind k = KINDS.get(message.getClass());
        if (k == null) throw new IllegalArgumentException("Ore Fish Farm: unregistered message " + message.getClass());
        return new Payload(k.id(), message, k.writer());
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        PacketDistributor.PLAYER.with(player).send(payload(message));
    }

    @Override
    public void sendToAll(MinecraftServer server, Object message) {
        PacketDistributor.ALL.noArg().send(payload(message));
    }

    @Override
    public void sendToServer(Object message) {
        PacketDistributor.SERVER.noArg().send(payload(message));
    }

    // ------------------------------------------------------------------ the world

    @Override
    public @Nullable IItemHandler itemHandler(Level level, BlockPos pos, @Nullable Direction side) {
        if (level.getBlockEntity(pos) instanceof TankBlockEntity tank) return tank.automation();
        var h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        return h == null ? null : NeoItems.wrap(h);
    }

    @Override
    public boolean takesEnergy(Level level, BlockPos pos, Direction side) {
        return level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side) != null;
    }

    @Override
    public int giveEnergy(Level level, BlockPos pos, Direction side, int amount, boolean simulate) {
        var e = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
        return e != null && e.canReceive() ? e.receiveEnergy(amount, simulate) : 0;
    }

    @Override
    public boolean isFishingRod(ItemStack stack) {
        return stack.canPerformAction(ToolActions.FISHING_ROD_CAST);
    }

    @Override
    public ItemStack craftingRemainder(ItemStack stack) {
        return stack.getCraftingRemainingItem();
    }

    /** The loot modifiers already ran inside the roll (NeoForge applies them to every table). */
    @Override
    public List<ItemStack> afterFishingRoll(ResourceLocation table, List<ItemStack> loot, LootParams params) {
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
            if (touchingWater == null) {
                touchingWater = Entity.class.getDeclaredField("wasTouchingWater");
                touchingWater.setAccessible(true);
            }
            touchingWater.setBoolean(entity, value);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    @Override
    public Fluid bucketFluid(BucketItem bucket) {
        return bucket.getFluid();
    }

    @Override
    public @Nullable EntityType<?> bucketMob(MobBucketItem bucket) {
        try {
            if (fishType == null) {
                fishType = MobBucketItem.class.getDeclaredMethod("getFishType");
                fishType.setAccessible(true);
            }
            return (EntityType<?>) fishType.invoke(bucket);
        } catch (Exception e) {
            return null;
        }
    }
}
