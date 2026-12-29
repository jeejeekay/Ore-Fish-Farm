package IGoByJake.orefishfarm.platform;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.entity.DataFish;
import IGoByJake.orefishfarm.platform.items.IItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * What the shared code needs from the mod loader (Forge, NeoForge or Fabric). Each loader's project has one
 * implementation, found with {@link ServiceLoader} (META-INF/services/IGoByJake.orefishfarm.platform.Platform).
 * Everything else in common/ only uses Minecraft itself.
 */
public interface Platform {
    static Platform get() {
        return Holder.INSTANCE;
    }

    final class Holder {
        private static final Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst()
                .orElseThrow(() -> new IllegalStateException("Ore Fish Farm: no Platform for this mod loader"));

        private Holder() {}
    }

    /** "forge", "neoforge" or "fabric". */
    String loader();

    boolean isModLoaded(String modId);

    /** Every other mod's files, by mod id: read before tags exist (see Metals). */
    Map<String, List<ModFiles>> modFiles();

    interface ModFiles {
        /** One of the mod's files, or null when it has none there. */
        @Nullable
        java.io.Reader open(String path) throws java.io.IOException;
    }

    Path configDir();

    // ------------------------------------------------------------------ registration

    /** Registers {@code sup}'s object as orefishfarm:{@code name} in {@code registry}. */
    <B, T extends B> Reg<T> register(ResourceKey<net.minecraft.core.Registry<B>> registry, String name, Supplier<T> sup);

    CreativeModeTab.Builder creativeTab();

    /** Makes a block entity type (Minecraft keeps its own way to itself). */
    <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityType<T> blockEntityType(BlockEntityMaker<T> maker, net.minecraft.world.level.block.Block block);

    interface BlockEntityMaker<T> {
        T create(BlockPos pos, BlockState state);
    }

    Item spawnEgg(Supplier<? extends EntityType<? extends Mob>> type, Item.Properties props);

    /** A menu type whose client side is made from extra data the server writes ({@link #openMenu}). */
    <M extends AbstractContainerMenu> MenuType<M> menuType(MenuFactory<M> factory);

    interface MenuFactory<M extends AbstractContainerMenu> {
        M create(int windowId, net.minecraft.world.entity.player.Inventory inv, RegistryFriendlyByteBuf extra);
    }

    void openMenu(ServerPlayer player, MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extra);

    /** The loader's own versions of some of this mod's classes (they hook into loader-only features). */
    TankBlockEntity newTank(BlockPos pos, BlockState state);

    FishBucketItem newFishBucket(Item.Properties props);


    DataFish newDataFish(EntityType<? extends AbstractFish> type, Level level);

    // ------------------------------------------------------------------ networking

    /** A message from the server to players; {@code handle} runs on the client's main thread. */
    <M> void serverToClient(String name, Class<M> type, BiConsumer<M, RegistryFriendlyByteBuf> write, Function<RegistryFriendlyByteBuf, M> read, Consumer<M> handle);

    /** A message from a player to the server; {@code handle} runs on the server's main thread. */
    <M> void clientToServer(String name, Class<M> type, BiConsumer<M, RegistryFriendlyByteBuf> write, Function<RegistryFriendlyByteBuf, M> read, BiConsumer<M, ServerPlayer> handle);

    void sendTo(ServerPlayer player, Object message);

    void sendToAll(MinecraftServer server, Object message);

    void sendToServer(Object message);

    // ------------------------------------------------------------------ the world

    /** Another block's inventory as seen from {@code side} of it, or null when it has none. */
    @Nullable
    IItemHandler itemHandler(Level level, BlockPos pos, @Nullable Direction side);

    /** Whether the block at {@code pos} takes energy in through {@code side}. */
    boolean takesEnergy(Level level, BlockPos pos, Direction side);

    /** Gives up to {@code amount} energy to the block at {@code pos} through {@code side}; returns how much it took. */
    int giveEnergy(Level level, BlockPos pos, Direction side, int amount, boolean simulate);

    boolean isFishingRod(ItemStack stack);

    /** What crafting with this stack leaves behind (a fish bucket's empty bucket, say). */
    ItemStack craftingRemainder(ItemStack stack);

    /**
     * After our own bobber rolled a lava or void table: on Forge and NeoForge the loot modifiers have already run
     * inside the roll; on Fabric they run here.
     */
    List<ItemStack> afterFishingRoll(ResourceLocation table, List<ItemStack> loot, LootParams params);

    /**
     * Tells other mods a bobber caught {@code loot} (Forge's ItemFishedEvent). Returns the rod damage to apply if a
     * listener cancelled the catch, or -1 to go on.
     */
    int fished(List<ItemStack> loot, int rodDamage, FishingHook hook);

    /** For the client's fish pictures: makes an entity count as in water (Entity.wasTouchingWater). */
    void setTouchingWater(Entity entity, boolean value);

    /** The liquid a bucket item empties. */
    net.minecraft.world.level.material.Fluid bucketFluid(net.minecraft.world.item.BucketItem bucket);

    /** The mob a mob bucket (another mod's, a vanilla one) holds, or null. */
    @org.jetbrains.annotations.Nullable
    net.minecraft.world.entity.EntityType<?> bucketMob(net.minecraft.world.item.MobBucketItem bucket);
}
