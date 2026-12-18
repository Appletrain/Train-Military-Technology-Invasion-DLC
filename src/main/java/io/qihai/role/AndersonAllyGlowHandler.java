package io.qihai.role;

import com.habitrain.core.api.EffectOwnershipApi;
import io.wifi.starrailexpress.contract.match.RoundTime;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 召唤猎鹰后发放一次一小时 {@link MobEffects#GLOWING}（无粒子、显示图标）。
 * 不使用实体发光标签，也不再每 tick / 进出服补发。
 */
public final class AndersonAllyGlowHandler {

    public static final String EFFECT_OWNER = "qihai:anderson_ally_glow";
    private static final int GLOW_DURATION_TICKS = RoundTime.ticks(0, 3600);

    /** 本局是否已发放过员工/猎鹰发光（供结束时清理）。 */
    private static boolean grantedThisRound;

    private AndersonAllyGlowHandler() {
    }

    public static void register() {
        // 发光清除见 {@link AndersonFactionStatusCleanup}
    }

    public static boolean wasActive() {
        return grantedThisRound;
    }

    public static void clearState() {
        grantedThisRound = false;
    }

    /** @deprecated 使用 {@link #clearState()} */
    @Deprecated
    public static void clear() {
        clearState();
    }

    /**
     * 召唤流程结束：员工召唤成功则给员工发一次一小时发光。
     * 猎鹰成员在入队时由 {@link #grantHourGlow(ServerPlayer)} 发放。
     */
    public static void onSummonCompleted(ServerLevel level, ServerPlayer summoner,
            boolean employeeSummoner, int assigned) {
        if (level == null || assigned < 0) {
            return;
        }
        if (employeeSummoner && PlayerParticipation.isActive(summoner)) {
            grantHourGlow(summoner);
        }
    }

    /** 已有发光效果则不重复发放。 */
    public static void grantHourGlow(ServerPlayer player) {
        if (player == null || !PlayerParticipation.isActive(player)) {
            return;
        }
        MobEffectInstance current = player.getEffect(MobEffects.GLOWING);
        if (current != null && current.getDuration() >= 20) {
            grantedThisRound = true;
            return;
        }
        player.addEffect(new MobEffectInstance(
                MobEffects.GLOWING, GLOW_DURATION_TICKS, 0, false, false, true));
        EffectOwnershipApi.claim(player, MobEffects.GLOWING, EFFECT_OWNER);
        grantedThisRound = true;
    }
}
