package io.aeroengines;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HoseConnectorBlockEntity extends BlockEntity {
    private static final int RATE = 100; // mB per tick

    private BlockPos partner;
    /** Hook positions, only stored on the output end. */
    private List<BlockPos> hooks = new ArrayList<>();

    public HoseConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(AeroEngines.CONNECTOR_BE.get(), pos, state);
    }

    public BlockPos partner() { return partner; }

    public List<BlockPos> hooks() { return hooks; }

    public boolean isOutput() { return getBlockState().getValue(HoseConnectorBlock.OUTPUT); }

    public void connect(BlockPos other, List<BlockPos> route) {
        partner = other.immutable();
        hooks = new ArrayList<>(route);
        sync();
    }

    public void disconnect(boolean dropHose) {
        if (partner == null || level == null || level.isClientSide) return;
        BlockPos other = partner;
        partner = null;
        hooks = new ArrayList<>();
        sync();
        if (level.isLoaded(other) && level.getBlockEntity(other) instanceof HoseConnectorBlockEntity be
                && worldPosition.equals(be.partner)) {
            be.partner = null;
            be.hooks = new ArrayList<>();
            be.sync();
        }
        if (dropHose) Block.popResource(level, worldPosition, new ItemStack(AeroEngines.HOSE.get()));
    }

    private IFluidHandler attached(HoseConnectorBlockEntity connector) {
        Direction facing = connector.getBlockState().getValue(HoseConnectorBlock.FACING);
        return level.getCapability(Capabilities.FluidHandler.BLOCK,
                connector.worldPosition.relative(facing.getOpposite()), facing);
    }

    void serverTick() {
        if (partner == null || !level.isLoaded(partner)) return;
        if (!(level.getBlockEntity(partner) instanceof HoseConnectorBlockEntity other)
                || !worldPosition.equals(other.partner)) {
            // The other end vanished while this chunk was unloaded
            partner = null;
            hooks = new ArrayList<>();
            sync();
            return;
        }
        if (!isOutput()) return;
        if (level.getGameTime() % 20 == 0 && hooks.stream()
                .anyMatch(p -> level.isLoaded(p) && !level.getBlockState(p).is(AeroEngines.HOOK.get()))) {
            disconnect(true);
            return;
        }
        // No fluid filtering here: the hose carries anything, the receiving block decides
        IFluidHandler from = attached(this);
        IFluidHandler to = attached(other);
        if (from != null && to != null) FluidUtil.tryFluidTransfer(to, from, RATE, true);
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (partner != null) tag.putLong("Partner", partner.asLong());
        tag.putLongArray("Hooks", hooks.stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        partner = tag.contains("Partner") ? BlockPos.of(tag.getLong("Partner")) : null;
        hooks = new ArrayList<>(Arrays.stream(tag.getLongArray("Hooks")).mapToObj(BlockPos::of).toList());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
