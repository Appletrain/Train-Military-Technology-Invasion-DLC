package io.qihai.role.lasthope;

import com.habitrain.core.api.EffectOwnershipApi;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.agmas.noellesroles.init.ModEffects;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 最后的希望 — 角色数据。
 * <p>
 * 免疫除登场已发放以外的药水效果（含失明、黑暗；允许喷气背包漂浮与登场发光）。
 */
public class LastHopeRoleData extends SimpleRoleData {

    public static final String GLOW_EFFECT_OWNER = "qihai:last_hope_glow";
    /** 登场发光时长：与救赎时刻同为 150 秒。 */
    public static final int GLOW_DURATION_TICKS = LastHopeRedemptionHandler.DURATION_TICKS;

    /** 复活时发放、允许保留的效果。 */
    private static final Set<Holder<MobEffect>> ALLOWED_EFFECTS = Set.of(
            MobEffects.WEAVING,
            MobEffects.MOVEMENT_SPEED,
            MobEffects.DOLPHINS_GRACE,
            MobEffects.WATER_BREATHING,
            MobEffects.LEVITATION,
            MobEffects.GLOWING,
            ModEffects.INFINITE_STAMINA
    );

    public LastHopeRoleData(RoleDataContext context) {
        super(context);
    }

    /** 复活后发放一次 150 秒发光。 */
    public void startGlowPulse() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        serverPlayer.addEffect(new MobEffectInstance(
                MobEffects.GLOWING, GLOW_DURATION_TICKS, 0, false, false, true));
        EffectOwnershipApi.claim(serverPlayer, MobEffects.GLOWING, GLOW_EFFECT_OWNER);
    }

    /** 停止发光（死亡、回溯、获胜时调用）。 */
    public void stopGlowPulse() {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.setGlowingTag(false);
            EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.GLOWING, GLOW_EFFECT_OWNER);
        }
    }

    @Override
    public void serverTick() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (PlayerParticipation.isActive(serverPlayer)) {
            stripDisallowedEffects(serverPlayer);
        } else {
            stopGlowPulse();
        }
    }

    /** 清除除登场发放以外的药水效果；必清失明与黑暗；保留喷气背包漂浮与发光。 */
    private static void stripDisallowedEffects(ServerPlayer serverPlayer) {
        if (serverPlayer.hasEffect(MobEffects.BLINDNESS)) {
            serverPlayer.removeEffect(MobEffects.BLINDNESS);
        }
        if (serverPlayer.hasEffect(MobEffects.DARKNESS)) {
            serverPlayer.removeEffect(MobEffects.DARKNESS);
        }
        List<Holder<MobEffect>> toRemove = new ArrayList<>();
        for (MobEffectInstance instance : serverPlayer.getActiveEffects()) {
            Holder<MobEffect> effect = instance.getEffect();
            if (!ALLOWED_EFFECTS.contains(effect)) {
                toRemove.add(effect);
            }
        }
        for (Holder<MobEffect> effect : toRemove) {
            serverPlayer.removeEffect(effect);
        }
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, Provider registryLookup) {
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, Provider registryLookup) {
    }

    @Override
    public void clear() {
        stopGlowPulse();
    }
}
