package IGoByJake.orefishfarm.neoforge.mixin;

import IGoByJake.orefishfarm.client.StatBarsTooltip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

/** Since 26.4 a slot's tooltip skips NeoForge's GatherComponents event, so the stat bars go in here. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin {
    /** Every tooltip passes here just before it is drawn: a fish's stat line becomes bars. */
    @ModifyVariable(method = "setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ZI)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private List<ClientTooltipComponent> orefishfarm$statBars(List<ClientTooltipComponent> lines) {
        return StatBarsTooltip.swap(lines, t -> ((ClientTextTooltipAccessor) t).orefishfarm$text());
    }
}
