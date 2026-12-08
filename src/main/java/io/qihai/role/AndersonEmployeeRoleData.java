package io.qihai.role;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.content.item.PistolMagazineItem;
import io.qihai.network.AndersonSheriffScanGlowS2CPayload;
import io.qihai.register.QihaiItems;
import io.qihai.role.falcon.FalconRemoteLinkTracker;
import io.qihai.role.falcon.FalconSummonProgress;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 安德森员工数据：
 * <ul>
 *   <li>对准警长阵营存活玩家或其尸体（5 格，误差 0.5 格）直视 3 秒后获得 / 升级员工卡（最高 5 级；不要求蹲下或静止）</li>
 *   <li>扫描范围 5 格内的警长阵营尸体在员工视野中发青色光</li>
 *   <li>蹲下不动，对准未激活的潜伏伪装机器人直视，双方均不动 5 秒后激活该机器人</li>
 *   <li>每 10 秒在自身 5 格内扫描：警长阵营存活玩家 →「发现工卡携带者」并在员工视角发光 1 秒；可激活潜伏机器人 →「发现可激活设备」</li>
 *   <li>记录开局出生点；持 ≥4 级卡回到出生点 3 格内，引导 10 秒后从死者召唤猎鹰小队，并发放一把半自动手枪 QH3 型与两个手枪弹夹</li>
 * </ul>
 */
public class AndersonEmployeeRoleData extends SimpleRoleData {

    public static final int LOOK_TICKS_REQUIRED = GameConstants.getInTicks(0, 3);
    /** 识卡瞄准距离（格）。 */
    public static final double LOOK_RANGE = 5.0;
    /** 识卡距离误差（格）；有效距离 = {@link #LOOK_RANGE} + 本值。 */
    public static final double LOOK_RANGE_ERROR = 0.5;
    /** 识别 / 激活期间允许的位移阈值（格）；超过则重置进度。 */
    public static final double LOOK_MOVE_THRESHOLD = 0.15;

    /** 识卡有效最大距离（含误差）。 */
    public static double lookRangeEffective() {
        return LOOK_RANGE + LOOK_RANGE_ERROR;
    }

    public static final int ACTIVATE_TICKS_REQUIRED = GameConstants.getInTicks(0, 5);
    public static final double ACTIVATE_RANGE = 2.0;

    public static final int PROXIMITY_SCAN_INTERVAL = GameConstants.getInTicks(0, 10);
    public static final double PROXIMITY_SCAN_RANGE = 5.0;
    /** 扫描命中警长后，仅员工视角高亮持续 tick。 */
    public static final int SCAN_GLOW_TICKS = GameConstants.getInTicks(0, 1);

    private UUID lookingTargetId;
    private int lookTicks;
    @Nullable
    private Vec3 lookAnchorPos;
    /** 激活引导时目标机器人的锚点，用于检测「双方不动」。 */
    @Nullable
    private Vec3 activateTargetAnchorPos;
    private boolean activatingRobot;
    private int proximityScanCooldown;
    /** 本局已从此目标获得过员工卡的玩家 UUID（含尸体原主人）。 */
    private final Set<UUID> harvestedTargets = new HashSet<>();

    private boolean spawnCaptured;
    private double spawnX;
    private double spawnY;
    private double spawnZ;
    private boolean squadSummoned;

    private int summonChannelTicks;
    private double channelX;
    private double channelY;
    private double channelZ;

    public AndersonEmployeeRoleData(RoleDataContext context) {
        super(context);
    }

    /** 记录当前坐标为开局出生点（在 {@link io.wifi.starrailexpress.event.OnGameStarted} 时调用）。 */
    public void captureSpawnPoint() {
        this.spawnX = player.getX();
        this.spawnY = player.getY();
        this.spawnZ = player.getZ();
        this.spawnCaptured = true;
        AndersonEmployeeSpawnTracker.captureSpawn(spawnX, spawnY, spawnZ);
        if (player.level() instanceof ServerLevel level) {
            AndersonEmployeeCandleHandler.ensure(level, spawnX, spawnY, spawnZ);
        }
        sync();
    }

    public boolean hasSpawnPoint() {
        return spawnCaptured || AndersonEmployeeSpawnTracker.hasSpawnPoint();
    }

    public boolean isNearSpawn(double range) {
        if (AndersonEmployeeSpawnTracker.hasSpawnPoint()) {
            return AndersonEmployeeSpawnTracker.isNearSpawn(player.position(), range);
        }
        if (!spawnCaptured) {
            return false;
        }
        return player.position().distanceToSqr(new Vec3(spawnX, spawnY, spawnZ)) <= range * range;
    }

    public boolean isSquadSummoned() {
        return squadSummoned || AndersonEmployeeSpawnTracker.isSquadSummoned();
    }

    public void setSquadSummoned(boolean summoned) {
        this.squadSummoned = summoned;
        AndersonEmployeeSpawnTracker.setSquadSummoned(summoned);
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

    /** 距下次附近扫描剩余 tick（供 HUD / 逻辑读取）。 */
    public int getProximityScanCooldownTicks() {
        return proximityScanCooldown;
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, Provider registryLookup) {
        tag.putBoolean("SpawnCaptured", spawnCaptured);
        tag.putDouble("SpawnX", spawnX);
        tag.putDouble("SpawnY", spawnY);
        tag.putDouble("SpawnZ", spawnZ);
        tag.putBoolean("SquadSummoned", squadSummoned);
        tag.putInt("SummonChannelTicks", summonChannelTicks);
        tag.putInt("ProximityScanCooldown", proximityScanCooldown);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, Provider registryLookup) {
        spawnCaptured = tag.getBoolean("SpawnCaptured");
        spawnX = tag.getDouble("SpawnX");
        spawnY = tag.getDouble("SpawnY");
        spawnZ = tag.getDouble("SpawnZ");
        squadSummoned = tag.getBoolean("SquadSummoned");
        summonChannelTicks = tag.getInt("SummonChannelTicks");
        proximityScanCooldown = tag.getInt("ProximityScanCooldown");
    }

    @Override
    public void writeServerSnapshot(CompoundTag tag, Provider registryLookup) {
        writeToSyncNbt(tag, registryLookup);
        tag.putDouble("ChannelX", channelX);
        tag.putDouble("ChannelY", channelY);
        tag.putDouble("ChannelZ", channelZ);
        ListTag harvested = new ListTag();
        for (UUID id : harvestedTargets) {
            harvested.add(StringTag.valueOf(id.toString()));
        }
        tag.put("HarvestedTargets", harvested);
    }

    @Override
    public void readServerSnapshot(CompoundTag tag, Provider registryLookup) {
        readFromSyncNbt(tag, registryLookup);
        channelX = tag.getDouble("ChannelX");
        channelY = tag.getDouble("ChannelY");
        channelZ = tag.getDouble("ChannelZ");
        harvestedTargets.clear();
        if (tag.contains("HarvestedTargets", Tag.TAG_LIST)) {
            ListTag harvested = tag.getList("HarvestedTargets", Tag.TAG_STRING);
            for (int i = 0; i < harvested.size(); i++) {
                try {
                    harvestedTargets.add(UUID.fromString(harvested.getString(i)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        resetLook();
    }

    @Override
    public void clientTick() {
        // 与服务端一致：召唤引导中 / 非存活时不推进倒计时；平时本地递减，避免每 tick 同步。
        if (isSummonChanneling()) {
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            proximityScanCooldown = 0;
            return;
        }
        if (proximityScanCooldown > 0) {
            proximityScanCooldown--;
        }
    }

    @Override
    public void serverTick() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            if (isSummonChanneling()) {
                cancelSummonChannel(serverPlayer);
            }
            resetLook();
            if (proximityScanCooldown != 0) {
                proximityScanCooldown = 0;
                sync();
            }
            return;
        }

        if (!spawnCaptured) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverPlayer.level());
            if (game != null && game.isRunning()) {
                captureSpawnPoint();
            }
        }

        if (isSummonChanneling()) {
            tickSummonChannel(serverPlayer);
            return;
        }

        tickProximityScan(serverPlayer);
        if (tickRobotActivation(serverPlayer)) {
            return;
        }
        tickLookHarvest(serverPlayer);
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
        boolean firstWave = FalconSummonProgress.nextWave() <= 1;
        AndersonEmployeeSummonHandler.onChannelComplete(serverPlayer, true);
        setSquadSummoned(true);
        if (firstWave && !FalconSummonProgress.isPistolGranted()) {
            FalconSummonProgress.markPistolGranted();
            grantSemiAutoPistol(serverPlayer);
        }
    }

    private static void grantSemiAutoPistol(ServerPlayer serverPlayer) {
        giveOrDrop(serverPlayer, new ItemStack(QihaiItems.SEMI_AUTO_PISTOL_MK3));
        giveOrDrop(serverPlayer, PistolMagazineItem.createFull());
        giveOrDrop(serverPlayer, PistolMagazineItem.createFull());
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.anderson.summon.got_pistol")
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private void cancelSummonChannel(ServerPlayer serverPlayer) {
        summonChannelTicks = 0;
        FalconRemoteLinkTracker.clear();
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                serverPlayer, ModEffects.MOVE_BANED, AndersonEmployeeSummonHandler.CHANNEL_EFFECT_OWNER);
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.anderson.summon.channel_cancel")
                        .withStyle(ChatFormatting.RED),
                true);
        sync();
    }

    private void tickProximityScan(ServerPlayer serverPlayer) {
        if (proximityScanCooldown > 0) {
            proximityScanCooldown--;
            return;
        }
        proximityScanCooldown = PROXIMITY_SCAN_INTERVAL;
        sync();

        List<UUID> sheriffs = collectNearbySheriffs(serverPlayer);
        if (!sheriffs.isEmpty()) {
            AndersonSheriffScanGlowS2CPayload.sendTo(
                    serverPlayer,
                    serverPlayer.level().getGameTime() + SCAN_GLOW_TICKS,
                    sheriffs);
        }
        boolean deviceNearby = hasLurkingRobotNearby(serverPlayer);
        if (deviceNearby) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.anderson.activatable_device_nearby"), true);
        } else if (!sheriffs.isEmpty()) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.anderson.card_carrier_nearby"), true);
        }
    }

    private static List<UUID> collectNearbySheriffs(ServerPlayer viewer) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(viewer.level());
        if (game == null) {
            return List.of();
        }
        double rangeSqr = PROXIMITY_SCAN_RANGE * PROXIMITY_SCAN_RANGE;
        List<UUID> ids = new ArrayList<>();
        for (ServerPlayer other : viewer.serverLevel().players()) {
            if (other == viewer) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            if (viewer.distanceToSqr(other) > rangeSqr) {
                continue;
            }
            SRERole role = game.getRole(other);
            if (role != null && role.isVigilanteTeam()) {
                ids.add(other.getUUID());
            }
        }
        return ids;
    }

    /** 扫描范围内是否有存活的安德森潜伏伪装机器人（按真实身份判定，与当前伪装职业无关）。 */
    private static boolean hasLurkingRobotNearby(ServerPlayer viewer) {
        double rangeSqr = PROXIMITY_SCAN_RANGE * PROXIMITY_SCAN_RANGE;
        for (ServerPlayer other : viewer.serverLevel().players()) {
            if (other == viewer) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            if (viewer.distanceToSqr(other) > rangeSqr) {
                continue;
            }
            if (AndersonLurkingDisguiseTracker.isActivatable(other)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 蹲下直视 2 格内未激活的潜伏机器人，双方不动满 5 秒则激活。
     *
     * @return true 若本 tick 正在进行激活引导（跳过工卡识别）
     */
    private boolean tickRobotActivation(ServerPlayer serverPlayer) {
        ServerPlayer robot = findActivatableRobotLookTarget(serverPlayer);
        if (robot == null) {
            if (activatingRobot) {
                resetLook();
            }
            return false;
        }

        if (!serverPlayer.isShiftKeyDown()) {
            resetLook();
            return true;
        }

        UUID targetId = robot.getUUID();
        if (!targetId.equals(lookingTargetId) || lookAnchorPos == null || activateTargetAnchorPos == null
                || !activatingRobot) {
            lookingTargetId = targetId;
            lookTicks = 0;
            lookAnchorPos = serverPlayer.position();
            activateTargetAnchorPos = robot.position();
            activatingRobot = true;
        }

        if (serverPlayer.position().distanceTo(lookAnchorPos) > LOOK_MOVE_THRESHOLD
                || robot.position().distanceTo(activateTargetAnchorPos) > LOOK_MOVE_THRESHOLD) {
            resetLook();
            return true;
        }

        lookTicks++;
        if (lookTicks % 20 == 0 && lookTicks < ACTIVATE_TICKS_REQUIRED) {
            int seconds = lookTicks / 20;
            int need = ACTIVATE_TICKS_REQUIRED / 20;
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.anderson.device_activating", seconds, need), true);
            robot.displayClientMessage(
                    Component.translatable("message.qihai.anderson.device_activating.target", seconds, need),
                    true);
        }

        if (lookTicks >= ACTIVATE_TICKS_REQUIRED) {
            resetLook();
            AndersonLurkingDisguiseHandler.activateRobot(serverPlayer, robot);
        }
        return true;
    }

    @Nullable
    private static ServerPlayer findActivatableRobotLookTarget(ServerPlayer viewer) {
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(viewer, entity -> {
            if (!(entity instanceof ServerPlayer other) || other == viewer || !other.isAlive()) {
                return false;
            }
            return GameUtils.isPlayerAliveAndSurvival(other)
                    && AndersonLurkingDisguiseTracker.isActivatable(other);
        }, ACTIVATE_RANGE);

        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof ServerPlayer sp) {
            return sp;
        }
        return null;
    }

    private void tickLookHarvest(ServerPlayer serverPlayer) {
        Entity target = findSheriffLookTarget(serverPlayer);
        if (target == null) {
            resetLook();
            return;
        }

        UUID targetId = resolveTargetId(target);
        if (targetId == null) {
            resetLook();
            return;
        }

        if (harvestedTargets.contains(targetId)) {
            resetLook();
            return;
        }

        if (!targetId.equals(lookingTargetId)) {
            lookingTargetId = targetId;
            lookTicks = 0;
        }

        lookTicks++;
        if (lookTicks % 20 == 0 && lookTicks < LOOK_TICKS_REQUIRED) {
            int seconds = lookTicks / 20;
            int need = LOOK_TICKS_REQUIRED / 20;
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.employee_card.identifying", seconds, need), true);
        }

        if (lookTicks >= LOOK_TICKS_REQUIRED) {
            harvestedTargets.add(targetId);
            resetLook();
            grantOrUpgradeCard(serverPlayer);
        }
    }

    private void grantOrUpgradeCard(ServerPlayer serverPlayer) {
        EmployeeCardItem.grantOrUpgrade(serverPlayer);
    }

    private void resetLook() {
        lookingTargetId = null;
        lookTicks = 0;
        lookAnchorPos = null;
        activateTargetAnchorPos = null;
        activatingRobot = false;
    }

    @Nullable
    private static Entity findSheriffLookTarget(ServerPlayer viewer) {
        double range = lookRangeEffective();
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(viewer, entity -> {
            if (entity == viewer || !entity.isAlive()) {
                return false;
            }
            if (entity instanceof Player other) {
                return viewer.distanceTo(other) <= range
                        && GameUtils.isPlayerAliveAndSurvival(other)
                        && isSheriffRoleLiving(viewer, other);
            }
            if (entity instanceof PlayerBodyEntity body) {
                return viewer.distanceTo(body) <= range && isSheriffRoleBody(body);
            }
            return false;
        }, range);

        if (hit instanceof EntityHitResult entityHit) {
            return entityHit.getEntity();
        }
        return null;
    }

    private static boolean isSheriffRoleLiving(ServerPlayer viewer, Player target) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(viewer.level());
        SRERole role = game.getRole(target);
        return role != null && role.isVigilanteTeam();
    }

    private static boolean isSheriffRoleBody(PlayerBodyEntity body) {
        PlayerBodyEntityComponent bodyComp = PlayerBodyEntityComponent.KEY.get(body);
        if (bodyComp == null || bodyComp.playerRole == null) {
            return false;
        }
        SRERole role = TMMRoles.getRole(bodyComp.playerRole);
        return role != null && role.isVigilanteTeam();
    }

    @Nullable
    private static UUID resolveTargetId(Entity target) {
        if (target instanceof Player p) {
            return p.getUUID();
        }
        if (target instanceof PlayerBodyEntity body) {
            return body.getPlayerUuid();
        }
        return null;
    }
}
