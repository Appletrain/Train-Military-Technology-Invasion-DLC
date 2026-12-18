package io.qihai.content.item;

import io.wifi.starrailexpress.api.role.RoleRuntime;
import io.wifi.starrailexpress.content.block.SmallDoorBlock;
import io.wifi.starrailexpress.content.block_entity.SmallDoorBlockEntity;
import io.wifi.starrailexpress.content.item.api.SREItemProperties.DoorCustomOpenItem;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.util.AdventureUsable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 希望撬棍 — 普通撬门；无远距缓慢/黑暗等特殊效果。冷却 5 秒。
 */
public class HopeCrowbarItem extends Item implements AdventureUsable, DoorCustomOpenItem {

    public static final int COOLDOWN_TICKS = 5 * 20;

    public HopeCrowbarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level world = context.getLevel();
        BlockPos lowerPos = context.getClickedPos();
        BlockEntity entity = world.getBlockEntity(lowerPos);
        if (!(entity instanceof SmallDoorBlockEntity)) {
            lowerPos = lowerPos.below();
            entity = world.getBlockEntity(lowerPos);
            if (!(entity instanceof SmallDoorBlockEntity)) {
                return InteractionResult.PASS;
            }
        }
        BlockState state = world.getBlockState(lowerPos);
        Player player = context.getPlayer();
        if (!(entity instanceof SmallDoorBlockEntity door) || door.isBlasted() || player == null) {
            return InteractionResult.PASS;
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResult.FAIL;
        }

        world.playSound(null, context.getClickedPos(), TMMSounds.ITEM_CROWBAR_PRY, SoundSource.BLOCKS, 2.5f, 1f);
        player.swing(InteractionHand.MAIN_HAND, true);

        if (!player.isCreative()) {
            if (RoleRuntime.replay() != null) {
                RoleRuntime.replay().recordItemUse(player.getUUID(), BuiltInRegistries.ITEM.getKey(this));
            }
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }
        if (state.getBlock() instanceof SmallDoorBlock sb) {
            if (!sb.isOpen(state)) {
                sb.open(state, world, door, context.getClickedPos());
            }
        }
        door.blast();
        if (!world.isClientSide && RoleRuntime.replay() != null) {
            RoleRuntime.replay().recordDoorPry(player.getUUID(), context.getClickedPos());
        }
        return InteractionResult.SUCCESS;
    }
}
