package io.qihai.role.falcon;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.content.item.TrainingGroundZone;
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
import net.minecraft.world.phys.AABB;
import org.agmas.noellesroles.init.ModEffects;

/**
 * AR猎鹰「雷暴」技能数据：蓄力 5 秒（蓄力期间自身缓慢 II）后，
 * 10 格内其他玩家（含安德森员工、猎鹰小队）定身 5 秒；
 * 定身期间自身无法攻击并继续获得缓慢 II。
 */
public class ArFalconThunderRoleData extends SimpleRoleData {

    public static final String CASTER_EFFECT_OWNER = "qihai:falcon_thunder";
    public static final String ROOT_EFFECT_OWNER = "qihai:falcon_thunder_root";
    public static final int CHARGE_TICKS = GameConstants.getInTicks(0, 5);
    public static final int ROOT_TICKS = GameConstants.getInTicks(0, 5);
    public static final double ROOT_RANGE = 10.0;

    /** 蓄力剩余 tick；0 表示未在蓄力 */
    private int chargeTicksLeft;
    /** 定身 / 自身限制剩余 tick */
    private int rootTicksLeft;

    public ArFalconThunderRoleData(RoleDataContext context) {
        super(context);
    }

    public boolean isBusy() {
        return chargeTicksLeft > 0 || rootTicksLeft > 0;
    }

    /** 蓄力或定身阶段的自身缓慢 II（供猎鹰减速免疫放行）。 */
    public static boolean hasSkillSlowPenalty(Player player) {
        ArFalconThunderRoleData data = RoleData.getNullable(ArFalconThunderRoleData.class, player);
        return data != null && data.isBusy();
    }

    /** @return true 若成功开始蓄力 */
    public boolean tryStartCharge() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            return false;
        }
        if (isBusy()) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.thunder.busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        chargeTicksLeft = CHARGE_TICKS;
        rootTicksLeft = 0;
        applyChargeSlowdown(serverPlayer, CHARGE_TICKS);
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.thunder.charging", CHARGE_TICKS / 20)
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
        if (!GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            if (isBusy()) {
                cancel(serverPlayer);
            }
            return;
        }

        if (chargeTicksLeft > 0) {
            tickCharge(serverPlayer);
            return;
        }
        if (rootTicksLeft > 0) {
            tickRootPhase(serverPlayer);
        }
    }

    private void tickCharge(ServerPlayer serverPlayer) {
        // 蓄力期间持续缓慢 II，防止被提前清除
        applyChargeSlowdown(serverPlayer, Math.max(chargeTicksLeft, 5));
        chargeTicksLeft--;
        if (chargeTicksLeft > 0 && chargeTicksLeft % 20 == 0) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.thunder.charge_progress",
                            (chargeTicksLeft + 19) / 20).withStyle(ChatFormatting.AQUA),
                    true);
        }
        if (chargeTicksLeft <= 0) {
            chargeTicksLeft = 0;
            releaseThunder(serverPlayer);
        }
    }

    private void releaseThunder(ServerPlayer serverPlayer) {
        rootTicksLeft = ROOT_TICKS;
        int rooted = applyRootToTargets(serverPlayer);
        applyCasterRestriction(serverPlayer, ROOT_TICKS);
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.thunder.released", rooted, ROOT_TICKS / 20)
                        .withStyle(ChatFormatting.GOLD),
                true);
        sync();
    }

    private void tickRootPhase(ServerPlayer serverPlayer) {
        // 每 tick 刷新自身限制，防止被提前清除
        applyCasterRestriction(serverPlayer, Math.max(rootTicksLeft, 5));
        rootTicksLeft--;
        if (rootTicksLeft <= 0) {
            rootTicksLeft = 0;
            EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, ModEffects.USED_BANED, CASTER_EFFECT_OWNER);
            EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, CASTER_EFFECT_OWNER);
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.thunder.ended")
                            .withStyle(ChatFormatting.GRAY),
                    true);
            sync();
        }
    }

    private int applyRootToTargets(ServerPlayer caster) {
        AABB box = caster.getBoundingBox().inflate(ROOT_RANGE);
        int count = 0;
        for (ServerPlayer other : caster.serverLevel().getEntitiesOfClass(ServerPlayer.class, box)) {
            if (other == caster) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            if (!TrainingGroundZone.canAffect(caster, other)) {
                continue;
            }
            if (other.distanceToSqr(caster) > ROOT_RANGE * ROOT_RANGE) {
                continue;
            }
            // 含安德森员工、猎鹰小队等其他存活玩家
            other.addEffect(new MobEffectInstance(
                    ModEffects.MOVE_BANED, ROOT_TICKS, 0, false, true, true));
            EffectOwnershipApi.claim(other, ModEffects.MOVE_BANED, ROOT_EFFECT_OWNER);
            other.displayClientMessage(
                    Component.translatable("message.qihai.thunder.rooted", ROOT_TICKS / 20)
                            .withStyle(ChatFormatting.RED),
                    true);
            count++;
        }
        return count;
    }

    /** 蓄力期间：缓慢 II（amplifier 1）。 */
    private static void applyChargeSlowdown(ServerPlayer caster, int ticks) {
        caster.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SLOWDOWN, ticks, 1, false, false, true));
        EffectOwnershipApi.claim(caster, MobEffects.MOVEMENT_SLOWDOWN, CASTER_EFFECT_OWNER);
    }

    private static void applyCasterRestriction(ServerPlayer caster, int ticks) {
        caster.addEffect(new MobEffectInstance(
                ModEffects.USED_BANED, ticks, 0, false, false, true));
        EffectOwnershipApi.claim(caster, ModEffects.USED_BANED, CASTER_EFFECT_OWNER);
        // 缓慢 II → amplifier 1
        applyChargeSlowdown(caster, ticks);
    }

    private void cancel(ServerPlayer serverPlayer) {
        chargeTicksLeft = 0;
        rootTicksLeft = 0;
        EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, ModEffects.USED_BANED, CASTER_EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, CASTER_EFFECT_OWNER);
        sync();
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, Provider registryLookup) {
        tag.putInt("charge", chargeTicksLeft);
        tag.putInt("root", rootTicksLeft);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, Provider registryLookup) {
        chargeTicksLeft = tag.getInt("charge");
        rootTicksLeft = tag.getInt("root");
    }

    @Override
    public void clear() {
        chargeTicksLeft = 0;
        rootTicksLeft = 0;
        if (player instanceof ServerPlayer serverPlayer) {
            EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, ModEffects.USED_BANED, CASTER_EFFECT_OWNER);
            EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, CASTER_EFFECT_OWNER);
        }
    }
}
