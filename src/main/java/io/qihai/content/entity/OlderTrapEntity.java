package io.qihai.content.entity;

import io.qihai.role.oldertrapper.OlderTrapTriggerTracker;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 「更老的设陷者」地面陷阱。
 * <p>
 * 仅杀手阵营可见；所有者死亡后仍保留；对局结束（及开局）时清除全部陷阱。
 * 单个陷阱最多影响一人：范围内多人时只禁锢最近者，触发后销毁。
 * 非杀手踩中后按本局触发次数禁锢（第 1 次 5 秒、第 2 次 10 秒、第 3 次起 15 秒）。
 * 已触发禁锢的玩家若仍处在其他陷阱范围内，会连锁触发并累加次数。
 */
public class OlderTrapEntity extends Entity {

    private static final EntityDataAccessor<Optional<UUID>> OWNER_UUID =
            SynchedEntityData.defineId(OlderTrapEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    /** 踩中判定半径（格）：以陷阱中心点为圆心 1.5 格。 */
    public static final double TRIGGER_RADIUS = 1.5;

    @Nullable
    private Player ownerCache;
    private boolean triggered;

    public OlderTrapEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = true;
        this.setInvisible(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER_UUID, Optional.empty());
    }

    public void setOwner(@Nullable Player owner) {
        if (owner == null) {
            this.entityData.set(OWNER_UUID, Optional.empty());
            this.ownerCache = null;
            return;
        }
        this.entityData.set(OWNER_UUID, Optional.of(owner.getUUID()));
        this.ownerCache = owner;
    }

    public Optional<UUID> getOwnerUuid() {
        return this.entityData.get(OWNER_UUID);
    }

    @Nullable
    public Player getOwner() {
        if (ownerCache != null && ownerCache.isAlive()) {
            return ownerCache;
        }
        Optional<UUID> id = getOwnerUuid();
        if (id.isPresent()) {
            ownerCache = level().getPlayerByUUID(id.get());
            return ownerCache;
        }
        return null;
    }

    /** 杀手阵营（含偏狼中立）可见；非杀手不可见。 */
    public boolean isVisibleTo(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level());
        return game != null && game.isKillerTeam(player);
    }

    @Override
    public boolean isInvisibleTo(Player player) {
        return !isVisibleTo(player);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() || triggered) {
            return;
        }
        // 所有者死亡 / 换身份后陷阱仍保留，仅触发时销毁
        try {
            checkTrigger();
        } catch (java.util.ConcurrentModificationException ignored) {
            // 实体列表并发修改时跳过本帧
        }
    }

    private void checkTrigger() {
        // 单个陷阱最多影响一人：范围内取水平距离最近者
        Player nearest = null;
        double nearestDistSq = Double.MAX_VALUE;
        Vec3 center = position();
        for (Player p : level().getEntitiesOfClass(Player.class, triggerBox(),
                player -> canTrigger(player) && isInTriggerRange(player))) {
            double dx = p.getX() - center.x;
            double dz = p.getZ() - center.z;
            double distSq = dx * dx + dz * dz;
            if (distSq < nearestDistSq) {
                nearestDistSq = distSq;
                nearest = p;
            }
        }
        if (nearest == null) {
            return;
        }
        trigger(List.of(nearest));
    }

    /** 粗筛盒：略大于半径，精确判定见 {@link #isInTriggerRange}。 */
    private AABB triggerBox() {
        Vec3 pos = position();
        double r = TRIGGER_RADIUS + 0.35;
        return new AABB(
                pos.x - r, pos.y - 0.5, pos.z - r,
                pos.x + r, pos.y + 1.5, pos.z + r);
    }

    /** 玩家是否在本陷阱触发范围内：水平距离中心 ≤ 1.5 格。 */
    public boolean isInTriggerRange(Player player) {
        if (player == null) {
            return false;
        }
        Vec3 center = position();
        double dx = player.getX() - center.x;
        double dz = player.getZ() - center.z;
        return dx * dx + dz * dz <= TRIGGER_RADIUS * TRIGGER_RADIUS;
    }

    private boolean canTrigger(Player player) {
        if (!PlayerParticipation.isActive(player)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level());
        if (game == null || game.isKillerTeam(player)) {
            return false;
        }
        Optional<UUID> ownerUuid = getOwnerUuid();
        if (ownerUuid.isPresent() && player.getUUID().equals(ownerUuid.get())) {
            return false;
        }
        return !org.agmas.noellesroles.game.roles.killer.manipulator.InControlCCA
                .bounceBackIfControlled(player);
    }

    private void trigger(List<Player> victims) {
        if (!(level() instanceof ServerLevel serverLevel) || triggered) {
            return;
        }
        if (victims == null || victims.isEmpty()) {
            return;
        }
        // 单个陷阱最多影响一人
        Player victim = victims.getFirst();
        triggered = true;
        // 全图可闻：对维度内每位玩家在本地播放，不受距离衰减
        for (ServerPlayer listener : serverLevel.players()) {
            listener.playNotifySound(SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 0.55f);
        }

        int duration = OlderTrapTriggerTracker.recordAndGetDurationTicks(victim.getUUID());
        int count = OlderTrapTriggerTracker.getCount(victim.getUUID());
        rootPlayer(victim, duration, count);

        Player owner = getOwner();
        if (owner instanceof ServerPlayer serverOwner) {
            serverOwner.displayClientMessage(Component.translatable(
                            "message.qihai.older_trapper.root_notify", 1)
                    .withStyle(ChatFormatting.GREEN), true);
        }

        // 先记下受害者，再销毁自身，再连锁其他范围内的陷阱
        discard();
        chainTriggerOverlappingTraps(serverLevel, List.of(victim));
    }

    /**
     * 已踩中的玩家若仍处在其他未触发陷阱范围内，立即连锁触发并累加次数。
     */
    private static void chainTriggerOverlappingTraps(ServerLevel level, List<Player> victims) {
        if (victims == null || victims.isEmpty()) {
            return;
        }
        List<OlderTrapEntity> pending = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof OlderTrapEntity trap && !trap.triggered && trap.isAlive()) {
                pending.add(trap);
            }
        }
        for (OlderTrapEntity trap : pending) {
            if (trap.triggered || !trap.isAlive()) {
                continue;
            }
            // 单个陷阱最多一人：连锁时只取范围内最近的一位
            Player nearest = null;
            double nearestDistSq = Double.MAX_VALUE;
            Vec3 center = trap.position();
            for (Player victim : victims) {
                if (!trap.isInTriggerRange(victim) || !trap.canTrigger(victim)) {
                    continue;
                }
                double dx = victim.getX() - center.x;
                double dz = victim.getZ() - center.z;
                double distSq = dx * dx + dz * dz;
                if (distSq < nearestDistSq) {
                    nearestDistSq = distSq;
                    nearest = victim;
                }
            }
            if (nearest != null) {
                trap.trigger(List.of(nearest));
            }
        }
    }

    private void rootPlayer(Player victim, int durationTicks, int triggerCount) {
        victim.stopRiding();
        // 用更长时长覆盖：连锁触发时次数增加、控制时间应刷新
        victim.addEffect(new MobEffectInstance(
                ModEffects.MOVE_BANED, durationTicks, 0, false, false, true));
        victim.addEffect(new MobEffectInstance(
                ModEffects.TURN_BANED, durationTicks, 0, false, false, true));
        victim.addEffect(new MobEffectInstance(
                ModEffects.USED_BANED, durationTicks, 0, false, false, true));
        victim.addEffect(new MobEffectInstance(
                ModEffects.INVENTORY_BANED, durationTicks, 0, false, false, true));
        if (victim instanceof ServerPlayer sp) {
            int seconds = Math.max(1, durationTicks / 20);
            sp.displayClientMessage(Component.translatable(
                            "message.qihai.older_trapper.rooted", triggerCount, seconds)
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.entityData.set(OWNER_UUID, Optional.of(tag.getUUID("Owner")));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        getOwnerUuid().ifPresent(uuid -> tag.putUUID("Owner", uuid));
    }

    public void bindOwner(ServerPlayer owner) {
        setOwner(owner);
    }

    /** 清除该维度内全部陷阱实体（对局结束 / 开局清理）。 */
    public static void clearAllInLevel(ServerLevel level) {
        if (level == null) {
            return;
        }
        List<OlderTrapEntity> pending = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof OlderTrapEntity trap && trap.isAlive()) {
                pending.add(trap);
            }
        }
        for (OlderTrapEntity trap : pending) {
            trap.discard();
        }
    }
}
