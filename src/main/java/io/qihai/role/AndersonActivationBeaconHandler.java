package io.qihai.role;

import com.mojang.math.Transformation;
import io.qihai.QihaiMod;
import io.wifi.starrailexpress.api.role.RoleRuntime;
import io.wifi.starrailexpress.cca.AreasWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 场上存在潜伏伪装机器人时：在随机出生点上方第 2 格生成 1/5 大小铁块展示实体
 * （原为 1/10，现增大一倍）。仅可激活的潜伏机器人能看见；右键可自主激活，激活后消失。
 */
public final class AndersonActivationBeaconHandler {

    public static final String BEACON_TAG = "qihai_anderson_activation_beacon";

    /** 原 0.1（1/10 方块），增大一倍。 */
    private static final float DISPLAY_SCALE = 0.2f;
    private static final float INTERACTION_SIZE = 0.8f;

    @Nullable
    private static ResourceKey<Level> activeDimension;
    @Nullable
    private static UUID displayUuid;
    @Nullable
    private static UUID interactionUuid;

    private AndersonActivationBeaconHandler() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(AndersonActivationBeaconHandler::onGameStarted);
        OnGameEnd.EVENT.register((level, game) -> destroy());
        UseEntityCallback.EVENT.register(AndersonActivationBeaconHandler::onUseEntity);
        EntityTrackingEvents.START_TRACKING.register(AndersonActivationBeaconHandler::onStartTracking);
    }

    private static void onGameStarted(ServerLevel level) {
        destroy();
        if (!AndersonLurkingDisguiseTracker.hasActivatableRobot()) {
            return;
        }
        Vec3 base = pickRandomSpawn(level);
        if (base == null) {
            QihaiMod.LOGGER.warn("No spawn point found for Anderson activation beacon");
            return;
        }
        spawnAt(level, base.x, base.y + 2.0, base.z);
        QihaiMod.LOGGER.info(
                "Anderson activation beacon spawned at {},{},{}",
                base.x, base.y + 2.0, base.z);
    }

    private static Vec3 pickRandomSpawn(ServerLevel level) {
        AreasWorldComponent areas = AreasWorldComponent.KEY.get(level);
        if (areas == null) {
            return null;
        }
        List<Vec3> candidates = new ArrayList<>();
        if (areas.getRoomPositions() != null) {
            for (Vec3 roomPos : areas.getRoomPositions().values()) {
                if (roomPos != null) {
                    candidates.add(roomPos);
                }
            }
        }
        if (candidates.isEmpty() && areas.getSpawnPos() != null && areas.getSpawnPos().pos != null) {
            candidates.add(areas.getSpawnPos().pos);
        }
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.get(level.getRandom().nextInt(candidates.size()));
    }

    private static void spawnAt(ServerLevel level, double x, double y, double z) {
        Display.BlockDisplay display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        display.setBlockState(Blocks.IRON_BLOCK.defaultBlockState());
        // BlockDisplay 从角点渲染；偏移半个缩放尺寸使中心落在坐标上
        float half = DISPLAY_SCALE / 2.0f;
        display.setPos(x, y, z);
        display.setTransformation(new Transformation(
                new Vector3f(-half, 0, -half),
                new Quaternionf(),
                new Vector3f(DISPLAY_SCALE, DISPLAY_SCALE, DISPLAY_SCALE),
                new Quaternionf()));
        display.setCustomName(Component.literal(BEACON_TAG));
        display.setCustomNameVisible(false);
        display.addTag(BEACON_TAG);
        display.setInvulnerable(true);
        level.addFreshEntity(display);

        Interaction interaction = new Interaction(EntityType.INTERACTION, level);
        interaction.setPos(x, y + INTERACTION_SIZE / 2.0, z);
        interaction.setWidth(INTERACTION_SIZE);
        interaction.setHeight(INTERACTION_SIZE);
        interaction.setResponse(true);
        interaction.setBoundingBox(new AABB(
                x - INTERACTION_SIZE / 2.0, y, z - INTERACTION_SIZE / 2.0,
                x + INTERACTION_SIZE / 2.0, y + INTERACTION_SIZE, z + INTERACTION_SIZE / 2.0));
        interaction.setCustomName(Component.literal(BEACON_TAG));
        interaction.setCustomNameVisible(false);
        interaction.addTag(BEACON_TAG);
        interaction.setInvulnerable(true);
        level.addFreshEntity(interaction);

        activeDimension = level.dimension();
        displayUuid = display.getUUID();
        interactionUuid = interaction.getUUID();
    }

    public static void destroy() {
        ServerLevel level = resolveLevel();
        if (level != null) {
            if (displayUuid != null) {
                removeEntity(level.getEntity(displayUuid));
            }
            if (interactionUuid != null) {
                removeEntity(level.getEntity(interactionUuid));
            }
            List<Entity> tagged = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (entity.getTags().contains(BEACON_TAG)) {
                    tagged.add(entity);
                }
            }
            for (Entity entity : tagged) {
                removeEntity(entity);
            }
        }
        clearRefs();
    }

    public static void clearRefs() {
        activeDimension = null;
        displayUuid = null;
        interactionUuid = null;
    }

    @Nullable
    private static ServerLevel resolveLevel() {
        MinecraftServer server = RoleRuntime.server();
        if (server == null || activeDimension == null) {
            return null;
        }
        return server.getLevel(activeDimension);
    }

    private static void removeEntity(Entity entity) {
        if (entity == null || entity.isRemoved()) {
            return;
        }
        int id = entity.getId();
        entity.discard();
        if (entity.level() instanceof ServerLevel level) {
            ClientboundRemoveEntitiesPacket packet = new ClientboundRemoveEntitiesPacket(id);
            for (ServerPlayer player : level.players()) {
                player.connection.send(packet);
            }
        }
    }

    public static boolean isBeaconEntity(Entity entity) {
        if (entity == null) {
            return false;
        }
        if (entity.getTags().contains(BEACON_TAG)) {
            return true;
        }
        UUID id = entity.getUUID();
        return (displayUuid != null && displayUuid.equals(id))
                || (interactionUuid != null && interactionUuid.equals(id));
    }

    /** 客户端识别用：自定义名与 BEACON_TAG 一致（标签未必同步到客户端）。 */
    public static boolean isBeaconMarker(Entity entity) {
        if (entity == null) {
            return false;
        }
        Component name = entity.getCustomName();
        return name != null && BEACON_TAG.equals(name.getString());
    }

    /** 非可激活潜伏机器人不得追踪/看见此信标（配合 broadcastToPlayer mixin）。 */
    public static boolean shouldHideFrom(Entity entity, ServerPlayer player) {
        return isBeaconEntity(entity) && !AndersonLurkingDisguiseTracker.isActivatable(player);
    }

    private static void onStartTracking(Entity tracked, ServerPlayer player) {
        if (!isBeaconEntity(tracked)) {
            return;
        }
        // 兜底：仅未激活的潜伏机器人可见（主路径见 broadcastToPlayer mixin）
        if (!AndersonLurkingDisguiseTracker.isActivatable(player)) {
            player.connection.send(new ClientboundRemoveEntitiesPacket(tracked.getId()));
        }
    }

    private static InteractionResult onUseEntity(
            net.minecraft.world.entity.player.Player player,
            net.minecraft.world.level.Level world,
            InteractionHand hand,
            Entity entity,
            net.minecraft.world.phys.EntityHitResult hitResult) {
        if (world.isClientSide || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!isBeaconEntity(entity)) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer sp) || !PlayerParticipation.isActive(sp)) {
            return InteractionResult.FAIL;
        }
        if (!AndersonLurkingDisguiseTracker.isActivatable(sp)) {
            return InteractionResult.FAIL;
        }
        if (AndersonLurkingDisguiseHandler.selfActivate(sp)) {
            return InteractionResult.SUCCESS;
        }
        sp.displayClientMessage(
                Component.translatable("message.qihai.anderson.beacon_activate_fail")
                        .withStyle(ChatFormatting.RED),
                true);
        return InteractionResult.FAIL;
    }
}
