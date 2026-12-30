package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

/** {@link ClientPlatform} on NeoForge. */
public final class NeoClientPlatform implements ClientPlatform {
    @Override
    public BakedModel model(ResourceLocation id) {
        return Minecraft.getInstance().getModelManager().getModel(net.minecraft.client.resources.model.ModelResourceLocation.standalone(id));
    }

    @Override
    public IGoByJake.orefishfarm.client.GlassMode glassMode() {
        var mods = net.neoforged.fml.ModList.get();
        return mods.isLoaded("embeddium") ? IGoByJake.orefishfarm.client.GlassMode.ON_WATER : mods.isLoaded("sodium") ? IGoByJake.orefishfarm.client.GlassMode.SORTED : IGoByJake.orefishfarm.client.GlassMode.OWN_LAYER;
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
