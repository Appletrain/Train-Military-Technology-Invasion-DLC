package io.qihai.content.admin;

import io.qihai.modifier.LastHopeQuestionExclusiveHandler;
import io.qihai.network.AdminPanelHistorySyncS2CPayload;
import io.qihai.network.AdminPanelPrebookSyncS2CPayload;
import io.qihai.network.AdminPanelRoleSyncS2CPayload;
import io.qihai.role.lasthope.LastHopeRoleChangeGuard;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理面板「撤销上一步 / 再次应用」：按操作者 UUID 记录最近一次可撤销行动与最近一次前向操作。
 */
public final class AdminPanelActionHistory {

    public enum Kind {
        CHANGE_ROLE,
        GIVE_MODIFIER,
        PREBOOK_SET,
        PREBOOK_CLEAR
    }

    /**
     * @param previousId 变更前的职业/预定 id（可空）；修饰符时表示变更前是否已拥有（用 "1"/"0"）
     * @param appliedId  应用的职业/修饰符/预定 id；清除预定则为空
     * @param modifier   是否为修饰符相关操作
     */
    public record Action(
            Kind kind,
            String playerName,
            @Nullable String previousId,
            @Nullable String appliedId,
            boolean modifier
    ) {
    }

    private static final Map<UUID, Action> LAST_UNDOABLE = new ConcurrentHashMap<>();
    private static final Map<UUID, Action> LAST_FORWARD = new ConcurrentHashMap<>();

    private AdminPanelActionHistory() {
    }

    public static void clear(UUID actorId) {
        LAST_UNDOABLE.remove(actorId);
        LAST_FORWARD.remove(actorId);
    }

    public static void clearAll() {
        LAST_UNDOABLE.clear();
        LAST_FORWARD.clear();
    }

    public static boolean canUndo(UUID actorId) {
        return LAST_UNDOABLE.containsKey(actorId);
    }

    public static boolean canReapply(UUID actorId) {
        return LAST_FORWARD.containsKey(actorId);
    }

    public static void record(ServerPlayer actor, Action action) {
        LAST_UNDOABLE.put(actor.getUUID(), action);
        LAST_FORWARD.put(actor.getUUID(), action);
        AdminPanelHistorySyncS2CPayload.sendTo(actor);
    }

    public static void undo(ServerPlayer actor) {
        if (!AdminPanelAccess.canUse(actor)) {
            return;
        }
        Action action = LAST_UNDOABLE.remove(actor.getUUID());
        if (action == null) {
            AdminPanelHistorySyncS2CPayload.sendTo(actor);
            return;
        }
        boolean ok = switch (action.kind()) {
            case CHANGE_ROLE -> undoChangeRole(actor, action);
            case GIVE_MODIFIER -> undoGiveModifier(actor, action);
            case PREBOOK_SET, PREBOOK_CLEAR -> undoPrebook(actor, action);
        };
        if (!ok) {
            // 撤销失败时放回，避免误丢历史
            LAST_UNDOABLE.put(actor.getUUID(), action);
            actor.sendSystemMessage(Component.translatable("screen.qihai.admin_panel.history.undo_fail"));
        } else {
            actor.sendSystemMessage(Component.translatable("screen.qihai.admin_panel.history.undone"));
            AdminPanelAuditLog.log(actor.server, actor, "screen.qihai.admin_panel.audit.undo",
                    describeAction(action));
        }
        AdminPanelHistorySyncS2CPayload.sendTo(actor);
    }

    public static void reapply(ServerPlayer actor) {
        if (!AdminPanelAccess.canUse(actor)) {
            return;
        }
        Action action = LAST_FORWARD.get(actor.getUUID());
        if (action == null) {
            AdminPanelHistorySyncS2CPayload.sendTo(actor);
            return;
        }
        boolean ok = switch (action.kind()) {
            case CHANGE_ROLE -> forwardChangeRole(actor, action.playerName(), action.appliedId(), true);
            case GIVE_MODIFIER -> forwardGiveModifier(actor, action.playerName(), action.appliedId(), true);
            case PREBOOK_SET -> forwardPrebookSet(actor, action.playerName(), action.appliedId(), action.modifier(), true);
            case PREBOOK_CLEAR -> forwardPrebookClear(actor, action.playerName(), action.modifier(), true);
        };
        if (!ok) {
            actor.sendSystemMessage(Component.translatable("screen.qihai.admin_panel.history.reapply_fail"));
        }
        AdminPanelHistorySyncS2CPayload.sendTo(actor);
    }

    private static String describeAction(Action action) {
        if (action == null) {
            return "";
        }
        String target = action.playerName() == null ? "" : action.playerName();
        String id = action.appliedId() == null || action.appliedId().isBlank()
                ? "?" : action.appliedId();
        return switch (action.kind()) {
            case CHANGE_ROLE, GIVE_MODIFIER, PREBOOK_SET -> target + " · " + id;
            case PREBOOK_CLEAR -> target;
        };
    }

    /** 对局中改身份成功后调用。 */
    public static boolean applyChangeRole(ServerPlayer actor, String playerName, String roleId) {
        return forwardChangeRole(actor, playerName, roleId, true);
    }

    /** 对局中给予修饰符成功后调用。 */
    public static boolean applyGiveModifier(ServerPlayer actor, String playerName, String modifierId) {
        return forwardGiveModifier(actor, playerName, modifierId, true);
    }

    public static boolean applyPrebookSet(ServerPlayer actor, String playerName, String id, boolean modifier) {
        return forwardPrebookSet(actor, playerName, id, modifier, true);
    }

    public static boolean applyPrebookClear(ServerPlayer actor, String playerName, boolean modifier) {
        return forwardPrebookClear(actor, playerName, modifier, true);
    }

    private static boolean forwardChangeRole(ServerPlayer actor, String playerName, @Nullable String roleId,
                                            boolean recordHistory) {
        if (!AdminPanelAccess.canUse(actor)) return false;
        if (!GameUtils.isGameRunning(actor.level()) || roleId == null || roleId.isBlank()) {
            AdminPanelRoleSyncS2CPayload.sendTo(actor);
            return false;
        }
        ResourceLocation roleLoc = ResourceLocation.tryParse(roleId);
        SRERole newRole = roleLoc == null ? null : TMMRoles.ROLES.get(roleLoc);
        if (newRole == null) {
            return false;
        }
        ServerPlayer target = findPlayer(actor, playerName);
        if (target == null) {
            AdminPanelRoleSyncS2CPayload.sendTo(actor);
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
        SRERole oldRole = game != null ? game.getRole(target) : null;
        String previousId = oldRole != null ? oldRole.identifier().toString() : "";
        clearTasks(target);
        // 管理面板改身份：放行「最后的希望」存活锁定（局内技能仍不可改）
        LastHopeRoleChangeGuard.runAllowed(
                () -> RoleUtils.changeRole(target, newRole, true, false, false));
        RoleUtils.sendWelcomeAnnouncement(target);
        actor.sendSystemMessage(Component.translatable(
                "screen.qihai.admin_panel.roles.applied",
                target.getGameProfile().getName(),
                RoleUtils.getRoleName(newRole)));
        AdminPanelRoleSyncS2CPayload.sendTo(actor);
        if (recordHistory) {
            record(actor, new Action(Kind.CHANGE_ROLE, playerName, previousId, roleId, false));
            AdminPanelAuditLog.log(actor.server, actor,
                    "screen.qihai.admin_panel.audit.change_role",
                    target.getGameProfile().getName(),
                    RoleUtils.getRoleName(newRole).getString());
        }
        return true;
    }

    private static boolean undoChangeRole(ServerPlayer actor, Action action) {
        if (!AdminPanelAccess.canUse(actor)) return false;
        if (!GameUtils.isGameRunning(actor.level())) {
            AdminPanelRoleSyncS2CPayload.sendTo(actor);
            return false;
        }
        ServerPlayer target = findPlayer(actor, action.playerName());
        if (target == null) {
            AdminPanelRoleSyncS2CPayload.sendTo(actor);
            return false;
        }
        clearTasks(target);
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
        if (action.previousId() == null || action.previousId().isBlank()) {
            if (game != null) {
                game.removeRole(target);
            }
        } else {
            ResourceLocation roleLoc = ResourceLocation.tryParse(action.previousId());
            SRERole oldRole = roleLoc == null ? null : TMMRoles.ROLES.get(roleLoc);
            if (oldRole == null) {
                return false;
            }
            LastHopeRoleChangeGuard.runAllowed(
                    () -> RoleUtils.changeRole(target, oldRole, true, false, false));
            RoleUtils.sendWelcomeAnnouncement(target);
        }
        AdminPanelRoleSyncS2CPayload.sendTo(actor);
        return true;
    }

    private static boolean forwardGiveModifier(ServerPlayer actor, String playerName, @Nullable String modifierId,
                                               boolean recordHistory) {
        if (!GameUtils.isGameRunning(actor.level()) || modifierId == null || modifierId.isBlank()) {
            AdminPanelRoleSyncS2CPayload.sendTo(actor);
            return false;
        }
        ResourceLocation modLoc = ResourceLocation.tryParse(modifierId);
        SREModifier modifier = modLoc == null ? null : HMLModifiers.getModifier(modLoc);
        if (modifier == null) {
            return false;
        }
        ServerPlayer target = findPlayer(actor, playerName);
        if (target == null) {
            AdminPanelRoleSyncS2CPayload.sendTo(actor);
            return false;
        }
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(target.level());
        if (wmc == null) {
            return false;
        }
        boolean had = wmc.hasAdminModifier(target.getUUID(), modifier);
        wmc.setAdminModifier(target.getUUID(), modifier, true);
        // 「最后的希望？」独占：管理面板发放后也强制清掉其余修饰符 / 拒绝叠加
        LastHopeQuestionExclusiveHandler.enforce(target);
        actor.sendSystemMessage(Component.translatable(
                "screen.qihai.admin_panel.roles.modifier_applied",
                target.getGameProfile().getName(),
                modifier.getName()));
        AdminPanelRoleSyncS2CPayload.sendTo(actor);
        if (recordHistory) {
            record(actor, new Action(Kind.GIVE_MODIFIER, playerName, had ? "1" : "0", modifierId, true));
            AdminPanelAuditLog.log(actor.server, actor,
                    "screen.qihai.admin_panel.audit.give_modifier",
                    target.getGameProfile().getName(),
                    modifier.getName().getString());
        }
        return true;
    }

    private static boolean undoGiveModifier(ServerPlayer actor, Action action) {
        if (!GameUtils.isGameRunning(actor.level())) {
            AdminPanelRoleSyncS2CPayload.sendTo(actor);
            return false;
        }
        // 只撤销这次新增的管理来源。职业、随机授予由各自的来源管理。
        if ("1".equals(action.previousId())) {
            return true;
        }
        ResourceLocation modLoc = ResourceLocation.tryParse(action.appliedId());
        SREModifier modifier = modLoc == null ? null : HMLModifiers.getModifier(modLoc);
        if (modifier == null) {
            return false;
        }
        ServerPlayer target = findPlayer(actor, action.playerName());
        if (target == null) {
            AdminPanelRoleSyncS2CPayload.sendTo(actor);
            return false;
        }
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(target.level());
        if (wmc == null) {
            return false;
        }
        wmc.setAdminModifier(target.getUUID(), modifier, false);
        AdminPanelRoleSyncS2CPayload.sendTo(actor);
        return true;
    }

    private static boolean forwardPrebookSet(ServerPlayer actor, String playerName, @Nullable String id,
                                             boolean modifier, boolean recordHistory) {
        if (GameUtils.isGameRunning(actor.level()) || id == null || id.isBlank()) {
            AdminPanelPrebookSyncS2CPayload.sendTo(actor);
            return false;
        }
        ResourceLocation loc = ResourceLocation.tryParse(id);
        if (loc == null) {
            return false;
        }
        AdminPanelPrebookSavedData data = AdminPanelPrebookSavedData.get(actor.server);
        if (modifier) {
            SREModifier mod = HMLModifiers.getModifier(loc);
            if (mod == null) {
                return false;
            }
            ResourceLocation prev = data.getModifier(playerName);
            if (!data.setModifier(playerName, loc)) {
                AdminPanelPrebookSyncS2CPayload.sendTo(actor);
                return false;
            }
            actor.sendSystemMessage(Component.translatable(
                    "screen.qihai.admin_panel.prebook.modifier_set",
                    playerName,
                    mod.getName()));
            AdminPanelPrebookSyncS2CPayload.sendTo(actor);
            if (recordHistory) {
                record(actor, new Action(Kind.PREBOOK_SET, playerName,
                        prev == null ? "" : prev.toString(), id, true));
                AdminPanelAuditLog.log(actor.server, actor,
                        "screen.qihai.admin_panel.audit.prebook_mod_set",
                        playerName, mod.getName().getString());
            }
            return true;
        }
        SRERole role = TMMRoles.ROLES.get(loc);
        if (role == null) {
            return false;
        }
        // 局外预定身份不可重复：已被他人预定则拒绝
        String holder = data.findHolderOfRole(loc);
        if (holder != null && !holder.equals(playerName)) {
            actor.sendSystemMessage(Component.translatable(
                    "screen.qihai.admin_panel.prebook.role_taken",
                    RoleUtils.getRoleName(role),
                    holder));
            AdminPanelPrebookSyncS2CPayload.sendTo(actor);
            return false;
        }
        ResourceLocation prev = data.get(playerName);
        if (!data.set(playerName, loc)) {
            AdminPanelPrebookSyncS2CPayload.sendTo(actor);
            return false;
        }
        actor.sendSystemMessage(Component.translatable(
                "screen.qihai.admin_panel.prebook.set",
                playerName,
                RoleUtils.getRoleName(role)));
        AdminPanelPrebookSyncS2CPayload.sendTo(actor);
        if (recordHistory) {
            record(actor, new Action(Kind.PREBOOK_SET, playerName,
                    prev == null ? "" : prev.toString(), id, false));
            AdminPanelAuditLog.log(actor.server, actor,
                    "screen.qihai.admin_panel.audit.prebook_set",
                    playerName, RoleUtils.getRoleName(role).getString());
        }
        return true;
    }

    private static boolean forwardPrebookClear(ServerPlayer actor, String playerName, boolean modifier,
                                               boolean recordHistory) {
        if (GameUtils.isGameRunning(actor.level())) {
            AdminPanelPrebookSyncS2CPayload.sendTo(actor);
            return false;
        }
        AdminPanelPrebookSavedData data = AdminPanelPrebookSavedData.get(actor.server);
        if (modifier) {
            ResourceLocation prev = data.getModifier(playerName);
            if (prev == null || !data.clearModifier(playerName)) {
                AdminPanelPrebookSyncS2CPayload.sendTo(actor);
                return false;
            }
            actor.sendSystemMessage(Component.translatable(
                    "screen.qihai.admin_panel.prebook.modifier_cleared", playerName));
            AdminPanelPrebookSyncS2CPayload.sendTo(actor);
            if (recordHistory) {
                record(actor, new Action(Kind.PREBOOK_CLEAR, playerName, prev.toString(), "", true));
                AdminPanelAuditLog.log(actor.server, actor,
                        "screen.qihai.admin_panel.audit.prebook_mod_clear", playerName);
            }
            return true;
        }
        ResourceLocation prev = data.get(playerName);
        if (prev == null || !data.clear(playerName)) {
            AdminPanelPrebookSyncS2CPayload.sendTo(actor);
            return false;
        }
        actor.sendSystemMessage(Component.translatable(
                "screen.qihai.admin_panel.prebook.cleared", playerName));
        AdminPanelPrebookSyncS2CPayload.sendTo(actor);
        if (recordHistory) {
            record(actor, new Action(Kind.PREBOOK_CLEAR, playerName, prev.toString(), "", false));
            AdminPanelAuditLog.log(actor.server, actor,
                    "screen.qihai.admin_panel.audit.prebook_clear", playerName);
        }
        return true;
    }

    private static boolean undoPrebook(ServerPlayer actor, Action action) {
        if (GameUtils.isGameRunning(actor.level())) {
            AdminPanelPrebookSyncS2CPayload.sendTo(actor);
            return false;
        }
        AdminPanelPrebookSavedData data = AdminPanelPrebookSavedData.get(actor.server);
        String prev = action.previousId();
        ResourceLocation restore = (prev == null || prev.isBlank()) ? null : ResourceLocation.tryParse(prev);
        if (prev != null && !prev.isBlank() && restore == null) {
            return false;
        }
        if (action.modifier()) {
            data.setModifier(action.playerName(), restore);
        } else {
            if (restore != null && data.isRoleBookedByOther(action.playerName(), restore)) {
                String holder = data.findHolderOfRole(restore);
                SRERole role = TMMRoles.ROLES.get(restore);
                actor.sendSystemMessage(Component.translatable(
                        "screen.qihai.admin_panel.prebook.role_taken",
                        role != null ? RoleUtils.getRoleName(role) : Component.literal(restore.toString()),
                        holder == null ? "?" : holder));
                AdminPanelPrebookSyncS2CPayload.sendTo(actor);
                return false;
            }
            data.set(action.playerName(), restore);
        }
        AdminPanelPrebookSyncS2CPayload.sendTo(actor);
        return true;
    }

    @Nullable
    private static ServerPlayer findPlayer(ServerPlayer actor, String playerName) {
        if (playerName == null || playerName.isBlank()) {
            return null;
        }
        for (ServerPlayer online : actor.server.getPlayerList().getPlayers()) {
            if (online.getGameProfile().getName().equals(playerName)) {
                return online;
            }
        }
        return null;
    }

    private static void clearTasks(ServerPlayer target) {
        SREPlayerTaskComponent tasks = SREPlayerTaskComponent.KEY.get(target);
        if (tasks != null) {
            tasks.clear();
            tasks.sync();
        }
    }
}
