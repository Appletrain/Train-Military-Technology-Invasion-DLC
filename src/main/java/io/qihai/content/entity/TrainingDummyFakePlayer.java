package io.qihai.content.entity;

import com.mojang.authlib.GameProfile;
import io.qihai.QihaiMod;
import io.qihai.content.admin.TrainingDummyTracker;
import io.qihai.content.item.TrackMoveBinding;
import io.qihai.content.item.TrackMoveItem;
import io.qihai.content.item.TrainingGroundRespawn;
import io.qihai.content.item.TrainingGroundZone;
import io.wifi.starrailexpress.cca.ParticipationComponent;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ClientInformation;
import io.wifi.starrailexpress.api.registry.RoleActionContext;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * Carpet 同款训练人偶：作为真正的 {@link ServerPlayer} 进玩家列表，客户端按玩家渲染。
 */
public class TrainingDummyFakePlayer extends ServerPlayer
        implements io.wifi.starrailexpress.contract.role.TransientDummyMarker {

    private Runnable fixStartingPosition = () -> {};

    @Override public void prepareSpawn() {
        fixStartingPosition.run();
    }

    /** 锁定后拦截 /tp、免疫击退与击杀；解锁后可被传送、击退与击杀。 */
    private boolean tpLocked = true;
    /** 生成落点等内部传送临时放行。 */
    private boolean bypassTpLock;
    /** 左键连点：间隔 tick；0 表示未开启。 */
    private int leftClickIntervalTicks;
    private long leftClickNextGameTime;
    /** 右键连点：间隔 tick；0 表示未开启。 */
    private int rightClickIntervalTicks;
    private long rightClickNextGameTime;

    public TrainingDummyFakePlayer(MinecraftServer server, ServerLevel level, GameProfile profile,
                                   ClientInformation clientInformation) {
        super(server, level, profile, clientInformation);
    }

    public boolean isTpLocked() {
        return tpLocked;
    }

    public void setTpLocked(boolean locked) {
        this.tpLocked = locked;
        if (locked) {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    private boolean shouldBlockTeleport() {
        return tpLocked && !bypassTpLock;
    }

    /** 轨道移动：锁定状态下仍可沿轨传送。 */
    public void trackMoveTeleport(double x, double y, double z, float yRot) {
        bypassTpLock = true;
        try {
            teleportTo(serverLevel(), x, y, z, yRot, getXRot());
        } finally {
            bypassTpLock = false;
        }
    }

    @Override
    public void teleportTo(double x, double y, double z) {
        if (shouldBlockTeleport()) {
            return;
        }
        super.teleportTo(x, y, z);
    }

    @Override
    public void teleportRelative(double dx, double dy, double dz) {
        if (shouldBlockTeleport()) {
            return;
        }
        super.teleportRelative(dx, dy, dz);
    }

    @Override
    public boolean teleportTo(ServerLevel level, double x, double y, double z,
                              Set<RelativeMovement> relatives, float yRot, float xRot) {
        if (shouldBlockTeleport()) {
            return false;
        }
        return super.teleportTo(level, x, y, z, relatives, yRot, xRot);
    }

    @Override
    public void teleportTo(ServerLevel level, double x, double y, double z, float yRot, float xRot) {
        if (shouldBlockTeleport()) {
            return;
        }
        super.teleportTo(level, x, y, z, yRot, xRot);
    }

    /** GameProfile 名字最大长度（与原版 ByteBufCodecs.GAME_PROFILE 16 字符上限对齐）。 */
    private static final int MAX_PROFILE_NAME_LEN = 16;

    /**
     * 在操作者附近生成训练人偶；名字固定为 {@code training dummy} + 生成序号。
     *
     * @return 展示名；失败时返回 {@code null}
     */
    @Nullable
    public static String spawnAt(ServerPlayer actor) {
        if (actor == null || actor.server == null) {
            return null;
        }
        if (TrainingDummyTracker.count() >= TrainingDummyEntity.MAX_ACTIVE_DUMMIES) {
            return null;
        }
        MinecraftServer server = actor.server;
        String displayName = TrainingDummyTracker.peekNextSpawnName();
        String name = profileNameFor(server, displayName);
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        TrainingDummySkin.markProfile(profile);
        ServerLevel level = actor.serverLevel();
        float yaw = actor.getYRot();
        double rad = Math.toRadians(yaw);
        Vec3 pos = new Vec3(
                actor.getX() - Math.sin(rad) * 1.5D,
                actor.getY(),
                actor.getZ() + Math.cos(rad) * 1.5D);

        TrainingDummyFakePlayer dummy = new TrainingDummyFakePlayer(
                server, level, profile, ClientInformation.createDefault());
        dummy.fixStartingPosition = () -> dummy.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        DummyClientConnection dummyConnection = new DummyClientConnection(PacketFlow.CLIENTBOUND);
        try {
            RoleActionContext.spawnTransientDummy(actor, dummy, dummyConnection);
            DummyPlayPacketListener.installAfterJoin(dummy);
            dummy.bypassTpLock = true;
            try {
                dummy.teleportTo(level, pos.x, pos.y, pos.z, yaw, 0.0F);
            } finally {
                dummy.bypassTpLock = false;
            }
            dummy.setHealth(dummy.getMaxHealth());
            dummy.unsetRemoved();
            if (dummy.getAttribute(Attributes.STEP_HEIGHT) != null) {
                dummy.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(0.6D);
            }
            dummy.setGameMode(GameType.SURVIVAL);
            dummy.getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 127);
            ParticipationComponent.KEY.get(level).setParticipating(dummy.getUUID(), false);
        } catch (Exception e) {
            QihaiMod.LOGGER.error("Failed to spawn training dummy player '{}'", displayName, e);
            try {
                if (server.getPlayerList().getPlayer(dummy.getUUID()) != null) {
                    server.getPlayerList().remove(dummy);
                } else {
                    dummy.discard();
                }
            } catch (Exception cleanup) {
                QihaiMod.LOGGER.warn("Failed to clean up dummy '{}'", displayName, cleanup);
            } finally {
                dummyConnection.closeChannel();
            }
            return null;
        }
        String committed = TrainingDummyTracker.commitSpawnName();
        TrainingDummyTracker.put(dummy.getUUID(), committed);
        TrainingDummyTracker.syncAuthorized(server);
        return committed;
    }

    /** GameProfile 名：优先用展示名；超长时用 {@code tdummy} + 末尾数字以适配 16 字符上限。 */
    private static String profileNameFor(MinecraftServer server, String displayName) {
        if (displayName.length() <= MAX_PROFILE_NAME_LEN && !isNameTaken(server, displayName)) {
            return displayName;
        }
        int digitsStart = displayName.length();
        while (digitsStart > 0 && Character.isDigit(displayName.charAt(digitsStart - 1))) {
            digitsStart--;
        }
        String suffix = digitsStart < displayName.length() ? displayName.substring(digitsStart) : "";
        String compact = ("tdummy" + suffix);
        if (compact.length() > MAX_PROFILE_NAME_LEN) {
            compact = compact.substring(0, MAX_PROFILE_NAME_LEN);
        }
        if (!isNameTaken(server, compact)) {
            return compact;
        }
        return uniqueProfileName(server, compact);
    }

    private static String uniqueProfileName(MinecraftServer server, String desired) {
        String trimmed = desired.length() > MAX_PROFILE_NAME_LEN
                ? desired.substring(0, MAX_PROFILE_NAME_LEN)
                : desired;
        if (!isNameTaken(server, trimmed)) {
            return trimmed;
        }
        for (int idx = 2; idx <= 999; idx++) {
            String suffix = "_" + idx;
            int maxBase = Math.max(1, MAX_PROFILE_NAME_LEN - suffix.length());
            String base = trimmed.length() > maxBase ? trimmed.substring(0, maxBase) : trimmed;
            String candidate = base + suffix;
            if (!isNameTaken(server, candidate)) {
                return candidate;
            }
        }
        return "Dummy_" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static boolean isNameTaken(MinecraftServer server, String candidate) {
        return server.getPlayerList().getPlayerByName(candidate) != null
                || TrainingDummyTracker.hasName(candidate);
    }

    public void removeDummy() {
        Connection rawConnection = this.connection != null
                ? this.connection.connection
                : null;
        TrackMoveBinding.clearDummy(getUUID());
        TrainingGroundRespawn.clear(getUUID());
        stopAllClickRepeats();
        UUID id = getUUID();
        MinecraftServer server = serverLevel().getServer();
        TrainingDummyTracker.remove(id);
        ParticipationComponent.KEY.get(serverLevel()).setParticipating(id, true);
        try {
            if (server != null) {
                server.getPlayerList().remove(this);
                TrainingDummyTracker.syncAuthorized(server);
            } else {
                discard();
            }
        } finally {
            if (rawConnection instanceof DummyClientConnection dummyConn) {
                dummyConn.closeChannel();
            }
        }
    }

    /** 切换快捷栏选中格；假人无真实客户端，需由调用方主动广播主手装备。 */
    public void selectHotbarSlot(int slot) {
        getInventory().selected = Mth.clamp(slot, 0, TrainingDummyEntity.HOTBAR_SIZE - 1);
    }

    /** @param intervalSeconds 间隔秒数，至少 1；开启后立即点一次再按间隔重复。 */
    public void startLeftClickRepeat(int intervalSeconds) {
        leftClickIntervalTicks = Math.max(1, intervalSeconds) * 20;
        leftClickNextGameTime = level().getGameTime();
    }

    public void stopLeftClickRepeat() {
        leftClickIntervalTicks = 0;
        leftClickNextGameTime = 0L;
    }

    public boolean isLeftClickRepeating() {
        return leftClickIntervalTicks > 0;
    }

    public void startRightClickRepeat(int intervalSeconds) {
        rightClickIntervalTicks = Math.max(1, intervalSeconds) * 20;
        rightClickNextGameTime = level().getGameTime();
    }

    public void stopRightClickRepeat() {
        rightClickIntervalTicks = 0;
        rightClickNextGameTime = 0L;
    }

    public boolean isRightClickRepeating() {
        return rightClickIntervalTicks > 0;
    }

    public void stopAllClickRepeats() {
        stopLeftClickRepeat();
        stopRightClickRepeat();
    }

    @Override
    public void tick() {
        super.tick();
        if (tpLocked) {
            setDeltaMovement(Vec3.ZERO);
        }
        if (!level().isClientSide) {
            long now = level().getGameTime();
            if (leftClickIntervalTicks > 0 && now >= leftClickNextGameTime) {
                TrainingDummyClickActions.leftClick(this);
                leftClickNextGameTime = now + leftClickIntervalTicks;
            }
            if (rightClickIntervalTicks > 0 && now >= rightClickNextGameTime) {
                TrainingDummyClickActions.rightClick(this);
                rightClickNextGameTime = now + rightClickIntervalTicks;
            }
        }
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (tpLocked) {
            return;
        }
        super.knockback(strength, x, z);
    }

    @Override
    public boolean isPushable() {
        return !tpLocked && super.isPushable();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return tpLocked || super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (tpLocked) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void kill() {
        if (tpLocked) {
            return;
        }
        super.kill();
    }

    @Override
    public void die(DamageSource source) {
        if (tpLocked) {
            setHealth(getMaxHealth());
            return;
        }
        if (TrainingGroundZone.isInsideSimulatedGame(this)) {
            stopAllClickRepeats();
            setHealth(getMaxHealth());
            setGameMode(GameType.SPECTATOR);
            TrainingGroundRespawn.scheduleDummy(this);
            return;
        }
        super.die(source);
        removeDummy();
    }

    /** 手持轨道移动时禁止把物品塞进假人 / 打开创造物品栏。 */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof TrackMoveItem) {
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.interact(player, hand);
    }
}
