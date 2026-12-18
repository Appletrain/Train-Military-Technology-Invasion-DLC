package io.qihai.role;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.role.RoleRuntime;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 在安德森员工开局出生点（复活点）放置一根点燃的白色蜡烛展示实体。
 * 仅安德森员工与已激活的潜伏伪装机器人可见；客户端据此做隔墙透视。
 */
public final class AndersonEmployeeCandleHandler {

    public static final String CANDLE_TAG = "qihai_anderson_employee_candle";

    @Nullable
    private static ResourceKey<Level> activeDimension;
    @Nullable
    private static UUID candleUuid;
    private static boolean hasCandlePos;
    private static double candleX;
    private static double candleY;
    private static double candleZ;

    private AndersonEmployeeCandleHandler() {
    }

    public static void register() {
        OnGameEnd.EVENT.register((level, game) -> destroy());
        EntityTrackingEvents.START_TRACKING.register(AndersonEmployeeCandleHandler::onStartTracking);
    }

    /** 出生点写入后调用：蜡烛跟到该坐标，重复调用同一点不会重复生成。 */
    public static void ensure(ServerLevel level, double x, double y, double z) {
        Entity existing = candleUuid != null ? level.getEntity(candleUuid) : null;
        if (existing != null && !existing.isRemoved()
                && level.dimension().equals(activeDimension)
                && nearly(existing.getX(), x)
                && nearly(existing.getY(), y)
                && nearly(existing.getZ(), z)) {
            return;
        }
        destroy();
        Display.BlockDisplay display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        BlockState candle = Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true);
        display.setBlockState(candle);
        display.setPos(x, y, z);
        display.setCustomName(Component.literal(CANDLE_TAG));
        display.setCustomNameVisible(false);
        display.addTag(CANDLE_TAG);
        display.setInvulnerable(true);
        level.addFreshEntity(display);
        activeDimension = level.dimension();
        candleUuid = display.getUUID();
        hasCandlePos = true;
        candleX = x;
        candleY = y;
        candleZ = z;
        QihaiMod.LOGGER.info("Anderson employee candle spawned at {},{},{}", x, y, z);
    }

    public static void destroy() {
        ServerLevel level = resolveLevel();
        if (level != null) {
            if (candleUuid != null) {
                removeEntity(level.getEntity(candleUuid));
            }
            List<Entity> tagged = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (entity.getTags().contains(CANDLE_TAG)) {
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
        candleUuid = null;
        hasCandlePos = false;
        candleX = candleY = candleZ = 0.0;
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

    private static boolean isCandle(Entity entity) {
        if (entity == null) {
            return false;
        }
        if (entity.getTags().contains(CANDLE_TAG)) {
            return true;
        }
        return candleUuid != null && candleUuid.equals(entity.getUUID());
    }

    /** 机器人激活后补发蜡烛：此前若已在范围内，客户端曾被要求移除。 */
    public static void refreshTracking() {
        ServerLevel level = resolveLevel();
        if (level == null || !hasCandlePos || candleUuid == null) {
            return;
        }
        Entity existing = level.getEntity(candleUuid);
        if (existing == null || existing.isRemoved()) {
            return;
        }
        double x = candleX;
        double y = candleY;
        double z = candleZ;
        destroy();
        ensure(level, x, y, z);
    }

    public static boolean isCandleMarker(Entity entity) {
        if (!(entity instanceof Display.BlockDisplay display)) {
            return false;
        }
        Component name = display.getCustomName();
        return name != null && CANDLE_TAG.equals(name.getString());
    }

    /** 非员工、非已激活潜伏机器人不得追踪/看见此蜡烛。 */
    public static boolean shouldHideFrom(Entity entity, ServerPlayer player) {
        return isCandle(entity) && !canSee(player);
    }

    private static boolean canSee(ServerPlayer player) {
        return isEmployee(player) || AndersonLurkingDisguiseTracker.isActivated(player);
    }

    private static boolean isEmployee(ServerPlayer player) {
        if (QihaiRoles.ANDERSON_EMPLOYEE == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.isRole(player, QihaiRoles.ANDERSON_EMPLOYEE);
    }

    private static void onStartTracking(Entity tracked, ServerPlayer player) {
        if (!isCandle(tracked)) {
            return;
        }
        if (!canSee(player)) {
            player.connection.send(new ClientboundRemoveEntitiesPacket(tracked.getId()));
        }
    }

    private static boolean nearly(double a, double b) {
        return Math.abs(a - b) < 0.01;
    }
}
