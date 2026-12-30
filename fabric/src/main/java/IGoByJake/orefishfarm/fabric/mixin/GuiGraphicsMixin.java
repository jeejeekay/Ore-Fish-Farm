package IGoByJake.orefishfarm.fabric.mixin;

import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Tooltips on Fabric: a fish's stat line drawn as bars (since 26.4 also a mixin on NeoForge), and none over the tackle bubble (Forge: RenderTooltipEvent.Pre). */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin {
    @Inject(method = "tooltip", at = @At("HEAD"), cancellable = true)
    private void orefishfarm$tackleBubble(Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner positioner, @Nullable Identifier style, int linesBeforeSpace, CallbackInfo ci) {
        if (TackleBubble.hideTooltip(x, y)) ci.cancel();
    }

    /** Every tooltip passes here just before it is drawn: a fish's stat line becomes bars. */
    @ModifyVariable(method = "setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ZI)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private List<ClientTooltipComponent> orefishfarm$statBars(List<ClientTooltipComponent> lines) {
        return StatBarsTooltip.swap(lines, t -> ((ClientTextTooltipAccessor) t).orefishfarm$text());
    }
}
