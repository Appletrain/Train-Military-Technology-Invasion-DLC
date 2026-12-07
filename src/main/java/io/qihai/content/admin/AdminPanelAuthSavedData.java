package io.qihai.content.admin;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 管理面板授权名单（按玩家名持久化）。所有者 {@link #OWNER} 始终授权且不可移除。
 */
public final class AdminPanelAuthSavedData extends SavedData {

    public static final String OWNER = "shiqihaiya";
    private static final String DATA_NAME = "qihai_admin_panel_auth";

    private final Set<String> authorizedNames = new LinkedHashSet<>();

    public AdminPanelAuthSavedData() {
        authorizedNames.add(OWNER);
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
        data.authorizedNames.clear();
        data.authorizedNames.add(OWNER);
        ListTag list = tag.getList("authorized", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            String name = list.getString(i);
            if (!name.isBlank()) {
                data.authorizedNames.add(name);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (String name : authorizedNames) {
            list.add(StringTag.valueOf(name));
        }
        tag.put("authorized", list);
        return tag;
    }

    public boolean isAuthorized(String playerName) {
        return OWNER.equals(playerName) || authorizedNames.contains(playerName);
    }

    public Set<String> authorizedNames() {
        return Collections.unmodifiableSet(authorizedNames);
    }

    /**
     * @return true 若名单发生变化
     */
    public boolean setAuthorized(String playerName, boolean allow) {
        if (playerName == null || playerName.isBlank()) {
            return false;
        }
        if (OWNER.equals(playerName)) {
            return false;
        }
        boolean changed;
        if (allow) {
            changed = authorizedNames.add(playerName);
        } else {
            changed = authorizedNames.remove(playerName);
        }
        if (changed) {
            setDirty();
        }
        return changed;
    }
}
