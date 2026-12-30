package io.qihai.role.lasthope;

import com.habitrain.core.api.role.v3.definition.RoleCompatibilityProfile;
import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.index.TMMSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 最后的希望 — 中立阵营。
 * <p>
 * 击杀特效复用亡命徒时刻同款粒子与音效。
 * 登场套装不可丢弃（{@link #onDropItem}）。
 * 本人死亡后不保留尸体（{@link LastHopeBodyCleanup} / {@link #onDeathWithBody}）。
 */
public class LastHopeRole extends NormalRole {

    public static final int COLOR = 0xFFF600E6;

    /** 固定角色皮；非空时引擎会按亡命徒同款规则隐藏个人化妆品（含 pifu-mod）。 */
    public static final ResourceLocation SKIN =
            ResourceLocation.fromNamespaceAndPath("qihai", "textures/entity/last_hope/last_hope.png");

    public LastHopeRole(ResourceLocation id) {
        super(
                id,
                COLOR,
                false,
                false,
                MoodType.FAKE,
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,
                true
        );
        // 自然刷新关闭：maxSpawn=0（注意不可写 -1，上游 getRoundMaxCount 遇 -1 会直接短路返回 -1 并回落默认上限 1）；
        // 实际登场仍主要由「最后的希望？」修饰符驱动
        this.setDefaultMax(0)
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
                .setRoleData(LastHopeRoleData::new);
        addFlag(RoleCompatibilityProfile.SELF_SELECT_DISABLED_FLAG);
    }

    /**
     * Habitrain applyCommonProfiles 可能在 roleFactory 之后把 canBeRandomed 盖回 true；
     * 赌徒 / 失忆患者等池走 {@link SRERole#canBeRandomed()}，此处硬锁 false。
     */
    @Override
    public boolean canBeRandomed() {
        return false;
    }

    @Override
    public boolean canBeRandomedDefination() {
        return false;
    }

    @Override
    public SRERole setCanBeRandomedByOtherRoles(boolean flag) {
        this.canBeRandomed = false;
        return this;
    }

    /**
     * 固定角色皮：触发 {@code HatEquipmentApi#isConcealedByFixedSkin} /
     * lottery {@code DisguiseIdentityBridge} 的 HIDDEN_ANONYMOUS，从而隐藏 pifu 等个人挂件。
     */
    @Override
    public ResourceLocation getNormalSkin(Player player, boolean isSlim) {
        return SKIN;
    }

    /** 登场刀 / 枪 / 撬棍 / 喷气背包及标记过的鞘翅、烟花、金靴不可丢弃。 */
    @Override
    public InteractionResult onDropItem(Player player, ItemStack item) {
        if (LastHopeKit.isLocked(item)) {
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onDeathWithBody(Player victim, boolean spawnBody, @Nullable Player killer,
            ResourceLocation deathReason, PlayerBodyEntity playerBodyEntity) {
        if (playerBodyEntity != null && !playerBodyEntity.isRemoved()) {
            playerBodyEntity.discard();
        }
        if (victim instanceof ServerPlayer serverVictim) {
            LastHopeBodyCleanup.clearIfLastHope(serverVictim);
        }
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
