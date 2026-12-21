package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.block.TankBlockEntity;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import team.reborn.energy.api.EnergyStorage;

/** Power through Team Reborn Energy (only loaded when that mod is installed): power aquariums give it out. */
final class FabricEnergy {
    private FabricEnergy() {}

    static void register(BlockEntityType<? extends TankBlockEntity> tank) {
        EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.givesEnergy() ? new TankEnergy(be) : null, tank);
    }

    static boolean takes(Level level, BlockPos pos, Direction side) {
        EnergyStorage s = EnergyStorage.SIDED.find(level, pos, side);
        return s != null && s.supportsInsertion();
    }

    static int give(Level level, BlockPos pos, Direction side, int amount, boolean simulate) {
        EnergyStorage s = EnergyStorage.SIDED.find(level, pos, side);
        if (s == null || !s.supportsInsertion() || amount <= 0) return 0;
        try (Transaction tx = Transaction.openOuter()) {
            long n = s.insert(amount, tx);
            if (!simulate) tx.commit();
            return (int) n;
        }
    }

    /** The aquarium's buffer, output only. */
    private static final class TankEnergy extends SnapshotParticipant<Integer> implements EnergyStorage {
        private final TankBlockEntity tank;

        TankEnergy(TankBlockEntity tank) {
            this.tank = tank;
        }

        @Override
        public boolean supportsInsertion() {
            return false;
        }

        @Override
        public long insert(long maxAmount, TransactionContext tx) {
            return 0;
        }

        @Override
        public long extract(long maxAmount, TransactionContext tx) {
            int n = this.tank.extractEnergy((int) Math.min(Integer.MAX_VALUE, maxAmount), true);
            if (n <= 0) return 0;
            updateSnapshots(tx);
            return this.tank.extractEnergy(n, false);
        }

        @Override
        public long getAmount() {
            return this.tank.energyStored();
        }

        @Override
        public long getCapacity() {
            return this.tank.energyMax();
        }

        @Override
        protected Integer createSnapshot() {
            return this.tank.energyStored();
        }

        @Override
        protected void readSnapshot(Integer snapshot) {
            this.tank.setEnergyStored(snapshot);
        }
    }
}
