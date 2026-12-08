package io.qihai.content.item;

import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.network.TrainingGroundEditSyncS2CPayload;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * 训练场编辑 — 外观木镐（需管理面板权限或 OP 4）。
 * 左键点方块设角点1，右键点方块设角点2，潜行右键清空并停用训练场模拟区。
 */
public class TrainingGroundEditItem extends Item {

    public TrainingGroundEditItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void registerEvents() {
        TrainingGroundZone.registerLifecycle();
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof TrainingGroundEditItem)) {
                return InteractionResult.PASS;
            }
            if (!checkPermission(player, level)) {
                return InteractionResult.FAIL;
            }
            applyCorner(player, level, pos, true);
            return InteractionResult.SUCCESS;
        });
    }

    private static boolean checkPermission(Player player, Level level) {
        if (player == null) {
            return false;
        }
        if (level.isClientSide) {
            return AdminPanelItem.isAuthorized(player, level);
        }
        if (player instanceof ServerPlayer sp && AdminPanelAccess.canUse(sp)) {
            return true;
        }
        AdminPanelItem.notifyDenied(player);
        return false;
    }

    @Override
    public boolean canAttackBlock(@NotNull BlockState state, @NotNull Level level,
                                  @NotNull BlockPos pos, @NotNull Player player) {
        return false;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(
            @NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!checkPermission(player, level)) {
            return InteractionResultHolder.fail(stack);
        }
        clearZone(player, level);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!checkPermission(player, level)) {
            return InteractionResult.FAIL;
        }
        if (player.isShiftKeyDown()) {
            clearZone(player, level);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        applyCorner(player, level, context.getClickedPos(), false);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void clearZone(Player player, Level level) {
        TrainingGroundEditSelection.clear(player);
        TrainingGroundZone.clear(level);
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            TrainingGroundEditSyncS2CPayload.broadcast(serverLevel.getServer());
            player.displayClientMessage(Component.translatable("message.qihai.training_ground_edit.area", 0), true);
        }
    }

    private static void applyCorner(Player player, Level level, BlockPos pos, boolean left) {
        TrainingGroundEditSelection.State state = left
                ? TrainingGroundEditSelection.setPos1(player, pos)
                : TrainingGroundEditSelection.setPos2(player, pos);
        boolean activated = false;
        if (state.pos1() != null && state.pos2() != null) {
            activated = TrainingGroundZone.activateFromSelection(level, state);
        }
        if (level.isClientSide) {
            return;
        }
        if (level instanceof ServerLevel serverLevel) {
            TrainingGroundEditSyncS2CPayload.broadcast(serverLevel.getServer());
        }
        String key = left
                ? "message.qihai.training_ground_edit.pos1"
                : "message.qihai.training_ground_edit.pos2";
        player.displayClientMessage(Component.translatable(key, pos.getX(), pos.getY(), pos.getZ()), true);
        if (state.pos1() != null && state.pos2() != null) {
            player.displayClientMessage(Component.translatable(
                    "message.qihai.training_ground_edit.area",
                    state.volumeBlocks()), true);
            if (activated) {
                player.displayClientMessage(Component.translatable(
                        "message.qihai.training_ground_edit.simulate_on"), true);
            }
        }
    }
}
