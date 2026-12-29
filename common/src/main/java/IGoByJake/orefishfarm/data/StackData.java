package IGoByJake.orefishfarm.data;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * This mod's own data on an item stack (a fish's species, stats and genes). From Minecraft 1.20.5 on a stack has
 * components instead of one tag; this is the {@code minecraft:custom_data} component, with the same keys as before.
 * Copies of a stack share their components, so the data is only ever changed through {@link #edit}, never in place.
 */
public final class StackData {
    private StackData() {}

    /** The stack's data, or null if it has none. For reading only: don't change it. */
    @Nullable
    @SuppressWarnings("deprecation") // getUnsafe: no copy, as this is read every tick
    public static CompoundTag get(ItemStack stack) {
        CustomData d = stack.get(DataComponents.CUSTOM_DATA);
        return d == null || d.isEmpty() ? null : d.copyTag();
    }

    /** Changes the stack's data (the component goes away when nothing is left in it). */
    public static void edit(ItemStack stack, Consumer<CompoundTag> change) {
        if (!stack.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA, stack, change);
    }

    /** What a mob let out of this bucket reads: Minecraft's own bucketed mob data plus this mod's. A fresh copy. */
    public static CompoundTag bucketTag(ItemStack bucket) {
        CompoundTag t = bucket.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).copyTag();
        CompoundTag own = get(bucket);
        return own == null ? t : t.merge(own.copy());
    }

    /** A stack (not an empty one) as saved data. */
    public static CompoundTag save(ItemStack stack, net.minecraft.core.HolderLookup.Provider regs) {
        return save(stack, regs.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE));
    }

    public static CompoundTag save(ItemStack stack, com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops) {
        return (CompoundTag) ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
    }

    /** A stack from {@link #save}'s data; empty if there is none or its item is gone. */
    public static ItemStack load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider regs) {
        return load(tag, regs.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE));
    }

    public static ItemStack load(CompoundTag tag, com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops) {
        return tag.isEmpty() ? ItemStack.EMPTY : ItemStack.CODEC.parse(ops, tag).result().orElse(ItemStack.EMPTY);
    }

    private static final com.mojang.serialization.MapCodec<CompoundTag> WHOLE = com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC);

    /** Adds everything in {@code tag} to what a mob or block entity saves. */
    public static void write(net.minecraft.world.level.storage.ValueOutput out, CompoundTag tag) {
        out.store(WHOLE, tag);
    }

    /** What a mob or block entity saved, as one tag. */
    public static CompoundTag read(net.minecraft.world.level.storage.ValueInput in) {
        return in.read(WHOLE).orElseGet(CompoundTag::new);
    }
}
