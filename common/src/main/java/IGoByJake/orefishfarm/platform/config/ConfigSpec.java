package IGoByJake.orefishfarm.platform.config;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * This mod's settings file, the same on every loader: a TOML file with sections, a comment over each setting and its
 * allowed range, laid out like the file Forge wrote before (so a pack's existing orefishfarm-common.toml still reads).
 * Read once at start-up; a value that is missing, unreadable or out of range is replaced by its default and the file
 * is written back with it.
 */
public final class ConfigSpec {
    private static final Logger LOG = LogUtils.getLogger();
    private final List<Entry<?>> entries;
    private final Map<String, List<String>> sectionComments;

    private ConfigSpec(List<Entry<?>> entries, Map<String, List<String>> sectionComments) {
        this.entries = entries;
        this.sectionComments = sectionComments;
    }

    /** Reads the file (writing it first if there is none, or back if anything had to be fixed). */
    public void load(Path file) {
        Map<String, Object> read = new LinkedHashMap<>();
        boolean fix = !Files.isRegularFile(file);
        if (!fix) {
            try {
                read = Toml.parse(Files.readString(file, StandardCharsets.UTF_8));
            } catch (Exception e) {
                LOG.warn("Ore Fish Farm: couldn't read {} ({}); using the defaults and writing it again", file, e.toString());
                fix = true;
            }
        }
        for (Entry<?> e : this.entries) {
            Object raw = read.get(e.path());
            if (raw == null || !e.accept(raw)) {
                if (raw != null) LOG.warn("Ore Fish Farm: {} = {} in {} isn't allowed; using {}", e.path(), raw, file.getFileName(), e.def);
                e.reset();
                fix = true;
            }
        }
        if (fix) {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, write(), StandardCharsets.UTF_8);
            } catch (IOException ex) {
                LOG.warn("Ore Fish Farm: couldn't write {}: {}", file, ex.toString());
            }
        }
    }

    private String write() {
        StringBuilder out = new StringBuilder();
        String section = null;
        for (Entry<?> e : this.entries) {
            String sec = e.section;
            if (!sec.equals(section)) {
                section = sec;
                if (out.length() > 0) out.append('\n');
                for (String c : this.sectionComments.getOrDefault(sec, List.of())) out.append('#').append(c).append('\n');
                if (!sec.isEmpty()) out.append('[').append(sec).append("]\n");
            }
            String indent = sec.isEmpty() ? "" : "\t";
            for (String c : e.comment) out.append(indent).append('#').append(c).append('\n');
            if (e.rangeText != null) out.append(indent).append("#Range: ").append(e.rangeText).append('\n');
            out.append(indent).append(e.key).append(" = ").append(Toml.format(e.value)).append('\n');
        }
        return out.toString();
    }

    // ------------------------------------------------------------------ values

    public abstract static class Entry<T> {
        final String section, key;
        final List<String> comment;
        final T def;
        final String rangeText;
        T value;

        Entry(String section, String key, List<String> comment, T def, String rangeText) {
            this.section = section;
            this.key = key;
            this.comment = comment;
            this.def = def;
            this.rangeText = rangeText;
            this.value = def;
        }

        String path() {
            return this.section.isEmpty() ? this.key : this.section + "." + this.key;
        }

        void reset() {
            this.value = this.def;
        }

        /** Takes the value read from the file if it is allowed. */
        abstract boolean accept(Object raw);

        public T get() {
            return this.value;
        }
    }

    public static final class ConfigValue<T> extends Entry<T> {
        private final Predicate<Object> check;

        ConfigValue(String section, String key, List<String> comment, T def, Predicate<Object> check) {
            super(section, key, comment, def, null);
            this.check = check;
        }

        @Override
        @SuppressWarnings("unchecked")
        boolean accept(Object raw) {
            if (!this.check.test(raw)) return false;
            this.value = (T) raw;
            return true;
        }
    }

    public static final class IntValue extends Entry<Integer> {
        private final int min, max;

        IntValue(String section, String key, List<String> comment, int def, int min, int max) {
            super(section, key, comment, def, min + " ~ " + max);
            this.min = min;
            this.max = max;
        }

        @Override
        boolean accept(Object raw) {
            if (!(raw instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())) return false;
            long v = n.longValue();
            if (v < this.min || v > this.max) return false;
            this.value = (int) v;
            return true;
        }
    }

    public static final class DoubleValue extends Entry<Double> {
        private final double min, max;

        DoubleValue(String section, String key, List<String> comment, double def, double min, double max) {
            super(section, key, comment, def, min + " ~ " + max);
            this.min = min;
            this.max = max;
        }

        @Override
        boolean accept(Object raw) {
            if (!(raw instanceof Number n)) return false;
            double v = n.doubleValue();
            if (Double.isNaN(v) || v < this.min || v > this.max) return false;
            this.value = v;
            return true;
        }
    }

    // ------------------------------------------------------------------ building

    public static final class Builder {
        private final List<Entry<?>> entries = new ArrayList<>();
        private final Map<String, List<String>> sectionComments = new LinkedHashMap<>();
        private final List<String> path = new ArrayList<>();
        private List<String> pending = List.of();

        public Builder comment(String... lines) {
            this.pending = List.of(lines);
            return this;
        }

        /** Opens a section; a comment just before it goes over the section's header. */
        public Builder push(String name) {
            this.path.add(name);
            if (!this.pending.isEmpty()) this.sectionComments.put(section(), this.pending);
            this.pending = List.of();
            return this;
        }

        public Builder pop() {
            this.path.remove(this.path.size() - 1);
            return this;
        }

        private String section() {
            return String.join(".", this.path);
        }

        private List<String> take() {
            List<String> c = this.pending;
            this.pending = List.of();
            return c;
        }

        public IntValue defineInRange(String key, int def, int min, int max) {
            IntValue v = new IntValue(section(), key, take(), def, min, max);
            this.entries.add(v);
            return v;
        }

        public DoubleValue defineInRange(String key, double def, double min, double max) {
            DoubleValue v = new DoubleValue(section(), key, take(), def, min, max);
            this.entries.add(v);
            return v;
        }

        public ConfigValue<Boolean> define(String key, boolean def) {
            ConfigValue<Boolean> v = new ConfigValue<>(section(), key, take(), def, raw -> raw instanceof Boolean);
            this.entries.add(v);
            return v;
        }

        /** A list whose every element passes {@code element}. */
        public <T> ConfigValue<List<? extends T>> defineList(String key, List<? extends T> def, Predicate<Object> element) {
            ConfigValue<List<? extends T>> v = new ConfigValue<>(section(), key, take(), def,
                    raw -> raw instanceof List<?> l && l.stream().allMatch(element));
            this.entries.add(v);
            return v;
        }

        public ConfigSpec build() {
            return new ConfigSpec(List.copyOf(this.entries), Map.copyOf(this.sectionComments));
        }
    }
}
