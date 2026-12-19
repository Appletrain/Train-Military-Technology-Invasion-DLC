package io.qihai.client;

import com.habitrain.core.api.role.v3.SkillTargetGuardApi;
import io.qihai.register.QihaiRoles;
import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import io.wifi.starrailexpress.api.TargetSelectionFilter;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * 「最后的希望」客户端过滤：头像列表 / 准星目标不选中该身份。
 */
@Environment(EnvType.CLIENT)
public final class LastHopeSkillImmunityClient {

    private LastHopeSkillImmunityClient() {
    }

    public static void register() {
        TargetSelectionFilter.registerClientUuidBlocker(LastHopeSkillImmunityClient::isAliveLastHopeUuid);
        if (FabricLoader.getInstance().isModLoaded("habitrain_core")) {
            CoreTargetGuardClientBridge.registerClient();
        }
    }

    private static final class CoreTargetGuardClientBridge {
        private static void registerClient() {
            SkillTargetGuardApi.registerClientUuidGuard(LastHopeSkillImmunityClient::isAliveLastHopeUuid);
            SkillTargetGuardApi.registerClientEntityGuard(LastHopeSkillImmunityClient::isAliveLastHopeEntity);
        }
    }

    public static boolean isAliveLastHopeUuid(@Nullable UUID uuid) {
        if (uuid == null || QihaiRoles.LAST_HOPE == null) {
            return false;
        }
        if (RoleClient.game() == null
                || !RoleClient.game().isRole(uuid, QihaiRoles.LAST_HOPE)) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Player p = mc.level.getPlayerByUUID(uuid);
            if (p != null) {
                return PlayerParticipation.isActive(p);
            }
        }
        return true;
    }

    public static boolean isAliveLastHopeEntity(@Nullable Entity entity) {
        return entity instanceof Player player && isAliveLastHopeUuid(player.getUUID());
    }

    public static boolean isLastHopeSelectEntry(@Nullable Object entry) {
        if (entry == null) {
            return false;
        }
        if (entry instanceof Player player) {
            return isAliveLastHopeUuid(player.getUUID());
        }
        if (entry instanceof UUID uuid) {
            return isAliveLastHopeUuid(uuid);
        }
        if (entry instanceof PlayerInfo info) {
            return isAliveLastHopeUuid(info.getProfile().getId());
        }
        return LastHopeSkillImmunityHandler.isLastHopeRole(
                entry instanceof io.wifi.starrailexpress.api.SRERole role ? role : null);
    }

    /** 就地移除头像选择列表中的「最后的希望」。 */
    public static <T> void removeLastHopeEntries(@Nullable Collection<T> entries) {
        if (entries == null || entries.isEmpty()) {
            return;
        }
        entries.removeIf(LastHopeSkillImmunityClient::isLastHopeSelectEntry);
    }

    public static <T> List<T> filterLastHopeEntries(@Nullable List<T> entries) {
        if (entries == null || entries.isEmpty()) {
            return entries;
        }
        removeLastHopeEntries(entries);
        return entries;
    }
}
