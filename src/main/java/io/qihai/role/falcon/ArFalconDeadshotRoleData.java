package io.qihai.role.falcon;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.content.item.MechanicalRifleReloadHandler;
import io.qihai.content.item.SemiAutoRifleItem;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * AR猎鹰「死射」：开启后 15 秒内缓慢 I；射手步枪仅 1 发且命中即击杀；
 * 打出该发后枪膛清空，需重新装弹；静止 1 秒后隐身。
 * 未打出则结束时清除该发。冷却 120 秒。
 */
public class ArFalconDeadshotRoleData extends SimpleRoleData {

    public static final String EFFECT_OWNER = "qihai:falcon_deadshot";
    /** 技能持续时间 15 秒 */
    public static final int SKILL_DURATION_TICKS = GameConstants.getInTicks(0, 15);
    /** 技能期间仅此一发 */
    public static final int SKILL_SHOTS = 1;
    /** 进入隐身所需静止时间 1 秒 */
    public static final int STEALTH_ENTER_TICKS = GameConstants.getInTicks(0, 1);
    public static final double MOVE_THRESHOLD_SQR = 0.0004;

    /** 技能结束的游戏时间（≤0 表示未激活） */
    private long skillEndGameTime;
    /** 必杀弹是否已打出（打出后允许换弹，且不再补回必杀弹） */
    private boolean executeRoundSpent;
    private int stillTicks;
    @Nullable
    private Vec3 lastPos;

    public ArFalconDeadshotRoleData(RoleDataContext context) {
        super(context);
    }

    public static boolean isSkillActive(Player player) {
        ArFalconDeadshotRoleData data = RoleData.getNullable(ArFalconDeadshotRoleData.class, player);
        return data != null && data.isSkillActive();
    }

    public boolean isSkillActive() {
        if (skillEndGameTime <= 0 || player.level() == null) {
            return false;
        }
        return player.level().getGameTime() < skillEndGameTime;
    }

    /** 技能进行中且必杀弹尚未打出。 */
    public static boolean hasExecuteRoundReady(Player player) {
        ArFalconDeadshotRoleData data = RoleData.getNullable(ArFalconDeadshotRoleData.class, player);
        return data != null && data.isSkillActive() && !data.executeRoundSpent;
    }

    /** 技能进行中且必杀弹尚未打出时禁止换弹。 */
    public static boolean blocksReload(Player player) {
        return hasExecuteRoundReady(player);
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
                    Component.translatable("message.qihai.deadshot.already_active")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        skillEndGameTime = serverPlayer.level().getGameTime() + SKILL_DURATION_TICKS;
        executeRoundSpent = false;
        stillTicks = 0;
        lastPos = serverPlayer.position();
        MechanicalRifleReloadHandler.cancel(serverPlayer, false);
        grantExecuteRound(serverPlayer);
        applySkillSlow(serverPlayer);
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.deadshot.activated", SKILL_DURATION_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        sync();
        return true;
    }

    /** 打出必杀弹后：清空弹药，之后需重新装弹。 */
    public static void onExecuteShotFired(Player player) {
        ArFalconDeadshotRoleData data = RoleData.getNullable(ArFalconDeadshotRoleData.class, player);
        if (data == null || !data.isSkillActive() || data.executeRoundSpent) {
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        data.executeRoundSpent = true;
        clearExecuteRound(serverPlayer);
        data.breakStealth();
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.deadshot.need_reload")
                        .withStyle(ChatFormatting.YELLOW),
                true);
        data.sync();
    }

    /** 射击 / 移动 / 使用物品时打断隐身，需重新静止 1 秒。 */
    public void breakStealth() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!isSkillActive()) {
            return;
        }
        stillTicks = 0;
        lastPos = serverPlayer.position();
        EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.INVISIBILITY, EFFECT_OWNER);
    }

    public static void breakStealthIfActive(Player player) {
        ArFalconDeadshotRoleData data = RoleData.getNullable(ArFalconDeadshotRoleData.class, player);
        if (data != null) {
            data.breakStealth();
        }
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
        // 必杀弹未打出时钳制为 1 发；已打出则保持空膛，不补弹
        if (!executeRoundSpent) {
            clampExecuteRound(serverPlayer);
        }
        applySkillSlow(serverPlayer);
        tickStealth(serverPlayer);
    }

    /** 技能期间缓慢 I（amplifier 0）；每 tick 刷新以防被免疫逻辑清掉。 */
    private void applySkillSlow(ServerPlayer serverPlayer) {
        int remaining = (int) Math.max(1, skillEndGameTime - serverPlayer.level().getGameTime());
        serverPlayer.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SLOWDOWN, remaining, 0, false, true, true));
        EffectOwnershipApi.claim(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, EFFECT_OWNER);
    }

    private void tickStealth(ServerPlayer serverPlayer) {
        Vec3 pos = serverPlayer.position();
        Vec3 motion = serverPlayer.getDeltaMovement();
        double horizSpeedSqr = motion.x * motion.x + motion.z * motion.z;
        boolean moved = lastPos != null && pos.distanceToSqr(lastPos) > MOVE_THRESHOLD_SQR;
        if (moved || horizSpeedSqr > MOVE_THRESHOLD_SQR) {
            breakStealth();
            lastPos = pos;
            return;
        }
        lastPos = pos;
        stillTicks++;
        if (stillTicks >= STEALTH_ENTER_TICKS) {
            serverPlayer.addEffect(new MobEffectInstance(
                    MobEffects.INVISIBILITY, 10, 0, false, false, true));
            EffectOwnershipApi.claim(serverPlayer, MobEffects.INVISIBILITY, EFFECT_OWNER);
        }
    }

    private void endSkill(ServerPlayer serverPlayer, boolean announce) {
        skillEndGameTime = 0;
        stillTicks = 0;
        lastPos = null;
        EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.INVISIBILITY, EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, EFFECT_OWNER);
        // 无论是否打出，结束时确保空膛（未打出的必杀弹也清除）
        clearExecuteRound(serverPlayer);
        executeRoundSpent = false;
        if (announce) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.deadshot.ended")
                            .withStyle(ChatFormatting.GRAY),
                    true);
        }
        sync();
    }

    /** 开启：背包内射手步枪改为恰好 1 发。 */
    private static void grantExecuteRound(ServerPlayer player) {
        forEachSemiAuto(player, stack ->
                stack.setDamageValue(Math.max(0, stack.getMaxDamage() - SKILL_SHOTS)));
    }

    /** 技能中弹药不得超过 1 发；已打出的 0 发不补回。 */
    private static void clampExecuteRound(ServerPlayer player) {
        forEachSemiAuto(player, stack -> {
            int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
            if (remaining > SKILL_SHOTS) {
                stack.setDamageValue(Math.max(0, stack.getMaxDamage() - SKILL_SHOTS));
            }
        });
    }

    /** 清空射手步枪弹药。 */
    private static void clearExecuteRound(ServerPlayer player) {
        forEachSemiAuto(player, stack -> stack.setDamageValue(stack.getMaxDamage()));
    }

    private static void forEachSemiAuto(ServerPlayer player, java.util.function.Consumer<ItemStack> action) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (SemiAutoRifleItem.isSemiAutoRifle(stack) && !SemiAutoRifleItem.isQh2(stack)) {
                action.accept(stack);
            }
        }
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, Provider registryLookup) {
        tag.putLong("skillEnd", skillEndGameTime);
        tag.putBoolean("executeSpent", executeRoundSpent);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, Provider registryLookup) {
        skillEndGameTime = tag.getLong("skillEnd");
        executeRoundSpent = tag.getBoolean("executeSpent");
    }

    @Override
    public void clear() {
        if (player instanceof ServerPlayer serverPlayer) {
            EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.INVISIBILITY, EFFECT_OWNER);
            EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, EFFECT_OWNER);
            if (skillEndGameTime > 0) {
                clearExecuteRound(serverPlayer);
            }
        }
        skillEndGameTime = 0;
        executeRoundSpent = false;
        stillTicks = 0;
        lastPos = null;
    }
}
