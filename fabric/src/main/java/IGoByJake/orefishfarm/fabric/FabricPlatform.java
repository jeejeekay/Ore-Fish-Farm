package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.entity.DataFish;
import IGoByJake.orefishfarm.platform.Platform;
import IGoByJake.orefishfarm.platform.Reg;
import IGoByJake.orefishfarm.platform.items.IItemHandler;
import IGoByJake.orefishfarm.tackle.TackleEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.loot.LootParams;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** {@link Platform} on Fabric. */
public final class FabricPlatform implements Platform {
    /** A message of this mod: what it carries and which kind it is (Fabric sends payload objects). */
    public record Payload(CustomPacketPayload.Type<Payload> type, Object message) implements CustomPacketPayload {}

    /** A kind of message: its channel id and how it's written. */
    public record Message<M>(CustomPacketPayload.Type<Payload> type, BiConsumer<M, RegistryFriendlyByteBuf> write, Function<RegistryFriendlyByteBuf, M> read, Consumer<M> clientHandle) {
        @SuppressWarnings("unchecked")
        StreamCodec<RegistryFriendlyByteBuf, Payload> codec() {
            return StreamCodec.of((buf, p) -> this.write.accept((M) p.message(), buf), buf -> new Payload(this.type, this.read.apply(buf)));
        }
    }

    static final Map<Class<?>, Message<?>> MESSAGES = new HashMap<>();
    /** Server-to-client messages, for the client entry point to listen for. */
    public static final List<Message<?>> TO_CLIENT = new java.util.ArrayList<>();
    /** Sends to the server; set by the client entry point (a dedicated server never sends any). */
    public static Consumer<CustomPacketPayload> clientSender;

    @Override
    public String loader() {
        return "fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public Map<String, List<ModFiles>> modFiles() {
        Map<String, List<ModFiles>> out = new LinkedHashMap<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            String id = mod.getMetadata().getId();
            if (id.equals(OreFishFarm.MODID) || id.equals("minecraft") || id.equals("java") || id.equals("fabricloader")) continue;
            out.put(id, List.of(path -> {
                var file = mod.findPath(path);
                return file.isEmpty() ? null : java.nio.file.Files.newBufferedReader(file.get());
            }));
        }
        return out;
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    // ------------------------------------------------------------------ registration

    @Override
    @SuppressWarnings("unchecked")
    public <B, T extends B> Reg<T> register(ResourceKey<net.minecraft.core.Registry<B>> registry, String name, Supplier<T> sup) {
        net.minecraft.core.Registry<B> reg = (net.minecraft.core.Registry<B>) BuiltInRegistries.REGISTRY.getValue(registry.identifier());
        if (reg == null) throw new IllegalStateException("Ore Fish Farm: no registry " + registry.identifier());
        Identifier id = OreFishFarm.id(name);
        T value = net.minecraft.core.Registry.register(reg, id, sup.get());
        return new Reg<>(id, () -> value);
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return FabricCreativeModeTab.builder();
    }

    @Override
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityType<T> blockEntityType(BlockEntityMaker<T> maker, net.minecraft.world.level.block.Block block) {
        return net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(maker::create, block).build();
    }

    @Override
    public Item spawnEgg(Supplier<? extends EntityType<? extends Mob>> type, Item.Properties props) {
        return new SpawnEggItem(props.spawns(type.get()));
    }

    @Override
    public <M extends AbstractContainerMenu> MenuType<M> menuType(MenuFactory<M> factory) {
        return new ExtendedMenuType<>((id, inv, data) -> factory.create(id, inv, new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(data), inv.player.registryAccess())),
                net.minecraft.network.codec.ByteBufCodecs.BYTE_ARRAY.cast());
    }

    @Override
    public void openMenu(ServerPlayer player, MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extra) {
        player.openMenu(new ExtendedMenuProvider<byte[]>() {
            @Override
            public byte[] getScreenOpeningData(ServerPlayer p) {
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), p.registryAccess());
                extra.accept(buf);
                byte[] out = new byte[buf.readableBytes()];
                buf.readBytes(out);
                return out;
            }

            @Override
            public Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Override
            public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                return provider.createMenu(id, inv, p);
            }
        });
    }

    @Override
    public TankBlockEntity newTank(BlockPos pos, BlockState state) {
        return new FabricTankBlockEntity(pos, state);
    }

    @Override
    public FishBucketItem newFishBucket(Item.Properties props) {
        return new FabricFishBucketItem(props);
    }

    @Override
    public DataFish newDataFish(EntityType<? extends AbstractFish> type, Level level) {
        return new DataFish(type, level);
    }

    // ------------------------------------------------------------------ networking

    private static <M> Message<M> message(String name, Class<M> type, BiConsumer<M, RegistryFriendlyByteBuf> write, Function<RegistryFriendlyByteBuf, M> read, Consumer<M> clientHandle) {
        Message<M> m = new Message<>(new CustomPacketPayload.Type<>(OreFishFarm.id(name)), write, read, clientHandle);
        MESSAGES.put(type, m);
        return m;
    }

    @Override
    public <M> void serverToClient(String name, Class<M> type, BiConsumer<M, RegistryFriendlyByteBuf> write, Function<RegistryFriendlyByteBuf, M> read, Consumer<M> handle) {
        Message<M> m = message(name, type, write, read, handle);
        PayloadTypeRegistry.clientboundPlay().register(m.type(), m.codec());
        TO_CLIENT.add(m);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <M> void clientToServer(String name, Class<M> type, BiConsumer<M, RegistryFriendlyByteBuf> write, Function<RegistryFriendlyByteBuf, M> read, BiConsumer<M, ServerPlayer> handle) {
        Message<M> m = message(name, type, write, read, null);
        PayloadTypeRegistry.serverboundPlay().register(m.type(), m.codec());
        // (handlers run on the server's own thread)
        ServerPlayNetworking.registerGlobalReceiver(m.type(), (p, ctx) -> handle.accept((M) p.message(), ctx.player()));
    }

    private static Payload payload(Object message) {
        Message<?> m = MESSAGES.get(message.getClass());
        if (m == null) throw new IllegalArgumentException("Ore Fish Farm: unregistered message " + message.getClass());
        return new Payload(m.type(), message);
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        Payload p = payload(message);
        if (ServerPlayNetworking.canSend(player, p.type())) ServerPlayNetworking.send(player, p);
    }

    @Override
    public void sendToAll(MinecraftServer server, Object message) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendTo(p, message);
    }

    @Override
    public void sendToServer(Object message) {
        if (clientSender != null) clientSender.accept(payload(message));
    }

    // ------------------------------------------------------------------ the world

    @Override
    public @Nullable IItemHandler itemHandler(Level level, BlockPos pos, @Nullable Direction side) {
        if (level.getBlockEntity(pos) instanceof TankBlockEntity tank) return tank.automation();
        Storage<ItemVariant> s = ItemStorage.SIDED.find(level, pos, side);
        return s == null ? null : FabricItems.wrap(s);
    }

    @Override
    public boolean takesEnergy(Level level, BlockPos pos, Direction side) {
        return FabricLoader.getInstance().isModLoaded("team_reborn_energy") && FabricEnergy.takes(level, pos, side);
    }

    @Override
    public int giveEnergy(Level level, BlockPos pos, Direction side, int amount, boolean simulate) {
        return FabricLoader.getInstance().isModLoaded("team_reborn_energy") ? FabricEnergy.give(level, pos, side, amount, simulate) : 0;
    }

    @Override
    public boolean isFishingRod(ItemStack stack) {
        return stack.getItem() instanceof FishingRodItem;
    }

    @Override
    public ItemStack craftingRemainder(ItemStack stack) {
        var left = stack.getItem().getCraftingRemainder(stack);
        return left == null ? ItemStack.EMPTY : left.create();
    }

    /** The loot changes already ran inside the roll (see LootTableMixin, which covers every table). */
    @Override
    public List<ItemStack> afterFishingRoll(Identifier table, List<ItemStack> loot, LootParams params) {
        return loot;
    }

    /** Fabric has no fished event for other mods; the tackle wears here. */
    @Override
    public int fished(List<ItemStack> loot, int rodDamage, FishingHook hook) {
        TackleEvents.fished(hook);
        return -1;
    }

    @Override
    public void setTouchingWater(Entity entity, boolean value) {
        entity.fluidInteraction.getOrCreateTrackerFor(net.minecraft.world.level.material.Fluids.WATER.builtInRegistryHolder()).height = value ? 1 : 0;
    }

    @Override
    public Fluid bucketFluid(BucketItem bucket) {
        return bucket.content;
    }

    @Override
    public @Nullable EntityType<?> bucketMob(MobBucketItem bucket) {
        return bucket.type;
    }
}
