package io.qihai.role.falcon;

import com.habitrain.core.api.EffectOwnershipApi;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * AR猎鹰「突击」技能数据「猎鹰协议」：20 秒内透视 25 格玩家、速度 I、换弹加快 5 秒。
 */
public class ArFalconAssaultRoleData extends SimpleRoleData {

    public static final String EFFECT_OWNER = "qihai:falcon_assault";
    public static final int SKILL_DURATION_TICKS = GameConstants.getInTicks(0, 20);
    public static final double SEE_RANGE = 25.0;
    /** 换弹时间减少 5 秒 */
    public static final int RELOAD_SPEEDUP_TICKS = GameConstants.getInTicks(0, 5);

    private long skillEndGameTime;

    public ArFalconAssaultRoleData(RoleDataContext context) {
        super(context);
    }

    public static boolean isSkillActive(Player player) {
        ArFalconAssaultRoleData data = RoleData.getNullable(ArFalconAssaultRoleData.class, player);
        return data != null && data.isSkillActive();
    }

    public boolean isSkillActive() {
        if (skillEndGameTime <= 0 || player.level() == null) {
            return false;
        }
        return player.level().getGameTime() < skillEndGameTime;
    }

    /** @return true 若成功开启 */
    public boolean tryActivate() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            return false;
        }
        if (isSkillActive()) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.assault.already_active")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        skillEndGameTime = serverPlayer.level().getGameTime() + SKILL_DURATION_TICKS;
        applySpeed(serverPlayer);
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.assault.activated", SKILL_DURATION_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        sync();
        return true;
    }

    @Override
    public void serverTick() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!isSkillActive()) {
            if (skillEndGameTime > 0) {
                endSkill(serverPlayer, true);
            }
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            endSkill(serverPlayer, false);
            return;
        }
        applySpeed(serverPlayer);
    }

    private static void applySpeed(ServerPlayer player) {
        // 速度 I → amplifier 0；短时刷新以覆盖技能窗口
        player.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SPEED, 40, 0, false, false, true));
        EffectOwnershipApi.claim(player, MobEffects.MOVEMENT_SPEED, EFFECT_OWNER);
    }

    private void endSkill(ServerPlayer serverPlayer, boolean announce) {
        skillEndGameTime = 0;
        EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SPEED, EFFECT_OWNER);
        if (announce) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.assault.ended")
                            .withStyle(ChatFormatting.GRAY),
                    true);
        }
        sync();
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, Provider registryLookup) {
        tag.putLong("skillEnd", skillEndGameTime);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, Provider registryLookup) {
        skillEndGameTime = tag.getLong("skillEnd");
    }

    @Override
    public void clear() {
        skillEndGameTime = 0;
        if (player instanceof ServerPlayer serverPlayer) {
            EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SPEED, EFFECT_OWNER);
        }
    }
}
