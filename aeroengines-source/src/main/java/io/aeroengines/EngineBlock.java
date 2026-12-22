package io.aeroengines;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;

public class EngineBlock extends DirectionalKineticBlock implements IBE<EngineBlockEntity> {
    public final EngineType type;

    public EngineBlock(Properties properties, EngineType type) {
        super(properties);
        this.type = type;
    }

    /** Clicking an engine of the same kind lines the new block up with it, so stacking works from any side. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState clicked = context.getLevel().getBlockState(
                context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        if (type.maxSegments > 1 && clicked.is(this))
            return defaultBlockState().setValue(FACING, clicked.getValue(FACING));
        return super.getStateForPlacement(context);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof EngineBlockEntity engine))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;

        if (stack.is(AeroEngines.PISTON.get()) && type.takesPistons()) {
            if (!level.isClientSide && engine.addCylinder() && !player.getAbilities().instabuild)
                stack.shrink(1);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // Buckets, tanks and any other mod's fluid container
        if (FluidUtil.getFluidHandler(stack.copyWithCount(1)).isPresent()) {
            if (!level.isClientSide)
                FluidUtil.interactWithFluidHandler(player, hand, engine.fluidHandler());
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Crouch + empty hand takes a piston back out. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !type.takesPistons()
                || !(level.getBlockEntity(pos) instanceof EngineBlockEntity engine))
            return InteractionResult.PASS;
        if (!level.isClientSide && engine.removeCylinder() && !player.getAbilities().instabuild)
            player.getInventory().placeItemBackInInventory(new ItemStack(AeroEngines.PISTON.get()));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Class<EngineBlockEntity> getBlockEntityClass() {
        return EngineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends EngineBlockEntity> getBlockEntityType() {
        return AeroEngines.ENGINE_BE.get();
    }
}
