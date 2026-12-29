package IGoByJake.orefishfarm.pipe;

import IGoByJake.orefishfarm.Config;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every Pipe Tank network in one dimension, saved with the world ({@code data/orefishfarm_pipes.dat}).
 *
 * <p>Pipes have no block entity. When one is placed, broken or changes its joins it is only marked here; at the
 * end of the tick every network it touched is worked out again in one go (a flood fill through the pipes), so
 * placing a hundred pipes at once is one rebuild, not a hundred. Pipes in unloaded chunks are taken as they were
 * saved, so a network that runs into unloaded chunks never splits by itself and never loads chunks.
 *
 * <p>Each tick: one pass over the networks comparing a number ({@link PipeNet#wake}); only due ones do anything.
 */
public final class PipeNetworks extends SavedData {
    /** How often fish in pipes add up the time they have lived there (see FishGenes.grow). */
    private static final int GROW_TICKS = 1200;

    /** The name of its file up to Minecraft 1.21.11. */
    private static final String OLD_NAME = "orefishfarm_pipes";

    private final Int2ObjectOpenHashMap<PipeNet> nets = new Int2ObjectOpenHashMap<>();
    /** Pipe position to network id. */
    private final Long2IntOpenHashMap index = new Long2IntOpenHashMap();
    private final LongOpenHashSet dirty = new LongOpenHashSet();
    private int nextId = 1;
    private ServerLevel level;

    private static final com.mojang.serialization.Codec<PipeNetworks> CODEC = new com.mojang.serialization.Codec<>() {
        @Override
        @SuppressWarnings("unchecked") // saved data is always tags
        public <T> com.mojang.serialization.DataResult<T> encode(PipeNetworks nets, com.mojang.serialization.DynamicOps<T> ops, T prefix) {
            return CompoundTag.CODEC.encode(nets.save(new CompoundTag(), (com.mojang.serialization.DynamicOps<Tag>) ops), ops, prefix);
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> com.mojang.serialization.DataResult<com.mojang.datafixers.util.Pair<PipeNetworks, T>> decode(com.mojang.serialization.DynamicOps<T> ops, T saved) {
            return CompoundTag.CODEC.decode(ops, saved).map(p -> p.mapFirst(t -> load(t, (com.mojang.serialization.DynamicOps<Tag>) ops)));
        }
    };
    private static final net.minecraft.world.level.saveddata.SavedDataType<PipeNetworks> TYPE = new net.minecraft.world.level.saveddata.SavedDataType<>(IGoByJake.orefishfarm.OreFishFarm.id("pipes"), PipeNetworks::new, CODEC, null);

    private PipeNetworks() {
        this.index.defaultReturnValue(0);
    }

    /** Levels already looked at for a file from an older Minecraft. */
    private static final java.util.Set<ServerLevel> LOOKED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** A world from Minecraft 1.21.11 or older: saved data has moved and got new names since, so its pipes (and the fish in them) are read from the old file, once. */
    private static void carryOver(ServerLevel level) {
        if (!LOOKED.add(level) || level.getDataStorage().get(TYPE) != null) return;
        java.nio.file.Path file = oldFile(level);
        if (file == null) return;
        try {
            CompoundTag saved = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data");
            PipeNetworks n = load(saved, level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE));
            n.setDirty();
            level.getDataStorage().set(TYPE, n);
            org.slf4j.LoggerFactory.getLogger("orefishfarm").info("Read this world's pipe networks from {}", file);
        } catch (java.io.IOException e) {
            org.slf4j.LoggerFactory.getLogger("orefishfarm").error("Couldn't read this world's older pipe networks from {}", file, e);
        }
    }

    /** Where the old file can be: the dimension's own folder (Minecraft may have moved it there), or where it was before. */
    @Nullable
    private static java.nio.file.Path oldFile(ServerLevel level) {
        java.nio.file.Path world = level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        var id = level.dimension().identifier();
        List<java.nio.file.Path> folders = new ArrayList<>(List.of(world.resolve("dimensions").resolve(id.getNamespace()).resolve(id.getPath())));
        if (level.dimension() == net.minecraft.world.level.Level.OVERWORLD) folders.add(world);
        if (level.dimension() == net.minecraft.world.level.Level.NETHER) folders.add(world.resolve("DIM-1"));
        if (level.dimension() == net.minecraft.world.level.Level.END) folders.add(world.resolve("DIM1"));
        for (var folder : folders) for (String at : new String[]{"data/" + OLD_NAME + ".dat", "data/minecraft/" + OLD_NAME + ".dat"}) {
            var file = folder.resolve(at);
            if (java.nio.file.Files.isRegularFile(file)) return file;
        }
        return null;
    }

    public static PipeNetworks get(ServerLevel level) {
        carryOver(level);
        PipeNetworks n = level.getDataStorage().computeIfAbsent(TYPE);
        n.level = level;
        return n;
    }

    @Nullable
    public PipeNet netAt(BlockPos pos) {
        int id = this.index.get(pos.asLong());
        return id == 0 ? null : this.nets.get(id);
    }

    @Nullable
    public PipeNet byId(int id) {
        return this.nets.get(id);
    }

    void markDirty(BlockPos pos) {
        this.dirty.add(pos.asLong());
    }

    // ================================================================== ticking

    /** At the end of each server level's tick. */
    public static void levelTick(ServerLevel sl) {
        carryOver(sl);
        PipeNetworks n = sl.getDataStorage().get(TYPE);
        if (n == null) return;
        n.level = sl;
        n.flush();
        if (n.nets.isEmpty()) return;
        long now = sl.getGameTime();
        for (PipeNet net : n.nets.values()) if (net.wake <= now) net.update(sl, now);
        if (now % GROW_TICKS == 13) for (PipeNet net : n.nets.values()) if (net.growFish(sl, GROW_TICKS)) n.setDirty();
    }

    // ================================================================== rebuilding

    private boolean isPipe(long p, LongOpenHashSet trusted) {
        BlockPos pos = BlockPos.of(p);
        if (!this.level.isLoaded(pos)) return trusted.contains(p);
        return this.level.getBlockState(pos).getBlock() instanceof PipeTankBlock;
    }

    /** Works out again every network a marked pipe touched. */
    public void flush() {
        if (this.dirty.isEmpty() || this.level == null) return;
        long[] marks = this.dirty.toLongArray();
        this.dirty.clear();
        // Old networks touched, and every pipe they had (trusted where its chunk isn't loaded).
        Map<Integer, PipeNet> olds = new HashMap<>();
        LongOpenHashSet seeds = new LongOpenHashSet();
        for (long m : marks) {
            seeds.add(m);
            take(this.index.get(m), olds);
            for (Direction d : Direction.values()) take(this.index.get(BlockPos.offset(m, d)), olds);
        }
        LongOpenHashSet trusted = new LongOpenHashSet();
        for (PipeNet o : olds.values()) trusted.addAll(o.pipes);
        for (PipeNet o : olds.values()) seeds.addAll(o.pipes);
        for (PipeNet o : olds.values()) {
            this.nets.remove(o.id);
            for (long p : o.pipes) this.index.remove(p);
        }
        // Flood fill the pieces.
        int max = Config.PIPE_MAX_NETWORK.get();
        LongOpenHashSet seen = new LongOpenHashSet();
        List<LongOpenHashSet> parts = new ArrayList<>();
        for (long s : seeds) {
            if (seen.contains(s) || !isPipe(s, trusted)) continue;
            LongOpenHashSet part = new LongOpenHashSet();
            LongArrayFIFOQueue q = new LongArrayFIFOQueue();
            q.enqueue(s);
            seen.add(s);
            while (!q.isEmpty() && part.size() < max) {
                long p = q.dequeueLong();
                part.add(p);
                for (Direction d : Direction.values()) {
                    long n = BlockPos.offset(p, d);
                    if (seen.contains(n) || !isPipe(n, trusted)) continue;
                    // A pipe of a network we weren't rebuilding (joined through an unloaded edge): merge it in.
                    int other = this.index.get(n);
                    if (other != 0 && !olds.containsKey(other)) {
                        PipeNet o = this.nets.remove(other);
                        if (o != null) {
                            olds.put(o.id, o);
                            trusted.addAll(o.pipes);
                            for (long op : o.pipes) this.index.remove(op);
                        }
                    }
                    seen.add(n);
                    q.enqueue(n);
                }
            }
            // Over the size limit: what's left in the queue starts its own network next time round.
            while (!q.isEmpty()) seen.remove(q.dequeueLong());
            parts.add(part);
        }
        // Each old network goes on in the piece holding most of its pipes; the biggest old one keeps its id.
        Map<LongOpenHashSet, List<PipeNet>> heirs = new java.util.IdentityHashMap<>();
        List<PipeNet> orphans = new ArrayList<>();
        for (PipeNet o : olds.values()) {
            LongOpenHashSet best = null;
            int bestN = 0;
            for (LongOpenHashSet part : parts) {
                int c = 0;
                for (long p : o.pipes) if (part.contains(p)) c++;
                if (c > bestN) { bestN = c; best = part; }
            }
            if (best == null) orphans.add(o);
            else heirs.computeIfAbsent(best, k -> new ArrayList<>()).add(o);
        }
        List<PipeNet.Endpoint> known = new ArrayList<>();
        for (PipeNet o : olds.values()) known.addAll(o.endpoints);
        for (LongOpenHashSet part : parts) {
            List<PipeNet> from = heirs.getOrDefault(part, List.of());
            PipeNet net;
            if (from.isEmpty()) {
                net = new PipeNet(this.nextId++);
            } else {
                from = new ArrayList<>(from);
                from.sort((a, b) -> Integer.compare(b.pipes.size(), a.pipes.size()));
                net = from.get(0);
                for (int i = 1; i < from.size(); i++) net.absorb(this.level, from.get(i));
            }
            net.pipes = part;
            net.clearRoutes();
            net.refreshEndpoints(this.level, known);
            net.settleFish(this.level, marks[0]);
            net.wake = 0;
            this.nets.put(net.id, net);
            for (long p : part) this.index.put(p, net.id);
        }
        // Networks whose pipes are all gone: their fish and loads drop where the last pipe was.
        for (PipeNet o : orphans) {
            BlockPos at = BlockPos.of(marks[0]);
            for (PipeNet.HaulFish f : o.fish) if (f != null) PipeNet.dropFish(this.level, f, at);
        }
        setDirty();
    }

    private void take(int id, Map<Integer, PipeNet> olds) {
        if (id == 0 || olds.containsKey(id)) return;
        PipeNet n = this.nets.get(id);
        if (n != null) olds.put(id, n);
    }

    // ================================================================== saving

    public CompoundTag save(CompoundTag tag, com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops) {
        tag.putInt("NextId", this.nextId);
        ListTag list = new ListTag();
        for (PipeNet n : this.nets.values()) list.add(n.save(ops));
        tag.put("Networks", list);
        long[] d = this.dirty.toLongArray();
        if (d.length > 0) tag.putLongArray("Dirty", d);
        return tag;
    }

    private static PipeNetworks load(CompoundTag tag, com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops) {
        PipeNetworks n = new PipeNetworks();
        n.nextId = Math.max(1, tag.getIntOr("NextId", 0));
        for (Tag t : tag.getListOrEmpty("Networks")) {
            PipeNet net = PipeNet.load((CompoundTag) t, ops);
            n.nets.put(net.id, net);
            for (long p : net.pipes) n.index.put(p, net.id);
            n.nextId = Math.max(n.nextId, net.id + 1);
        }
        for (long d : tag.getLongArray("Dirty").orElse(new long[0])) n.dirty.add(d);
        return n;
    }
}
