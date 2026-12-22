package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.neoforge.client.NeoTankModel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.energy.IEnergyStorage;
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
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, net.minecraft.core.HolderLookup.Provider regs) {
        Synced before = synced();
        super.onDataPacket(net, pkt, regs);
        afterSync(before);
    }

    @Override
    protected void remodel() {
        requestModelDataUpdate();
    }

    /** The aquarium's FE buffer, reachable from any of its blocks. Output only. */
    record Energy(TankBlockEntity self) implements IEnergyStorage {
        @Override public int receiveEnergy(int max, boolean simulate) { return 0; }
        @Override public int extractEnergy(int max, boolean simulate) { return this.self.extractEnergy(max, simulate); }
        @Override public int getEnergyStored() { return this.self.energyStored(); }
        @Override public int getMaxEnergyStored() { return this.self.energyMax(); }
        @Override public boolean canExtract() { return true; }
        @Override public boolean canReceive() { return false; }
    }
}
