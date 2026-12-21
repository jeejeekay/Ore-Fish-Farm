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
