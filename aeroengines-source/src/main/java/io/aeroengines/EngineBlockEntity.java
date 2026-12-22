package io.aeroengines;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class EngineBlockEntity extends GeneratingKineticBlockEntity {
    /**
     * Deliberately not minecraft:water. Some mods put unrelated liquids in that tag
     * to get swimming physics, and those should still burn.
     */
    public static final TagKey<Fluid> NOT_FUEL = TagKey.create(Registries.FLUID, AeroEngines.id("not_engine_fuel"));

    public static boolean isFuel(FluidStack stack) {
        Fluid fluid = stack.getFluid();
        return fluid != Fluids.WATER && fluid != Fluids.FLOWING_WATER && !fluid.defaultFluidState().is(NOT_FUEL);
    }

    private final FluidTank tank = new FluidTank(8000, EngineBlockEntity::isFuel) {
        @Override
        protected void onContentsChanged() {
            tankDirty = true;
            setChanged();
        }
    };
    /** Resolves the front segment on every call, so pipes that cache the handler stay correct. */
    private final IFluidHandler handler = new IFluidHandler() {
        private FluidTank target() { return front().tank; }
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int i) { return target().getFluidInTank(i); }
        @Override public int getTankCapacity(int i) { return target().getTankCapacity(i); }
        @Override public boolean isFluidValid(int i, FluidStack s) { return isFuel(s); }
        @Override public int fill(FluidStack s, FluidAction a) { return target().fill(s, a); }
        @Override public FluidStack drain(FluidStack s, FluidAction a) { return target().drain(s, a); }
        @Override public FluidStack drain(int max, FluidAction a) { return target().drain(max, a); }
    };

    private boolean tankDirty;
    private int cylinders;
    private int rpm;
    private float capacity;
    private double fuelOwed;

    public EngineBlockEntity(BlockPos pos, BlockState state) {
        super(AeroEngines.ENGINE_BE.get(), pos, state);
        cylinders = type().startCylinders;
    }

    public EngineType type() {
        return ((EngineBlock) getBlockState().getBlock()).type;
    }

    public IFluidHandler fluidHandler() {
        return handler;
    }

    public int cylinders() {
        return cylinders;
    }

    private Direction facing() {
        return getBlockState().getValue(EngineBlock.FACING);
    }

    private boolean isSameSegment(BlockPos pos) {
        BlockState other = level.getBlockState(pos);
        return other.is(getBlockState().getBlock()) && other.getValue(EngineBlock.FACING) == facing();
    }

    public boolean isFront() {
        return type().maxSegments == 1 || !isSameSegment(worldPosition.relative(facing()));
    }

    private EngineBlockEntity front() {
        if (level == null || type().maxSegments == 1) return this;
        BlockPos pos = worldPosition;
        for (int i = 0; i < 64 && isSameSegment(pos.relative(facing())); i++)
            pos = pos.relative(facing());
        return level.getBlockEntity(pos) instanceof EngineBlockEntity e ? e : this;
    }

    public boolean addCylinder() {
        if (cylinders >= type().maxCylinders) return false;
        cylinders++;
        setChanged();
        sendData();
        return true;
    }

    public boolean removeCylinder() {
        if (cylinders <= type().startCylinders) return false;
        cylinders--;
        setChanged();
        sendData();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;

        int newRpm = 0;
        float newCapacity = 0;
        if (isFront()) {
            EngineType type = type();
            int signal = 0, segments = 0;
            BlockPos pos = worldPosition;
            do {
                signal = Math.max(signal, level.getBestNeighborSignal(pos));
                segments++;
                pos = pos.relative(facing().getOpposite());
            } while (segments < type.maxSegments && isSameSegment(pos));

            int count = type.takesPistons() ? cylinders : type.cylindersPerSegment * segments;
            if (signal > 0 && !tank.isEmpty()) {
                newRpm = Math.max(1, type.maxRpm * signal / 15);
                newCapacity = count * type.capacityPerCylinder;
                fuelOwed += count * type.fuelPerCylinder * signal / 15.0 / 20.0;
                int whole = (int) fuelOwed;
                if (whole > 0) {
                    tank.drain(whole, IFluidHandler.FluidAction.EXECUTE);
                    fuelOwed -= whole;
                }
            }
        }
        if (newRpm != rpm || newCapacity != capacity) {
            rpm = newRpm;
            capacity = newCapacity;
            updateGeneratedRotation();
            setChanged();
        }
        if (tankDirty && level.getGameTime() % 10 == 0) {
            tankDirty = false;
            sendData();
        }
    }

    @Override
    public float getGeneratedSpeed() {
        return rpm == 0 ? 0 : convertToDirection(rpm, facing());
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = capacity;
        return capacity;
    }

    @Override
    public void destroy() {
        int extra = cylinders - type().startCylinders;
        if (extra > 0 && !level.isClientSide)
            Block.popResource(level, worldPosition, new ItemStack(AeroEngines.PISTON.get(), extra));
        super.destroy();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        super.addToGoggleTooltip(tooltip, sneaking);
        FluidTank shown = front().tank;
        Component fuel = shown.isEmpty() ? Component.literal("empty") : shown.getFluid().getHoverName();
        tooltip.add(Component.literal("    Fuel: ").append(fuel)
                .append(" " + shown.getFluidAmount() + " / " + shown.getCapacity() + " mB")
                .withStyle(ChatFormatting.GRAY));
        if (type().takesPistons())
            tooltip.add(Component.literal("    Cylinders: " + cylinders + " / " + type().maxCylinders)
                    .withStyle(ChatFormatting.GRAY));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("Cylinders", cylinders);
        tag.putInt("Rpm", rpm);
        tag.putFloat("Capacity", capacity);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        tank.readFromNBT(registries, tag.getCompound("Tank"));
        cylinders = Math.max(type().startCylinders, tag.getInt("Cylinders"));
        rpm = tag.getInt("Rpm");
        capacity = tag.getFloat("Capacity");
    }
}
