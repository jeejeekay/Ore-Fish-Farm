package IGoByJake.orefishfarm.platform;

import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

/**
 * Something this mod registers, by id. {@link #get()} gives the registered object (on Forge only once registration
 * has run; on Fabric at once). Takes the place of Forge's RegistryObject in the shared code.
 */
public final class Reg<T> implements Supplier<T> {
    private final ResourceLocation id;
    private final Supplier<T> value;

    public Reg(ResourceLocation id, Supplier<T> value) {
        this.id = id;
        this.value = value;
    }

    @Override
    public T get() {
        return this.value.get();
    }

    public ResourceLocation getId() {
        return this.id;
    }
}
