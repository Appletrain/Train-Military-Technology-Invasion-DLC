package io.qihai.content.item;

import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.entity.TrainingDummyFakePlayer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * 轨道移动 — 外观为铁块。
 * <ul>
 *   <li>蹲下右键训练假人：绑定 / 再对同一假人：解绑</li>
 *   <li>绑定后右键方块：在点击面外侧放下轨道；假人沿轨道上方以行走速度移动</li>
 * </ul>
 */
public class TrackMoveItem extends Item {

    public TrackMoveItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void registerEvents() {
        UseEntityCallback.EVENT.register(TrackMoveItem::onUseEntity);
        TrackMoveDriver.register();
    }

    private static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand,
                                                 Entity entity, net.minecraft.world.phys.EntityHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof TrackMoveItem)) {
            return InteractionResult.PASS;
        }
        if (!(entity instanceof TrainingDummyFakePlayer dummy)) {
            return InteractionResult.PASS;
        }
        // 手持轨道移动右键假人：只绑定/解绑，绝不把物品交给假人或打开其物品栏
        if (level.isClientSide) {
            return AdminPanelItem.isAuthorized(player, level)
                    ? InteractionResult.SUCCESS
                    : InteractionResult.FAIL;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !AdminPanelAccess.canUse(serverPlayer)) {
            AdminPanelItem.notifyDenied(player);
            return InteractionResult.FAIL;
        }
        if (!player.isShiftKeyDown()) {
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.SUCCESS;
        }

        if (TrackMoveBinding.isBoundTo(player.getUUID(), dummy.getUUID())) {
            TrackMoveBinding.unbind(player.getUUID());
            player.displayClientMessage(Component.translatable(
                    "message.qihai.track_move.unbind", dummy.getGameProfile().getName()), true);
        } else {
            TrackMoveBinding.bind(player.getUUID(), dummy.getUUID());
            player.displayClientMessage(Component.translatable(
                    "message.qihai.track_move.bind", dummy.getGameProfile().getName()), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        // 蹲下留给绑定假人，不在此铺轨
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (level.isClientSide) {
            return AdminPanelItem.isAuthorized(player, level)
                    ? InteractionResult.SUCCESS
                    : InteractionResult.FAIL;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !AdminPanelAccess.canUse(serverPlayer)) {
            AdminPanelItem.notifyDenied(player);
            return InteractionResult.FAIL;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        if (TrackMoveBinding.getBoundDummy(player.getUUID()) == null) {
            player.displayClientMessage(Component.translatable(
                    "message.qihai.track_move.need_bind"), true);
            return InteractionResult.FAIL;
        }

        BlockPos placePos = context.getClickedPos().relative(context.getClickedFace());
        BlockState state = level.getBlockState(placePos);
        if (!state.canBeReplaced()) {
            player.displayClientMessage(Component.translatable(
                    "message.qihai.track_move.place_blocked"), true);
            return InteractionResult.FAIL;
        }

        boolean added = TrackMoveBinding.addTrack(player.getUUID(), serverLevel, placePos);
        if (!added) {
            player.displayClientMessage(Component.translatable(
                    "message.qihai.track_move.place_duplicate"), true);
            return InteractionResult.FAIL;
        }
        TrackMoveBinding.PathState path = TrackMoveBinding.getPath(
                TrackMoveBinding.getBoundDummy(player.getUUID()));
        int count = path != null ? path.nodes.size() : 0;
        player.displayClientMessage(Component.translatable(
                "message.qihai.track_move.place", count), true);
        return InteractionResult.SUCCESS;
    }
}
