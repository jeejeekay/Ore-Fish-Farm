package IGoByJake.orefishfarm.forge;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.Network;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.entity.DataFish;
import IGoByJake.orefishfarm.platform.Platform;
import IGoByJake.orefishfarm.platform.Reg;
import IGoByJake.orefishfarm.platform.items.IItemHandler;
import IGoByJake.orefishfarm.voidliquid.VoidLiquid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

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

/** {@link Platform} on Forge. */
public final class ForgePlatform implements Platform {
    /** The mod's event bus: set by {@link OreFishFarmForge} before anything registers. */
    static IEventBus modBus;
    private static final Map<ResourceKey<?>, DeferredRegister<?>> REGISTERS = new LinkedHashMap<>();

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(OreFishFarm.MODID, "main"),
            () -> Network.VERSION, Network.VERSION::equals, Network.VERSION::equals);
    private static int nextMessage;

    private static Method fishType;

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

    static <T> Reg<T> reg(RegistryObject<T> r) {
        return new Reg<>(r.getId(), r);
    }

    @Override
    public String loader() {
        return "forge";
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
        return new ForgeSpawnEggItem(type, background, highlight, props);
    }

    @Override
    public <M extends AbstractContainerMenu> MenuType<M> menuType(MenuFactory<M> factory) {
        return IForgeMenuType.create(factory::create);
    }

    @Override
    public void openMenu(ServerPlayer player, MenuProvider provider, Consumer<FriendlyByteBuf> extra) {
        NetworkHooks.openScreen(player, provider, extra);
    }

    @Override
    public TankBlockEntity newTank(BlockPos pos, BlockState state) {
        return new ForgeTankBlockEntity(pos, state);
    }

    @Override
    public FishBucketItem newFishBucket(Item.Properties props) {
        return new ForgeFishBucketItem(props);
    }

    @Override
    public VoidLiquid.Parts registerVoidLiquid() {
        return ForgeVoidLiquid.parts();
    }

    @Override
    public DataFish newDataFish(EntityType<? extends AbstractFish> type, Level level) {
        return new ForgeDataFish(type, level);
    }

    // ------------------------------------------------------------------ networking

    @Override
    public <M> void serverToClient(String name, Class<M> type, BiConsumer<M, FriendlyByteBuf> write, Function<FriendlyByteBuf, M> read, Consumer<M> handle) {
        CHANNEL.messageBuilder(type, nextMessage++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(write)
                .decoder(read)
                .consumerMainThread((msg, ctx) -> handle.accept(msg))
                .add();
    }

    @Override
    public <M> void clientToServer(String name, Class<M> type, BiConsumer<M, FriendlyByteBuf> write, Function<FriendlyByteBuf, M> read, BiConsumer<M, ServerPlayer> handle) {
        CHANNEL.messageBuilder(type, nextMessage++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(write)
                .decoder(read)
                .consumerMainThread((msg, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) handle.accept(msg, sender);
                })
                .add();
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    @Override
    public void sendToAll(MinecraftServer server, Object message) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), message);
    }

    @Override
    public void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    // ------------------------------------------------------------------ the world

    @Override
    public @Nullable IItemHandler itemHandler(Level level, BlockPos pos, @Nullable Direction side) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return null;
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).resolve().map(ForgeItems::wrap).orElse(null);
    }

    @Override
    public boolean takesEnergy(Level level, BlockPos pos, Direction side) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.getCapability(ForgeCapabilities.ENERGY, side).isPresent();
    }

    @Override
    public int giveEnergy(Level level, BlockPos pos, Direction side, int amount, boolean simulate) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return 0;
        return be.getCapability(ForgeCapabilities.ENERGY, side).map(e -> e.canReceive() ? e.receiveEnergy(amount, simulate) : 0).orElse(0);
    }

    @Override
    public boolean isFishingRod(ItemStack stack) {
        return stack.canPerformAction(ToolActions.FISHING_ROD_CAST);
    }

    @Override
    public ItemStack craftingRemainder(ItemStack stack) {
        return stack.getCraftingRemainingItem();
    }

    /** The loot modifiers already ran inside the roll (Forge applies them to every table). */
    @Override
    public List<ItemStack> afterFishingRoll(ResourceLocation table, List<ItemStack> loot, LootParams params) {
        return loot;
    }

    @Override
    public int fished(List<ItemStack> loot, int rodDamage, FishingHook hook) {
        ItemFishedEvent event = new ItemFishedEvent(loot, rodDamage, hook);
        MinecraftForge.EVENT_BUS.post(event);
        return event.isCanceled() ? event.getRodDamage() : -1;
    }

    @Override
    public void setTouchingWater(Entity entity, boolean value) {
        net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(Entity.class, entity, value, "f_19798_");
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
