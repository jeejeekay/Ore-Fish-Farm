package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.entity.DataFish;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.IShearable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The data fish with NeoForge's shearing hook, so other mods' shears and machines can shear it too. */
public class NeoDataFish extends DataFish implements IShearable {
    public NeoDataFish(EntityType<? extends AbstractFish> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean isShearable(@Nullable Player player, @NotNull ItemStack shears, Level level, BlockPos pos) {
        return canShear();
    }

    @Override
    public @NotNull List<ItemStack> onSheared(@Nullable Player player, @NotNull ItemStack shears, Level level, BlockPos pos) {
        return shearOff(player == null ? SoundSource.BLOCKS : SoundSource.PLAYERS);
    }
}
