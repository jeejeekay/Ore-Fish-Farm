package IGoByJake.orefishfarm.forge;

import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.forge.client.ForgeTankModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The fish tank's block entity with Forge's extras: item and energy capabilities, model data, render bounds. */
public class ForgeTankBlockEntity extends TankBlockEntity {
    private final LazyOptional<net.minecraftforge.items.IItemHandler> itemCap = LazyOptional.of(() -> ForgeItems.expose(automation()));
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> new Energy(this));

    public ForgeTankBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) return this.itemCap.cast();
        if (cap == ForgeCapabilities.ENERGY && givesEnergy()) return this.energyCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        this.itemCap.invalidate();
        this.energyCap.invalidate();
    }

    @Override
    public AABB getRenderBoundingBox() {
        return renderBounds();
    }

    @Override
    public @NotNull ModelData getModelData() {
        return ModelData.builder().with(ForgeTankModel.EXTRAS, modelShape()).with(ForgeTankModel.COIL, modelCoil()).build();
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
        Synced before = synced();
        super.onDataPacket(net, pkt);
        afterSync(before);
    }

    @Override
    protected void remodel() {
        requestModelDataUpdate();
    }

    /** The aquarium's FE buffer, reachable from any of its blocks. Output only. */
    private record Energy(TankBlockEntity self) implements IEnergyStorage {
        @Override public int receiveEnergy(int max, boolean simulate) { return 0; }
        @Override public int extractEnergy(int max, boolean simulate) { return this.self.extractEnergy(max, simulate); }
        @Override public int getEnergyStored() { return this.self.energyStored(); }
        @Override public int getMaxEnergyStored() { return this.self.energyMax(); }
        @Override public boolean canExtract() { return true; }
        @Override public boolean canReceive() { return false; }
    }
}
