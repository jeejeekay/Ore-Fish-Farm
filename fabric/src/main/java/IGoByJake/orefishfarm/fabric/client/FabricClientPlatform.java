package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.platform.ClientPlatform;
import net.fabricmc.fabric.api.client.model.BakedModelManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

/** {@link ClientPlatform} on Fabric. */
public final class FabricClientPlatform implements ClientPlatform {
    @Override
    public BakedModel model(ResourceLocation id) {
        ModelManager models = Minecraft.getInstance().getModelManager();
        BakedModel m = BakedModelManagerHelper.getModel(models, id);
        return m == null ? models.getMissingModel() : m;
    }

    @Override
    public IGoByJake.orefishfarm.client.GlassMode glassMode() {
        var loader = net.fabricmc.loader.api.FabricLoader.getInstance();
        if (loader.isModLoaded("embeddium")) return IGoByJake.orefishfarm.client.GlassMode.ON_WATER; // (it also calls itself sodium)
        var sodium = loader.getModContainer("sodium");
        if (sodium.isEmpty()) return IGoByJake.orefishfarm.client.GlassMode.OWN_LAYER;
        String version = sodium.get().getMetadata().getVersion().getFriendlyString();
        return version.startsWith("0.5.") || version.startsWith("0.4.") ? IGoByJake.orefishfarm.client.GlassMode.LAST : IGoByJake.orefishfarm.client.GlassMode.SORTED;
    }

    @Override
    public int guiLeft(AbstractContainerScreen<?> screen) {
        return screen.leftPos;
    }

    @Override
    public int guiTop(AbstractContainerScreen<?> screen) {
        return screen.topPos;
    }

    @Override
    public @Nullable Slot hoveredSlot(AbstractContainerScreen<?> screen) {
        return screen.hoveredSlot;
    }
}
