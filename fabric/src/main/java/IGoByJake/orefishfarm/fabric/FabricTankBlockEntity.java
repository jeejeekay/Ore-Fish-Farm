package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.block.TankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The fish tank's block entity on Fabric: its model's extras go to the chunk renderer as render data. */
public class FabricTankBlockEntity extends TankBlockEntity {
    /** What the tank model reads: the block's shape and whether it shows the coil. */
    public record Look(int shape, boolean coil) {}

    public FabricTankBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    public Object getRenderData() {
        return new Look(modelShape(), modelCoil());
    }

    /** The server's updates arrive through here on Fabric (Forge: onDataPacket). */
    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput in) {
        boolean client = this.level != null && this.level.isClientSide();
        Synced before = client ? synced() : null;
        super.loadAdditional(in);
        if (client) afterSync(before);
    }
}
