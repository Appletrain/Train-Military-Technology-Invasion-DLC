package io.qihai.content.item;

import io.qihai.client.admin.AdminPanelAuthClient;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.network.AdminPanelOpenC2SPayload;
import io.wifi.starrailexpress.util.AdventureUsable;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * 管理面板 — 外观为讲台，但是独立物品，不占用原版讲台的物品映射。
 * <p>
 * 授权玩家：右键打开管理界面；潜行对准方块右键放置讲台（自带书与笔）。
 * 未授权玩家：物品栏上方提示无权限（绝不调用外部浏览器打开第三方网址）。
 */
public class AdminPanelItem extends Item implements AdventureUsable {

    public AdminPanelItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void notifyDenied(Player player) {
        if (player != null) {
            player.displayClientMessage(
                    Component.translatable("screen.qihai.admin_panel.status.denied")
                            .withStyle(ChatFormatting.RED),
                    true);
        }
    }

    public static boolean isAuthorized(Player player, Level level) {
        if (player == null) {
            return false;
        }
        if (level.isClientSide) {
            return AdminPanelAuthClient.isSelfAuthorized() || player.hasPermissions(4);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            return AdminPanelAccess.canUse(serverPlayer);
        }
        return false;
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!isAuthorized(player, level)) {
            if (level.isClientSide) {
                notifyDenied(player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player.isShiftKeyDown()) {
            return placeVanillaLectern(context);
        }
        if (level.isClientSide) {
            ClientPlayNetworking.send(new AdminPanelOpenC2SPayload());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(
            @NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isAuthorized(player, level)) {
            if (level.isClientSide) {
                notifyDenied(player);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (level.isClientSide) {
            ClientPlayNetworking.send(new AdminPanelOpenC2SPayload());
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static InteractionResult placeVanillaLectern(UseOnContext context) {
        InteractionResult placed = Items.LECTERN.useOn(context);
        Level level = context.getLevel();
        if (!placed.consumesAction() || level.isClientSide) {
            return placed;
        }
        BlockPos pos = new BlockPlaceContext(context).getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.LECTERN)) {
            LecternBlock.tryPlaceBook(
                    context.getPlayer(), level, pos, state, new ItemStack(Items.WRITABLE_BOOK));
        }
        return placed;
    }
}

