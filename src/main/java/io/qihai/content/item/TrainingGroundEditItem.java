package io.qihai.content.item;

import io.qihai.network.TrainingGroundEditSyncS2CPayload;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * 训练场编辑 — 外观木镐。
 * 左键点方块设角点1，右键点方块设角点2；所有手持本工具的玩家可见同一框选。
 */
public class TrainingGroundEditItem extends Item {

    public TrainingGroundEditItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void registerEvents() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof TrainingGroundEditItem)) {
                return InteractionResult.PASS;
            }
            applyCorner(player, level, pos, true);
            return InteractionResult.SUCCESS;
        });
    }

    @Override
    public boolean canAttackBlock(@NotNull BlockState state, @NotNull Level level,
                                  @NotNull BlockPos pos, @NotNull Player player) {
        return false;
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        applyCorner(player, context.getLevel(), context.getClickedPos(), false);
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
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
