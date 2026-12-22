package io.aeroengines;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FuelHoseItem extends Item {
    private static final int MAX_SEGMENT = 16;
    private static final int MAX_HOOKS = 8;

    public FuelHoseItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        boolean hook = level.getBlockState(pos).is(AeroEngines.HOOK.get());
        HoseConnectorBlockEntity end = level.getBlockEntity(pos) instanceof HoseConnectorBlockEntity be ? be : null;
        if (player == null || (!hook && end == null)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String dimension = level.dimension().location().toString();
        boolean started = data.contains("Start") && dimension.equals(data.getString("Dim"));

        // Crouch-click a hosed connector to take the hose off
        if (end != null && player.isShiftKeyDown() && end.partner() != null) {
            end.disconnect(true);
            return InteractionResult.CONSUME;
        }
        if (end != null && end.partner() != null) return say(player, "busy");

        List<BlockPos> route = new ArrayList<>(Arrays.stream(data.getLongArray("Hooks"))
                .mapToObj(BlockPos::of).toList());

        if (!started) {
            if (end == null) return InteractionResult.PASS;
            data = new CompoundTag();
            data.putLong("Start", pos.asLong());
            data.putString("Dim", dimension);
            store(stack, data);
            return say(player, "first");
        }

        BlockPos startPos = BlockPos.of(data.getLong("Start"));
        if (!(level.getBlockEntity(startPos) instanceof HoseConnectorBlockEntity start) || start.partner() != null) {
            store(stack, new CompoundTag());
            return say(player, "gone");
        }
        BlockPos last = route.isEmpty() ? startPos : route.get(route.size() - 1);
        if (last.distSqr(pos) > MAX_SEGMENT * MAX_SEGMENT) {
            player.displayClientMessage(Component.translatable("message.aeroengines.too_long", MAX_SEGMENT), true);
            return InteractionResult.CONSUME;
        }
        if (hook) {
            if (route.size() >= MAX_HOOKS) return say(player, "hooks");
            route.add(pos.immutable());
            data.putLongArray("Hooks", route.stream().mapToLong(BlockPos::asLong).toArray());
            store(stack, data);
            return InteractionResult.CONSUME;
        }
        if (start.isOutput() == end.isOutput()) return say(player, "same_kind");

        // The route is always saved from the output end
        if (start.isOutput()) {
            start.connect(pos, route);
            end.connect(startPos, List.of());
        } else {
            end.connect(startPos, route.reversed());
            start.connect(pos, List.of());
        }
        store(stack, new CompoundTag());
        if (!player.getAbilities().instabuild) stack.shrink(1);
        return say(player, "connected");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !stack.has(DataComponents.CUSTOM_DATA))
            return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) {
            store(stack, new CompoundTag());
            say(player, "cancelled");
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void store(ItemStack stack, CompoundTag data) {
        if (data.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    private static InteractionResult say(Player player, String key) {
        player.displayClientMessage(Component.translatable("message.aeroengines." + key), true);
        return InteractionResult.CONSUME;
    }
}
