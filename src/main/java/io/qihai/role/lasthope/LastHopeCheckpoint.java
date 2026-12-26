package io.qihai.role.lasthope;

import io.wifi.starrailexpress.contract.match.MatchCheckpointApi;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.content.combat.WeaponHealthTracker;
import io.qihai.modifier.LastHopeQuestionDeathHandler;
import io.qihai.register.QihaiModifiers;
import io.qihai.role.oldertrapper.OlderTrapTriggerTracker;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREPlayerPsychoComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import io.wifi.starrailexpress.cca.SRERoleDataPlayerComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import io.wifi.starrailexpress.contract.combat.ItemCooldownModifierApi;
import io.wifi.starrailexpress.util.SREItemUtils;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.init.RoleInitialItems;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「最后的希望」检查点：复活前 1 秒保存<strong>除本人外</strong>全体存活玩家态与场地实体；
 * 希望时刻结束时全体回溯，<strong>「最后的希望」本人不回溯</strong>。
 */
public final class LastHopeCheckpoint {

    /** hopePlayerUUID → 该次希望时刻的会话快照 */
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private final UUID playerId;
    private final ResourceLocation roleId;
    private final Vec3 position;
    private final Vec2 rotation;
    private final int coins;
    private final float mood;
    private final int armor;
    private final ListTag inventory;
    private final Map<ResourceLocation, ItemStack> extraSlots;
    private final CompoundTag tasksNbt;
    private final CompoundTag abilityNbt;
    private final CompoundTag roleDataSnapshot;
    private final WeaponHealthTracker.Snapshot weaponHealthSnapshot;
    private final int olderTrapCount;
    private final Map<ResourceLocation, Integer> itemCooldownRemaining;
    private final long grenadeLastPurchaseTime;
    private final List<CompoundTag> effects;
    private final Set<ResourceLocation> modifierIds;

    private LastHopeCheckpoint(
            UUID playerId,
            ResourceLocation roleId,
            Vec3 position,
            Vec2 rotation,
            int coins,
            float mood,
            int armor,
            ListTag inventory,
            Map<ResourceLocation, ItemStack> extraSlots,
            CompoundTag tasksNbt,
            CompoundTag abilityNbt,
            CompoundTag roleDataSnapshot,
            WeaponHealthTracker.Snapshot weaponHealthSnapshot,
            int olderTrapCount,
            Map<ResourceLocation, Integer> itemCooldownRemaining,
            long grenadeLastPurchaseTime,
            List<CompoundTag> effects,
            Set<ResourceLocation> modifierIds) {
        this.playerId = playerId;
        this.roleId = roleId;
        this.position = position;
        this.rotation = rotation;
        this.coins = coins;
        this.mood = mood;
        this.armor = armor;
        this.inventory = inventory;
        this.extraSlots = extraSlots;
        this.tasksNbt = tasksNbt;
        this.abilityNbt = abilityNbt;
        this.roleDataSnapshot = roleDataSnapshot;
        this.weaponHealthSnapshot = weaponHealthSnapshot;
        this.olderTrapCount = olderTrapCount;
        this.itemCooldownRemaining = itemCooldownRemaining;
        this.grenadeLastPurchaseTime = grenadeLastPurchaseTime;
        this.effects = effects;
        this.modifierIds = modifierIds;
    }

    static boolean canRestore(ServerPlayer player) {
        for (Session session : SESSIONS.values()) {
            if (session.players.containsKey(player.getUUID())) return true;
        }
        return false;
    }

    public static void clearAll() {
        for (Session session : SESSIONS.values()) {
            MatchCheckpointApi.discard(session.checkpointWindowId);
        }
        SESSIONS.clear();
    }

    public static void clear(UUID hopePlayerId) {
        if (hopePlayerId != null) {
            Session removed = SESSIONS.remove(hopePlayerId);
            if (removed != null) {
                MatchCheckpointApi.discard(removed.checkpointWindowId);
            }
        }
    }

    /**
     * 希望时刻开启瞬间：先经 L1 {@link MatchCheckpointApi} 捕获场地掉落物、容器与尸体，
     * 再捕获除即将成为「最后的希望」者外的全体存活玩家态。
     */
    public static void captureForHopeMoment(ServerPlayer hopePlayer) {
        if (hopePlayer == null || !(hopePlayer.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        clear(hopePlayer.getUUID());
        UUID checkpointWindowId = MatchCheckpointApi.capture(
                serverLevel,
                MatchCheckpointApi.CaptureOptions.defaults()
                        .withCaptureBodies(true)
                        .withExcludedBodyOwners(Set.of(hopePlayer.getUUID())));
        Session session = new Session(hopePlayer.getUUID(), serverLevel.dimension(), checkpointWindowId);
        for (ServerPlayer other : serverLevel.players()) {
            if (other == null || other.getUUID().equals(hopePlayer.getUUID())) {
                continue;
            }
            // 仅快照当时存活者：希望时刻中途死亡者可被回溯救回；检查点前已死者保持旁观
            if (!PlayerParticipation.isActive(other)) {
                continue;
            }
            LastHopeCheckpoint snap = snapshotPlayer(other);
            if (snap != null) {
                session.players.put(other.getUUID(), snap);
            }
        }
        SESSIONS.put(hopePlayer.getUUID(), session);
    }

    /**
     * 希望时刻结束：回溯除「最后的希望」外的全体玩家与场地掉落物/容器/尸体。
     * 本人状态故意不恢复；支持在「最后的希望」已断线时仍通过维度键完成回溯。
     *
     * @return 实际被检查点回溯的玩家 UUID（供商店购买回退区分完整回退 / 仅关疯狂模式）
     */
    public static Set<UUID> restoreOthers(@Nullable MinecraftServer server, @Nullable UUID hopePlayerId) {
        if (server == null || hopePlayerId == null) {
            return Set.of();
        }
        Session session = SESSIONS.remove(hopePlayerId);
        if (session == null) {
            return Set.of();
        }
        ServerLevel serverLevel = server.getLevel(session.dimension);
        if (serverLevel == null) {
            MatchCheckpointApi.discard(session.checkpointWindowId);
            return Set.of();
        }

        for (ServerPlayer p : serverLevel.players()) {
            EffectOwnershipApi.releaseAndRemoveIfOwned(
                    p, MobEffects.WEAVING, LastHopeQuestionDeathHandler.WEAVING_EFFECT_OWNER);
        }

        Set<UUID> targetsToRestore = new HashSet<>();
        for (UUID id : session.players.keySet()) {
            if (!id.equals(hopePlayerId) && server.getPlayerList().getPlayer(id) != null) {
                targetsToRestore.add(id);
            }
        }

        // 先通过 L1 统一检查点还原容器/地面掉落物/尸体并触发回滚账本事件，再还原玩家背包与金币
        MatchCheckpointApi.restore(
                session.checkpointWindowId,
                server,
                MatchCheckpointApi.RestoreOptions.defaults()
                        .withExcludedBodyOwners(Set.of(hopePlayerId))
                        .withExcludedPlayers(Set.of(hopePlayerId))
                        .withRestoredPlayers(targetsToRestore, true));

        Set<UUID> restored = new HashSet<>();
        for (Map.Entry<UUID, LastHopeCheckpoint> entry : session.players.entrySet()) {
            if (entry.getKey().equals(hopePlayerId)) {
                continue;
            }
            ServerPlayer target = server.getPlayerList().getPlayer(entry.getKey());
            if (target == null) {
                continue;
            }
            restorePlayer(target, entry.getValue());
            restored.add(entry.getKey());
        }
        return restored;
    }

    public static Set<UUID> restoreOthers(ServerPlayer hopePlayer) {
        if (hopePlayer == null || hopePlayer.getServer() == null) {
            return Set.of();
        }
        return restoreOthers(hopePlayer.getServer(), hopePlayer.getUUID());
    }

    /** @deprecated 使用 {@link #captureForHopeMoment} */
    @Deprecated
    public static void capturePlayerState(ServerPlayer player) {
        captureForHopeMoment(player);
    }

    /** @deprecated 已并入 {@link #captureForHopeMoment} */
    @Deprecated
    public static void captureWorldState(ServerPlayer player) {
        // no-op：世界态已在 captureForHopeMoment 中一并保存
    }

    /** @deprecated 使用 {@link #restoreOthers} */
    @Deprecated
    public static boolean restore(ServerPlayer player) {
        return !restoreOthers(player).isEmpty();
    }

    @Nullable
    private static LastHopeCheckpoint snapshotPlayer(ServerPlayer player) {
        if (player == null) {
            return null;
        }
        HolderLookup.Provider lookup = player.registryAccess();
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        SRERole role = game != null ? game.getRole(player) : null;
        ResourceLocation roleId = role != null ? role.identifier() : null;

        ListTag inv = new ListTag();
        player.getInventory().save(inv);
        Map<ResourceLocation, ItemStack> extraSlots = MatchCheckpointApi.snapshotExtraSlots(player);

        CompoundTag tasksNbt = new CompoundTag();
        SREPlayerTaskComponent.KEY.get(player).writeToSyncNbt(tasksNbt, lookup);

        CompoundTag abilityNbt = new CompoundTag();
        SREAbilityPlayerComponent.KEY.get(player).writeToSyncNbt(abilityNbt, lookup);

        SRERoleDataPlayerComponent roleDataComp = SRERoleDataPlayerComponent.KEY.get(player);
        CompoundTag roleDataSnapshot = roleDataComp != null
                ? roleDataComp.captureServerSnapshot(lookup)
                : new CompoundTag();
        WeaponHealthTracker.Snapshot weaponHealthSnapshot = WeaponHealthTracker.capture(player.getUUID());
        int olderTrapCount = OlderTrapTriggerTracker.getCount(player.getUUID());

        Map<ResourceLocation, Integer> itemCds = ItemCooldownModifierApi.snapshot(player);

        List<CompoundTag> effects = new ArrayList<>();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            CompoundTag tag = saveEffect(effect);
            if (tag != null) {
                effects.add(tag);
            }
        }

        Set<ResourceLocation> modifierIds = new HashSet<>();
        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(player.level());
        if (modifiers != null) {
            for (SREModifier mod : modifiers.getModifiers(player)) {
                if (mod == null || mod.identifier() == null) {
                    continue;
                }
                if (QihaiModifiers.LAST_HOPE_QUESTION != null
                        && mod.identifier().equals(QihaiModifiers.LAST_HOPE_QUESTION.identifier())) {
                    continue;
                }
                modifierIds.add(mod.identifier());
            }
        }

        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
        SREPlayerMoodComponent moodComp = SREPlayerMoodComponent.KEY.get(player);
        SREArmorPlayerComponent armorComp = SREArmorPlayerComponent.KEY.get(player);

        return new LastHopeCheckpoint(
                player.getUUID(),
                roleId,
                player.position(),
                player.getRotationVector(),
                shop != null ? shop.balance : 0,
                moodComp != null ? moodComp.getMood() : 1f,
                armorComp != null ? armorComp.getArmor() : 0,
                inv.copy(),
                extraSlots,
                tasksNbt,
                abilityNbt,
                roleDataSnapshot,
                weaponHealthSnapshot,
                olderTrapCount,
                itemCds,
                shop != null ? shop.grenadeLastPurchaseTime : 0L,
                effects,
                modifierIds);
    }

    private static void restorePlayer(ServerPlayer player, LastHopeCheckpoint cp) {
        if (player == null || cp == null) {
            return;
        }
        HolderLookup.Provider lookup = player.registryAccess();

        // 希望时刻中途被杀：先复活再套检查点
        PlayerBodyEntity body = GameUtils.findPlayerBodyEntity(player);
        if (body != null) {
            body.discard();
        }
        if (!PlayerParticipation.isActive(player)) {
            GameUtils.revivePlayer(player, cp.position.x, cp.position.y, cp.position.z);
        } else {
            player.setGameMode(GameType.ADVENTURE);
        }

        SRERole role = null;
        if (cp.roleId != null) {
            role = TMMRoles.ROLES.get(cp.roleId);
            if (role == null) {
                role = RoleUtils.getRole(cp.roleId);
            }
        }
        // 角色未变时不 changeRole，避免赋角副作用；变更时仍 noEventCall，库存以检查点为准
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        SRERole currentRole = game != null ? game.getRole(player) : null;
        if (role != null && !RoleUtils.compareRole(currentRole, role)) {
            RoleUtils.changeRole(player, role, false, false, false, true);
        }
        SRERoleDataPlayerComponent roleDataComp = SRERoleDataPlayerComponent.KEY.get(player);
        if (roleDataComp != null && cp.roleDataSnapshot != null) {
            roleDataComp.restoreServerSnapshot(cp.roleDataSnapshot.copy(), lookup);
        }
        WeaponHealthTracker.restore(player, cp.weaponHealthSnapshot);
        OlderTrapTriggerTracker.restoreCount(player.getUUID(), cp.olderTrapCount);

        player.removeAllEffects();
        MatchCheckpointApi.clearPlayerTransientSlots(player);
        player.getInventory().clearContent();
        player.getInventory().load(cp.inventory.copy());
        MatchCheckpointApi.restoreExtraSlots(player, cp.extraSlots);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();

        player.teleportTo(cp.position.x, cp.position.y, cp.position.z);
        player.setPos(cp.position);
        player.setXRot(cp.rotation.x);
        player.setYRot(cp.rotation.y);

        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
        if (shop != null) {
            shop.balance = cp.coins;
            shop.grenadeLastPurchaseTime = cp.grenadeLastPurchaseTime;
            shop.sync();
        }
        SREPlayerMoodComponent moodComp = SREPlayerMoodComponent.KEY.get(player);
        if (moodComp != null) {
            moodComp.setMood(cp.mood);
            moodComp.sync();
        }
        SREArmorPlayerComponent armorComp = SREArmorPlayerComponent.KEY.get(player);
        if (armorComp != null) {
            armorComp.setArmor(cp.armor);
        }

        SREPlayerTaskComponent tasks = SREPlayerTaskComponent.KEY.get(player);
        if (tasks != null && cp.tasksNbt != null) {
            tasks.readFromSyncNbt(cp.tasksNbt.copy(), lookup);
            SREPlayerTaskComponent.KEY.sync(player);
        }

        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (ability != null && cp.abilityNbt != null) {
            ability.readFromSyncNbt(cp.abilityNbt.copy(), lookup);
            ability.sync();
        }

        ItemCooldownModifierApi.restore(player, cp.itemCooldownRemaining);

        // 检查点未快照疯狂模式：回溯时强制关闭
        SREPlayerPsychoComponent psycho = SREPlayerPsychoComponent.KEY.get(player);
        if (psycho.getPsychoTicks() > 0) {
            psycho.stopPsychoAndSync();
        }

        for (CompoundTag effectTag : cp.effects) {
            MobEffectInstance effect = loadEffect(effectTag);
            if (effect != null) {
                player.addEffect(effect);
            }
        }

        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(player.level());
        if (modifiers != null) {
            if (QihaiModifiers.LAST_HOPE_QUESTION != null) {
                modifiers.removeModifier(player.getUUID(), QihaiModifiers.LAST_HOPE_QUESTION);
            }
            for (ResourceLocation id : cp.modifierIds) {
                SREModifier mod = HMLModifiers.getModifier(id);
                if (mod != null) {
                    modifiers.addModifier(player.getUUID(), mod);
                }
            }
        }

        // 方案 B 保险：去掉相对检查点多出来的开局物品（保安防爆盾/警棍等）
        stripExcessInitialItems(player, role, cp, lookup);
    }

    /**
     * 对照检查点库存，裁掉多出来的角色开局物品（按 Item 计数，与 RoleInitialItems / clearOldItems 一致）。
     */
    private static void stripExcessInitialItems(
            ServerPlayer player,
            @Nullable SRERole role,
            LastHopeCheckpoint cp,
            HolderLookup.Provider lookup) {
        if (player == null || role == null || cp == null || cp.inventory == null) {
            return;
        }
        List<ItemStack> initials = RoleInitialItems.getInitialItemsForRole(role, player);
        if (initials == null || initials.isEmpty()) {
            return;
        }
        Set<Item> initialItems = new HashSet<>();
        for (ItemStack stack : initials) {
            if (stack != null && !stack.isEmpty()) {
                initialItems.add(stack.getItem());
            }
        }
        if (initialItems.isEmpty()) {
            return;
        }

        Map<Item, Integer> expected = countItemsByType(cp.inventory, lookup);
        if (cp.extraSlots != null) {
            for (ItemStack stack : cp.extraSlots.values()) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                expected.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }

        boolean changed = false;
        for (Item item : initialItems) {
            int want = expected.getOrDefault(item, 0);
            int have = SREItemUtils.countItem(player, item);
            if (have > want) {
                SREItemUtils.clearItem(player, item, have - want);
                changed = true;
            }
        }
        if (changed) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
    }

    private static Map<Item, Integer> countItemsByType(ListTag inventory, HolderLookup.Provider lookup) {
        Map<Item, Integer> counts = new HashMap<>();
        if (inventory == null || lookup == null) {
            return counts;
        }
        for (int i = 0; i < inventory.size(); i++) {
            CompoundTag tag = inventory.getCompound(i);
            ItemStack stack = ItemStack.parse(lookup, tag).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                continue;
            }
            counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return counts;
    }

    @Nullable
    private static CompoundTag saveEffect(MobEffectInstance instance) {
        Holder<MobEffect> holder = instance.getEffect();
        ResourceLocation id = holder.unwrapKey().map(k -> k.location()).orElse(null);
        if (id == null) {
            id = BuiltInRegistries.MOB_EFFECT.getKey(holder.value());
        }
        if (id == null) {
            return null;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id.toString());
        tag.putInt("duration", instance.getDuration());
        tag.putInt("amplifier", instance.getAmplifier());
        tag.putBoolean("ambient", instance.isAmbient());
        tag.putBoolean("visible", instance.isVisible());
        tag.putBoolean("showIcon", instance.showIcon());
        return tag;
    }

    @Nullable
    private static MobEffectInstance loadEffect(CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
        if (id == null) {
            return null;
        }
        MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(id);
        if (effect == null) {
            return null;
        }
        return new MobEffectInstance(
                BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect),
                tag.getInt("duration"),
                tag.getInt("amplifier"),
                tag.getBoolean("ambient"),
                tag.getBoolean("visible"),
                tag.getBoolean("showIcon"));
    }

    /** 一次希望时刻的会话：他人玩家快照 + L1 统一检查点句柄。 */
    private static final class Session {
        final UUID hopePlayerId;
        final ResourceKey<Level> dimension;
        final UUID checkpointWindowId;
        final Map<UUID, LastHopeCheckpoint> players = new HashMap<>();

        Session(UUID hopePlayerId, ResourceKey<Level> dimension, UUID checkpointWindowId) {
            this.hopePlayerId = hopePlayerId;
            this.dimension = dimension;
            this.checkpointWindowId = checkpointWindowId;
        }
    }
}
