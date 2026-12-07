package io.qihai.role.lasthope;

import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import io.wifi.starrailexpress.index.TMMSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;

/**
 * 最后的希望 — 中立阵营。
 * <p>
 * 击杀特效复用亡命徒时刻同款粒子与音效。
 */
public class LastHopeRole extends NormalRole {

    public LastHopeRole(ResourceLocation id) {
        super(
                id,
                new Color(0xF6, 0x00, 0xE6).getRGB(),
                false,
                false,
                MoodType.FAKE,
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,
                true
        );
        // 自然刷新：概率 0、数量 -1；实际登场仍主要由「最后的希望？」修饰符驱动
        this.setDefaultMax(-1)
                .setDefaultEnableChance(0)
                .setCanSeeCoin(true)
                .setNeutrals(true)
                .setCanSeeTeammateKillerRole(false)
                .setCanUseInstinctAndNightVision(false)
                .setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.DEFAULT)
                .setCanBeRandomedByOtherRoles(false)
                .setCanSetSpawnInfoInConfig(true)
                // 关灯不施加失明/黑暗；RoleData 亦持续清除这两项
                .setCanIgnoreBlackout(true)
                // 免疫地图「黑暗致死」
                .setDarknessImmune(true)
                // 水下图发放激流三叉戟时需可击杀
                .setCanKillWithTrident(true)
                .setRoleData(LastHopeRoleData::new);
    }

    @Override
    public void onKill(Player victim, boolean spawnBody, @Nullable Player killer,
            ResourceLocation deathReason) {
        super.onKill(victim, spawnBody, killer, deathReason);
        if (killer == null || victim == null) {
            return;
        }
        CrosshairaddonsCompat.onAttack(victim);
        if (killer.level() instanceof ServerLevel serverLevel) {
            playLooseEndKillEffects(victim, killer, serverLevel);
        }
    }

    /** 与 {@code LooseEndRole} 亡命徒击杀特效一致。 */
    private static void playLooseEndKillEffects(Player victim, Player killer, ServerLevel serverLevel) {
        Vec3 victimPos = victim.position();
        Vec3 killerPos = killer.position();

        for (int i = 0; i < 20; i++) {
            double angle = (Math.PI * 2 * i) / 20;
            double offsetX = Math.cos(angle) * 1.5;
            double offsetZ = Math.sin(angle) * 1.5;
            serverLevel.sendParticles(
                    ParticleTypes.CRIMSON_SPORE,
                    killerPos.x + offsetX, killerPos.y + 1.5, killerPos.z + offsetZ,
                    1, 0.1, 0.1, 0.1, 0.0);
        }

        serverLevel.sendParticles(
                ParticleTypes.CRIT,
                victimPos.x, victimPos.y + 1, victimPos.z,
                15, 0.5, 0.5, 0.5, 0.3);
        serverLevel.sendParticles(
                ParticleTypes.SOUL_FIRE_FLAME,
                victimPos.x, victimPos.y + 0.5, victimPos.z,
                15, 0.4, 0.6, 0.4, 0.05);
        serverLevel.sendParticles(
                ParticleTypes.LARGE_SMOKE,
                victimPos.x, victimPos.y + 0.8, victimPos.z,
                10, 0.3, 0.4, 0.3, 0.02);

        serverLevel.playSound(null, victimPos.x, victimPos.y, victimPos.z,
                TMMSounds.ITEM_KNIFE_STAB, SoundSource.PLAYERS, 1.5f, 0.8f);
        serverLevel.playSound(null, victimPos.x, victimPos.y, victimPos.z,
                SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.0f, 1.2f);
        serverLevel.playSound(null, victimPos.x, victimPos.y, victimPos.z,
                SoundEvents.GHAST_SCREAM, SoundSource.PLAYERS, 0.6f, 0.7f);
    }
}
