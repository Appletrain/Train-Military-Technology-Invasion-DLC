package io.qihai.content.admin;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 管理面板白名单（按 UUID 持久化，兼容旧存档名称自动迁移）。
 * 仅名单内玩家可使用面板；强制所有者见 {@link AdminPanelAccess#FORCED_OWNER_NAME}。
 */
public final class AdminPanelAuthSavedData extends SavedData {

    public static final int MAX_AUTHORIZED = 128;
    private static final String DATA_NAME = "qihai_admin_panel_auth";

    private final Map<UUID, String> authorizedByUuid = new LinkedHashMap<>();
    private final Set<String> legacyPendingNames = new LinkedHashSet<>();

    public AdminPanelAuthSavedData() {
    }

    public static AdminPanelAuthSavedData get(MinecraftServer server) {
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        DimensionDataStorage storage = level.getDataStorage();
        return storage.computeIfAbsent(
                new SavedData.Factory<>(AdminPanelAuthSavedData::new, AdminPanelAuthSavedData::load, null),
                DATA_NAME);
    }

    public static AdminPanelAuthSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        AdminPanelAuthSavedData data = new AdminPanelAuthSavedData();
        ListTag entries = tag.getList("authorized_entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size() && data.totalCount() < MAX_AUTHORIZED; i++) {
            CompoundTag entry = entries.getCompound(i);
            if (!entry.hasUUID("uuid")) {
                continue;
            }
            UUID uuid = entry.getUUID("uuid");
            String name = entry.getString("name");
            data.authorizedByUuid.put(uuid, name == null ? "" : name);
        }
        ListTag legacy = tag.getList("authorized", Tag.TAG_STRING);
        for (int i = 0; i < legacy.size() && data.totalCount() < MAX_AUTHORIZED; i++) {
            String name = legacy.getString(i);
            if (name != null && !name.isBlank()
                    && !AdminPanelAccess.isForcedOwnerName(name)
                    && !data.containsDisplayName(name)) {
                data.legacyPendingNames.add(name);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag entries = new ListTag();
        for (Map.Entry<UUID, String> e : authorizedByUuid.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("uuid", e.getKey());
            item.putString("name", e.getValue() == null ? "" : e.getValue());
            entries.add(item);
        }
        tag.put("authorized_entries", entries);

        ListTag legacy = new ListTag();
        for (String pending : legacyPendingNames) {
            legacy.add(StringTag.valueOf(pending));
        }
        tag.put("authorized", legacy);
        return tag;
    }

    public boolean isAuthorized(@Nullable ServerPlayer player) {
        if (player == null) {
            return false;
        }
        UUID uuid = player.getUUID();
        String name = player.getGameProfile().getName();
        if (authorizedByUuid.containsKey(uuid)) {
            if (name != null && !name.equals(authorizedByUuid.get(uuid))) {
                authorizedByUuid.put(uuid, name);
                setDirty();
            }
            return true;
        }
        if (name != null && removeIgnoreCase(legacyPendingNames, name)) {
            authorizedByUuid.put(uuid, name);
            setDirty();
            return true;
        }
        return false;
    }

    public boolean isAuthorized(@Nullable UUID uuid) {
        return uuid != null && authorizedByUuid.containsKey(uuid);
    }

    /** 白名单是否为空（无 UUID 条目且无待迁移名称）。 */
    public boolean isEmpty() {
        return authorizedByUuid.isEmpty() && legacyPendingNames.isEmpty();
    }

    public boolean isAuthorizedName(@Nullable String playerName) {
        if (playerName == null || playerName.isBlank()) {
            return false;
        }
        return containsDisplayName(playerName) || containsIgnoreCase(legacyPendingNames, playerName);
    }

    public Set<String> authorizedNames() {
        Set<String> names = new LinkedHashSet<>();
        for (String name : authorizedByUuid.values()) {
            if (name != null && !name.isBlank()) {
                names.add(name);
            }
        }
        names.addAll(legacyPendingNames);
        return Collections.unmodifiableSet(names);
    }

    /**
     * 通过服务端在线列表或 ProfileCache 解析玩家 UUID 并更新授权状态。
     */
    public boolean setAuthorized(@Nullable MinecraftServer server, @Nullable String playerName, boolean allow) {
        if (playerName == null || playerName.isBlank()) {
            return false;
        }
        // 强制所有者不可被移出白名单；写入名单为幂等成功
        if (AdminPanelAccess.isForcedOwnerName(playerName)) {
            return allow;
        }
        ServerPlayer online = server == null ? null : server.getPlayerList().getPlayerByName(playerName);
        if (online != null) {
            return setAuthorized(online.getUUID(), online.getGameProfile().getName(), allow);
        }
        if (server != null && server.getProfileCache() != null) {
            Optional<GameProfile> cached = server.getProfileCache().get(playerName);
            if (cached.isPresent() && cached.get().getId() != null) {
                String resolvedName = cached.get().getName() != null ? cached.get().getName() : playerName;
                return setAuthorized(cached.get().getId(), resolvedName, allow);
            }
        }
        boolean changed;
        if (allow) {
            if (totalCount() >= MAX_AUTHORIZED || isAuthorizedName(playerName)) {
                return false;
            }
            changed = legacyPendingNames.add(playerName);
        } else {
            changed = removeByDisplayName(playerName) | removeIgnoreCase(legacyPendingNames, playerName);
        }
        if (changed) {
            setDirty();
        }
        return changed;
    }

    public boolean setAuthorized(@Nullable UUID uuid, @Nullable String displayName, boolean allow) {
        if (uuid == null) {
            return false;
        }
        String safeName = displayName == null ? "" : displayName;
        if (AdminPanelAccess.isForcedOwnerName(safeName)) {
            return allow;
        }
        boolean changed;
        if (allow) {
            if (!authorizedByUuid.containsKey(uuid) && totalCount() >= MAX_AUTHORIZED) {
                return false;
            }
            String prev = authorizedByUuid.put(uuid, safeName);
            removeIgnoreCase(legacyPendingNames, safeName);
            changed = prev == null || !prev.equals(safeName);
        } else {
            changed = authorizedByUuid.remove(uuid) != null;
            if (!safeName.isBlank()) {
                changed |= removeIgnoreCase(legacyPendingNames, safeName);
            }
        }
        if (changed) {
            setDirty();
        }
        return changed;
    }

    private int totalCount() {
        return authorizedByUuid.size() + legacyPendingNames.size();
    }

    private boolean containsDisplayName(String name) {
        for (String existing : authorizedByUuid.values()) {
            if (existing != null && existing.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private boolean removeByDisplayName(String name) {
        boolean removed = false;
        var it = authorizedByUuid.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, String> entry = it.next();
            if (entry.getValue() != null && entry.getValue().equalsIgnoreCase(name)) {
                it.remove();
                removed = true;
            }
        }
        return removed;
    }

    private static boolean containsIgnoreCase(Set<String> set, String target) {
        for (String s : set) {
            if (s.equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }

    private static boolean removeIgnoreCase(Set<String> set, String target) {
        var it = set.iterator();
        boolean removed = false;
        while (it.hasNext()) {
            if (it.next().equalsIgnoreCase(target)) {
                it.remove();
                removed = true;
            }
        }
        return removed;
    }
}

