package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.neoforge.client.NeoTankModel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;
import org.jetbrains.annotations.NotNull;

/**
 * The fish tank's block entity with NeoForge's extras: model data and update packets. Its item and energy
 * capabilities are registered in {@link OreFishFarmNeo}; the render bounds come from AquariumRenderer.
 */
public class NeoTankBlockEntity extends TankBlockEntity {
    public NeoTankBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    public @NotNull ModelData getModelData() {
        return ModelData.builder().with(NeoTankModel.EXTRAS, modelShape()).with(NeoTankModel.COIL, modelCoil()).build();
    }

    @Override
    public void onDataPacket(Connection net, net.minecraft.world.level.storage.ValueInput in) {
        Synced before = synced();
        super.onDataPacket(net, in);
        afterSync(before);
    }

    @Override
    protected void remodel() {
        requestModelDataUpdate();
    }

    /** The aquarium's FE buffer, reachable from any of its blocks. Output only. */
    static final class Energy extends net.neoforged.neoforge.transfer.transaction.SnapshotJournal<Integer> implements net.neoforged.neoforge.transfer.energy.EnergyHandler {
        private final TankBlockEntity self;

        Energy(TankBlockEntity self) {
            this.self = self;
        }

        @Override
        public long getAmountAsLong() {
            return this.self.energyStored();
        }

        @Override
        public long getCapacityAsLong() {
            return this.self.energyMax();
        }

        @Override
        public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
            return 0;
        }

        @Override
        public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
            if (amount <= 0 || this.self.extractEnergy(amount, true) <= 0) return 0;
            updateSnapshots(tx);
            return this.self.extractEnergy(amount, false);
        }

        @Override
        protected Integer createSnapshot() {
            return this.self.energyStored();
        }

        @Override
        protected void revertToSnapshot(Integer was) {
            this.self.setEnergyStored(was);
        }
    }
}
