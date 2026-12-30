package IGoByJake.orefishfarm.forge.client;

import IGoByJake.orefishfarm.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

/** {@link ClientPlatform} on Forge. */
public final class ForgeClientPlatform implements ClientPlatform {
    @Override
    public BakedModel model(ResourceLocation id) {
        return Minecraft.getInstance().getModelManager().getModel(id);
    }

    @Override
    public IGoByJake.orefishfarm.client.GlassMode glassMode() {
        var mods = net.minecraftforge.fml.ModList.get();
        if (mods.isLoaded("embeddium")) return IGoByJake.orefishfarm.client.GlassMode.ON_WATER; // (it also calls itself rubidium)
        return mods.isLoaded("rubidium") ? IGoByJake.orefishfarm.client.GlassMode.LAST : IGoByJake.orefishfarm.client.GlassMode.OWN_LAYER;
    }

    @Override
    public int guiLeft(AbstractContainerScreen<?> screen) {
        return screen.getGuiLeft();
    }

    @Override
    public int guiTop(AbstractContainerScreen<?> screen) {
        return screen.getGuiTop();
    }

    @Override
    public @Nullable Slot hoveredSlot(AbstractContainerScreen<?> screen) {
        return screen.getSlotUnderMouse();
    }
}
