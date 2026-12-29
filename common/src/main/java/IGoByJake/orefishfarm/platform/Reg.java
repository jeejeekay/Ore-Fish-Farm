package IGoByJake.orefishfarm.platform;

import net.minecraft.resources.Identifier;

import java.util.function.Supplier;

/**
 * Something this mod registers, by id. {@link #get()} gives the registered object (on Forge only once registration
 * has run; on Fabric at once). Takes the place of Forge's RegistryObject in the shared code.
 */
public final class Reg<T> implements Supplier<T> {
    private final Identifier id;
    private final Supplier<T> value;

    public Reg(Identifier id, Supplier<T> value) {
        this.id = id;
        this.value = value;
    }

    @Override
    public T get() {
        return this.value.get();
    }

    public Identifier getId() {
        return this.id;
    }
}
