package io.qihai.role.lasthope;

import com.habitrain.core.api.role.v3.SkillTargetGuardApi;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TargetSelectionFilter;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowPlayerControlled;
import io.wifi.starrailexpress.event.AllowPlayerDevoured;
import io.wifi.starrailexpress.event.AllowPlayerMarked;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 「最后的希望」技能交互规则（通过上游 {@link TargetSelectionFilter} 与 {@link SkillTargetGuardApi} 服务端权威拦截，零反射代理、零脆弱 UI Mixin）。
 * 客户端头像/准星过滤见 {@link io.qihai.client.LastHopeSkillImmunityClient}。
 */
public final class LastHopeSkillImmunityHandler {

    private LastHopeSkillImmunityHandler() {
    }

    public static void register() {
        AllowPlayerMarked.EVENT.register((marker, target) -> !isAliveLastHope(target));
        AllowPlayerDevoured.EVENT.register((devourer, target) -> !isAliveLastHope(target));
        AllowPlayerControlled.EVENT.register((controller, target) -> !isAliveLastHope(target));
        TargetSelectionFilter.registerServerTargetBlocker(LastHopeSkillImmunityHandler::shouldBlockSkillTarget);
        TargetSelectionFilter.registerProtectedRolePredicate(LastHopeSkillImmunityHandler::isLastHopeRoleId);
        if (FabricLoader.getInstance().isModLoaded("habitrain_core")) {
            CoreTargetGuardBridge.registerServer();
        }
    }

    private static final class CoreTargetGuardBridge {
        private static void registerServer() {
            SkillTargetGuardApi.registerServerGuard(LastHopeSkillImmunityHandler::shouldBlockSkillTarget);
        }
    }

    public static boolean isAliveLastHope(@Nullable Player player) {
        if (player == null || QihaiRoles.LAST_HOPE == null) {
            return false;
        }
        if (!PlayerParticipation.isActive(player)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.isRole(player, QihaiRoles.LAST_HOPE);
    }

    public static boolean isAliveLastHope(@Nullable Player levelContext, @Nullable UUID uuid) {
        if (uuid == null) {
            return false;
        }
        if (levelContext != null && levelContext.level() instanceof ServerLevel level) {
            ServerPlayer target = level.getServer().getPlayerList().getPlayer(uuid);
            return isAliveLastHope(target);
        }
        return isAliveLastHopeUuid(levelContext != null ? levelContext.level() : null, uuid);
    }

    /** 按 UUID + 世界判定（服务端）。 */
    public static boolean isAliveLastHopeUuid(@Nullable Level level, @Nullable UUID uuid) {
        if (uuid == null || QihaiRoles.LAST_HOPE == null) {
            return false;
        }
        if (level instanceof ServerLevel serverLevel) {
            ServerPlayer target = serverLevel.getServer().getPlayerList().getPlayer(uuid);
            return isAliveLastHope(target);
        }
        if (level != null) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game != null && game.isRole(uuid, QihaiRoles.LAST_HOPE)) {
                Player p = level.getPlayerByUUID(uuid);
                return p == null || PlayerParticipation.isActive(p);
            }
        }
        return false;
    }

    /** 服务端技能点选：目标为存活「最后的希望」则应拦截。 */
    public static boolean shouldBlockSkillTarget(@Nullable Player actor, @Nullable UUID targetUuid) {
        return targetUuid != null && isAliveLastHope(actor, targetUuid);
    }

    public static boolean isLastHopeRoleId(@Nullable ResourceLocation id) {
        return id != null && QihaiRoles.LAST_HOPE_ID != null && QihaiRoles.LAST_HOPE_ID.equals(id);
    }

    public static boolean isLastHopeRole(@Nullable SRERole role) {
        return role != null && isLastHopeRoleId(role.identifier());
    }
}
