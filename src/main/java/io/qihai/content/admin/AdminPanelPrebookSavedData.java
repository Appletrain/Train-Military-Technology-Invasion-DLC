package io.qihai.content.admin;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 管理面板「局外预定身份 / 修饰符」：优先按玩家 UUID 绑定，同时记录显示名并兼容离线名称。开局分配时消耗；对局中不可改。
 */
public final class AdminPanelPrebookSavedData extends SavedData {

    public static final int MAX_ENTRIES = 256;
    private static final String DATA_NAME = "qihai_admin_panel_prebook";

    private final Map<String, ResourceLocation> bookings = new LinkedHashMap<>();
    private final Map<String, ResourceLocation> modifiers = new LinkedHashMap<>();
    private final Map<UUID, String> uuidToName = new LinkedHashMap<>();

    public AdminPanelPrebookSavedData() {
    }

    public static AdminPanelPrebookSavedData get(MinecraftServer server) {
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        DimensionDataStorage storage = level.getDataStorage();
        return storage.computeIfAbsent(
                new SavedData.Factory<>(AdminPanelPrebookSavedData::new, AdminPanelPrebookSavedData::load, null),
                DATA_NAME);
    }

    public static AdminPanelPrebookSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        AdminPanelPrebookSavedData data = new AdminPanelPrebookSavedData();
        ListTag list = tag.getList("bookings", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && data.bookings.size() < MAX_ENTRIES; i++) {
            CompoundTag entry = list.getCompound(i);
            String name = entry.getString("name");
            ResourceLocation roleId = ResourceLocation.tryParse(entry.getString("role"));
            if (!name.isBlank() && roleId != null) {
                data.bookings.put(name, roleId);
                if (entry.hasUUID("uuid")) {
                    data.uuidToName.put(entry.getUUID("uuid"), name);
                }
            }
        }
        ListTag mods = tag.getList("modifiers", Tag.TAG_COMPOUND);
        for (int i = 0; i < mods.size() && data.modifiers.size() < MAX_ENTRIES; i++) {
            CompoundTag entry = mods.getCompound(i);
            String name = entry.getString("name");
            ResourceLocation modId = ResourceLocation.tryParse(entry.getString("modifier"));
            if (!name.isBlank() && modId != null) {
                data.modifiers.put(name, modId);
                if (entry.hasUUID("uuid")) {
                    data.uuidToName.put(entry.getUUID("uuid"), name);
                }
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<String, ResourceLocation> e : bookings.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("name", e.getKey());
            entry.putString("role", e.getValue().toString());
            UUID uuid = findUuidForName(e.getKey());
            if (uuid != null) {
                entry.putUUID("uuid", uuid);
            }
            list.add(entry);
        }
        tag.put("bookings", list);
        ListTag mods = new ListTag();
        for (Map.Entry<String, ResourceLocation> e : modifiers.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("name", e.getKey());
            entry.putString("modifier", e.getValue().toString());
            UUID uuid = findUuidForName(e.getKey());
            if (uuid != null) {
                entry.putUUID("uuid", uuid);
            }
            mods.add(entry);
        }
        tag.put("modifiers", mods);
        return tag;
    }

    public void bindIdentity(@Nullable MinecraftServer server, @Nullable String playerName) {
        if (server == null || playerName == null || playerName.isBlank()) {
            return;
        }
        ServerPlayer online = server.getPlayerList().getPlayerByName(playerName);
        if (online != null) {
            rekeyPlayer(online.getUUID(), online.getGameProfile().getName());
            return;
        }
        if (server.getProfileCache() != null) {
            Optional<GameProfile> cached = server.getProfileCache().get(playerName);
            if (cached.isPresent() && cached.get().getId() != null) {
                String canonical = cached.get().getName() != null ? cached.get().getName() : playerName;
                rekeyPlayer(cached.get().getId(), canonical);
            }
        }
    }

    private void rekeyPlayer(UUID uuid, String currentName) {
        String oldName = uuidToName.put(uuid, currentName);
        if (oldName != null && !oldName.equals(currentName)) {
            ResourceLocation booked = bookings.remove(oldName);
            if (booked != null && !bookings.containsKey(currentName)) {
                bookings.put(currentName, booked);
            }
            ResourceLocation mod = modifiers.remove(oldName);
            if (mod != null && !modifiers.containsKey(currentName)) {
                modifiers.put(currentName, mod);
            }
            setDirty();
        }
    }

    @Nullable
    private UUID findUuidForName(String name) {
        for (Map.Entry<UUID, String> e : uuidToName.entrySet()) {
            if (name.equalsIgnoreCase(e.getValue())) {
                return e.getKey();
            }
        }
        return null;
    }

    public Map<String, ResourceLocation> bookings() {
        return Collections.unmodifiableMap(bookings);
    }

    @Nullable
    public ResourceLocation get(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        String currentName = player.getGameProfile().getName();
        String recordedName = uuidToName.get(player.getUUID());
        if (recordedName != null && bookings.containsKey(recordedName)) {
            if (!recordedName.equals(currentName)) {
                rekeyPlayer(player.getUUID(), currentName);
            }
            return bookings.get(currentName);
        }
        return get(currentName);
    }

    @Nullable
    public ResourceLocation get(String playerName) {
        return playerName == null ? null : bookings.get(playerName);
    }

    /** @return true 若有变化 */
    public boolean set(String playerName, @Nullable ResourceLocation roleId) {
        if (playerName == null || playerName.isBlank()) {
            return false;
        }
        boolean changed;
        if (roleId == null) {
            changed = bookings.remove(playerName) != null;
        } else {
            if (!bookings.containsKey(playerName) && bookings.size() >= MAX_ENTRIES) {
                return false;
            }
            ResourceLocation prev = bookings.put(playerName, roleId);
            changed = !roleId.equals(prev);
        }
        if (changed) {
            setDirty();
        }
        return changed;
    }

    public boolean clear(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        String recorded = uuidToName.get(player.getUUID());
        boolean changed = false;
        if (recorded != null) {
            changed |= set(recorded, null);
        }
        changed |= set(player.getGameProfile().getName(), null);
        return changed;
    }

    public boolean clear(String playerName) {
        return set(playerName, null);
    }

    @Nullable
    public String findHolderOfRole(ResourceLocation roleId) {
        if (roleId == null) {
            return null;
        }
        for (Map.Entry<String, ResourceLocation> e : bookings.entrySet()) {
            if (roleId.equals(e.getValue())) {
                return e.getKey();
            }
        }
        return null;
    }

    public boolean isRoleBookedByOther(String playerName, ResourceLocation roleId) {
        String holder = findHolderOfRole(roleId);
        return holder != null && (playerName == null || !holder.equals(playerName));
    }

    public Map<String, ResourceLocation> modifiers() {
        return Collections.unmodifiableMap(modifiers);
    }

    @Nullable
    public ResourceLocation getModifier(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        String currentName = player.getGameProfile().getName();
        String recordedName = uuidToName.get(player.getUUID());
        if (recordedName != null && modifiers.containsKey(recordedName)) {
            if (!recordedName.equals(currentName)) {
                rekeyPlayer(player.getUUID(), currentName);
            }
            return modifiers.get(currentName);
        }
        return getModifier(currentName);
    }

    @Nullable
    public ResourceLocation getModifier(String playerName) {
        return playerName == null ? null : modifiers.get(playerName);
    }

    /** @return true 若有变化 */
    public boolean setModifier(String playerName, @Nullable ResourceLocation modifierId) {
        if (playerName == null || playerName.isBlank()) {
            return false;
        }
        boolean changed;
        if (modifierId == null) {
            changed = modifiers.remove(playerName) != null;
        } else {
            if (!modifiers.containsKey(playerName) && modifiers.size() >= MAX_ENTRIES) {
                return false;
            }
            ResourceLocation prev = modifiers.put(playerName, modifierId);
            changed = !modifierId.equals(prev);
        }
        if (changed) {
            setDirty();
        }
        return changed;
    }

    public boolean clearModifier(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        String recorded = uuidToName.get(player.getUUID());
        boolean changed = false;
        if (recorded != null) {
            changed |= setModifier(recorded, null);
        }
        changed |= setModifier(player.getGameProfile().getName(), null);
        return changed;
    }

    public boolean clearModifier(String playerName) {
        return setModifier(playerName, null);
    }

    public void clearAll() {
        boolean changed = false;
        if (!bookings.isEmpty()) {
            bookings.clear();
            changed = true;
        }
        if (!modifiers.isEmpty()) {
            modifiers.clear();
            changed = true;
        }
        uuidToName.clear();
        if (changed) {
            setDirty();
        }
    }
}

