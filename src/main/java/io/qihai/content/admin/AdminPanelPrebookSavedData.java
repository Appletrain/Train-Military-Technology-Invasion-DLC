package io.qihai.content.admin;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理面板「局外预定身份 / 修饰符」：玩家名 → 职业或修饰符 id。开局分配时消耗；对局中不可改。
 */
public final class AdminPanelPrebookSavedData extends SavedData {

    private static final String DATA_NAME = "qihai_admin_panel_prebook";

    private final Map<String, ResourceLocation> bookings = new LinkedHashMap<>();
    private final Map<String, ResourceLocation> modifiers = new LinkedHashMap<>();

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
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            String name = entry.getString("name");
            ResourceLocation roleId = ResourceLocation.tryParse(entry.getString("role"));
            if (!name.isBlank() && roleId != null) {
                data.bookings.put(name, roleId);
            }
        }
        ListTag mods = tag.getList("modifiers", Tag.TAG_COMPOUND);
        for (int i = 0; i < mods.size(); i++) {
            CompoundTag entry = mods.getCompound(i);
            String name = entry.getString("name");
            ResourceLocation modId = ResourceLocation.tryParse(entry.getString("modifier"));
            if (!name.isBlank() && modId != null) {
                data.modifiers.put(name, modId);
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
            list.add(entry);
        }
        tag.put("bookings", list);
        ListTag mods = new ListTag();
        for (Map.Entry<String, ResourceLocation> e : modifiers.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("name", e.getKey());
            entry.putString("modifier", e.getValue().toString());
            mods.add(entry);
        }
        tag.put("modifiers", mods);
        return tag;
    }

    public Map<String, ResourceLocation> bookings() {
        return Collections.unmodifiableMap(bookings);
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
            ResourceLocation prev = bookings.put(playerName, roleId);
            changed = !roleId.equals(prev);
        }
        if (changed) {
            setDirty();
        }
        return changed;
    }

    public boolean clear(String playerName) {
        return set(playerName, null);
    }

    /**
     * 查找已预定该身份的玩家名。
     *
     * @return 持有者玩家名；无人预定则为 null
     */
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

    /** 该身份是否已被其他玩家预定（{@code playerName} 本人已预定同一身份不算冲突）。 */
    public boolean isRoleBookedByOther(String playerName, ResourceLocation roleId) {
        String holder = findHolderOfRole(roleId);
        return holder != null && (playerName == null || !holder.equals(playerName));
    }

    public Map<String, ResourceLocation> modifiers() {
        return Collections.unmodifiableMap(modifiers);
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
            ResourceLocation prev = modifiers.put(playerName, modifierId);
            changed = !modifierId.equals(prev);
        }
        if (changed) {
            setDirty();
        }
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
        if (changed) {
            setDirty();
        }
    }
}
