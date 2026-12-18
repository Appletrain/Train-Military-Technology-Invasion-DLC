package io.qihai.role;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.role.falcon.FalconRemoteLinkTracker;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 已激活潜伏伪装机器人：
 * <ul>
 *   <li>右键员工尸体：打开其背包，只能取出物品</li>
 *   <li>持员工卡在员工出生点 3 格内引导 10 秒：召唤猎鹰小队</li>
 * </ul>
 */
public class AndersonLurkingDisguiseRobotRoleData extends SimpleRoleData {

    private boolean squadSummoned;
    private int summonChannelTicks;
    private double channelX;
    private double channelY;
    private double channelZ;

    public AndersonLurkingDisguiseRobotRoleData(RoleDataContext context) {
        super(context);
    }

    public boolean isSquadSummoned() {
        return squadSummoned || AndersonEmployeeSpawnTracker.isSquadSummoned();
    }

    public boolean isSummonChanneling() {
        return summonChannelTicks > 0;
    }

    public void beginSummonChannel(int ticks) {
        this.summonChannelTicks = ticks;
        this.channelX = player.getX();
        this.channelY = player.getY();
        this.channelZ = player.getZ();
        sync();
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, Provider registryLookup) {
        tag.putBoolean("SquadSummoned", squadSummoned);
        tag.putInt("SummonChannelTicks", summonChannelTicks);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, Provider registryLookup) {
        squadSummoned = tag.getBoolean("SquadSummoned");
        summonChannelTicks = tag.getInt("SummonChannelTicks");
    }

    @Override
    public void writeServerSnapshot(CompoundTag tag, Provider registryLookup) {
        writeToSyncNbt(tag, registryLookup);
        tag.putDouble("ChannelX", channelX);
        tag.putDouble("ChannelY", channelY);
        tag.putDouble("ChannelZ", channelZ);
    }

    @Override
    public void readServerSnapshot(CompoundTag tag, Provider registryLookup) {
        readFromSyncNbt(tag, registryLookup);
        channelX = tag.getDouble("ChannelX");
        channelY = tag.getDouble("ChannelY");
        channelZ = tag.getDouble("ChannelZ");
    }

    @Override
    public void serverTick() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!PlayerParticipation.isActive(serverPlayer)) {
            if (isSummonChanneling()) {
                cancelSummonChannel(serverPlayer);
            }
            return;
        }
        if (!AndersonLurkingDisguiseTracker.isActivated(serverPlayer)) {
            return;
        }

        if (isSummonChanneling()) {
            tickSummonChannel(serverPlayer);
        }
    }

    private void tickSummonChannel(ServerPlayer serverPlayer) {
        serverPlayer.teleportTo(channelX, channelY, channelZ);
        serverPlayer.setDeltaMovement(Vec3.ZERO);
        serverPlayer.hurtMarked = true;

        summonChannelTicks--;
        if (summonChannelTicks % 20 == 0 && summonChannelTicks > 0) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.anderson.summon.channel_progress",
                            summonChannelTicks / 20).withStyle(ChatFormatting.AQUA),
                    true);
        }

        if (summonChannelTicks <= 0) {
            summonChannelTicks = 0;
            completeSummon(serverPlayer);
            sync();
        }
    }

    private void completeSummon(ServerPlayer serverPlayer) {
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                serverPlayer, ModEffects.MOVE_BANED, AndersonEmployeeSummonHandler.CHANNEL_EFFECT_OWNER);
        AndersonEmployeeSummonHandler.onChannelComplete(serverPlayer, false);
        squadSummoned = true;
        AndersonEmployeeSpawnTracker.setSquadSummoned(true);
    }

    private void cancelSummonChannel(ServerPlayer serverPlayer) {
        summonChannelTicks = 0;
        FalconRemoteLinkTracker.clear();
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                serverPlayer, ModEffects.MOVE_BANED, AndersonEmployeeSummonHandler.CHANNEL_EFFECT_OWNER);
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.anderson.summon.channel_cancel_no_refund")
                        .withStyle(ChatFormatting.RED),
                true);
        sync();
    }

}
