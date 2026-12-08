package io.qihai.modifier;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.content.item.LightEndStayItem;
import io.qihai.network.LastHopeArriveS2CPayload;
import io.qihai.network.LastHopeCountdownS2CPayload;
import io.qihai.register.QihaiItems;
import io.qihai.register.QihaiModifiers;
import io.qihai.register.QihaiRoles;
import io.qihai.role.lasthope.LastHopeCheckpoint;
import io.qihai.role.lasthope.LastHopeAirGearHandler;
import io.qihai.role.lasthope.LastHopeRedemptionHandler;
import io.qihai.role.lasthope.LastHopeRoleData;
import io.wifi.starrailexpress.SRE;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.cca.AreasWorldComponent;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREWorldBlackoutComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.network.PacketTracker;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import org.agmas.harpymodloader.Harpymodloader;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.role.ModRoles;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「最后的希望？」：死亡后 90 秒倒计时，到期以「最后的希望」身份在出生点复活；
 * 前 60 秒不显示，后 30 秒由客户端居中 HUD 展示。
 */
public final class LastHopeQuestionDeathHandler {

    public static final int COUNTDOWN_TICKS = 90 * 20;
    /** 剩余不超过此时长时才显示 HUD（与客户端约定）。 */
    public static final int DISPLAY_REMAINING_TICKS = 30 * 20;
    /** 复活瞬间全图关灯时长。 */
    public static final int REVIVE_BLACKOUT_TICKS = 10 * 20;
    /** 检查点时刻：复活前 1 秒。 */
    public static final int CHECKPOINT_BEFORE_REVIVE_TICKS = 20;
    public static final String WEAVING_EFFECT_OWNER = "qihai:redemption_weaving";

    private static final Map<UUID, Long> PENDING_END = new ConcurrentHashMap<>();
    /** 已在复活前 1 秒拍过检查点的玩家。 */
    private static final java.util.Set<UUID> CHECKPOINT_CAPTURED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private LastHopeQuestionDeathHandler() {
    }

    public static void register() {
        OnPlayerDeath.EVENT.register((player, deathReason) -> {
            if (!(player instanceof ServerPlayer sp)) {
                return;
            }
            if (!GameUtils.isGameRunning(sp)) {
                return;
            }
            if (QihaiModifiers.LAST_HOPE_QUESTION == null) {
                return;
            }
            WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(sp.level());
            if (modifiers == null || !modifiers.isModifier(sp, QihaiModifiers.LAST_HOPE_QUESTION)) {
                return;
            }
            long end = sp.level().getGameTime() + COUNTDOWN_TICKS;
            PENDING_END.put(sp.getUUID(), end);
            CHECKPOINT_CAPTURED.remove(sp.getUUID());
            PacketTracker.sendToClient(sp, new LastHopeCountdownS2CPayload(end));
        });
        ServerTickEvents.END_SERVER_TICK.register(LastHopeQuestionDeathHandler::tick);
        OnGameEnd.EVENT.register((level, game) -> {
            clearAll(level.getServer());
            LastHopeCheckpoint.clearAll();
            CHECKPOINT_CAPTURED.clear();
        });
    }

    private static void tick(MinecraftServer server) {
        if (PENDING_END.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Long>> it = PENDING_END.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            UUID uuid = entry.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                continue;
            }
            if (!GameUtils.isGameRunning(player)) {
                it.remove();
                CHECKPOINT_CAPTURED.remove(uuid);
                PacketTracker.sendToClient(player, new LastHopeCountdownS2CPayload(0L));
                continue;
            }
            // 已被其它途径复活则取消倒计时
            if (GameUtils.isPlayerAliveAndSurvival(player)) {
                it.remove();
                CHECKPOINT_CAPTURED.remove(uuid);
                LastHopeCheckpoint.clear(uuid);
                PacketTracker.sendToClient(player, new LastHopeCountdownS2CPayload(0L));
                continue;
            }

            long end = entry.getValue();
            boolean frozen = SREGameTimeComponent.KEY.get(player.level()).timeFrozen;
            if (frozen) {
                end += 1;
                entry.setValue(end);
                // 显示窗口内需同步延期，避免客户端先到点隐藏
                long remaining = end - player.level().getGameTime();
                if (remaining <= DISPLAY_REMAINING_TICKS) {
                    PacketTracker.sendToClient(player, new LastHopeCountdownS2CPayload(end));
                }
                continue;
            }

            long now = player.level().getGameTime();
            long remaining = end - now;
            // 复活前 1 秒：拍下全体存活玩家（不含本人）+ 场地实体；希望时刻结束时本人不回溯
            if (remaining <= CHECKPOINT_BEFORE_REVIVE_TICKS && CHECKPOINT_CAPTURED.add(uuid)) {
                LastHopeCheckpoint.captureForHopeMoment(player);
            }

            if (now < end) {
                continue;
            }

            it.remove();
            CHECKPOINT_CAPTURED.remove(uuid);
            PacketTracker.sendToClient(player, new LastHopeCountdownS2CPayload(0L));
            reviveAsLastHope(player);
        }
    }

    private static void reviveAsLastHope(ServerPlayer player) {
        SRERole lastHope = QihaiRoles.LAST_HOPE;
        if (lastHope == null) {
            GameUtils.revivePlayerToItsRoom(player);
            return;
        }

        // 复活前：按场上存活人数计算护盾层数 = max(1, floor(存活/6))
        int shieldLayers = Math.max(1, countAlivePlayers(player) / 6);

        Vec3 spawn = resolveSpawnPos(player);
        PlayerBodyEntity body = GameUtils.findPlayerBodyEntity(player);
        if (body != null) {
            body.discard();
        }

        player.getInventory().clearContent();
        GameUtils.revivePlayer(player, spawn.x, spawn.y, spawn.z);
        RoleUtils.changeRole(player, lastHope, true);
        SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(player);
        if (armor != null) {
            armor.setArmor(shieldLayers);
        }
        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(player.level());
        if (modifiers != null && QihaiModifiers.LAST_HOPE_QUESTION != null) {
            modifiers.removeModifier(player.getUUID(), QihaiModifiers.LAST_HOPE_QUESTION);
        }
        SRE.REPLAY_MANAGER.recordPlayerRevival(player.getUUID(), lastHope);
        // 立刻 10 秒关灯：除「最后的希望」外全员失明/黑暗
        triggerReviveBlackout(player);
        // 登场字幕：无底衬、角色色；字号与亡命徒原版 Title 一致
        LastHopeArriveS2CPayload arrive = new LastHopeArriveS2CPayload(lastHope.getColor());
        for (ServerPlayer p : player.serverLevel().players()) {
            PacketTracker.sendToClient(p, arrive);
        }
        // 与亡命徒登场相同：全员盘丝（WEAVING）150 秒
        int redemptionTicks = LastHopeRedemptionHandler.DURATION_TICKS;
        for (ServerPlayer p : player.serverLevel().players()) {
            p.addEffect(new MobEffectInstance(MobEffects.WEAVING, redemptionTicks, 0, false, false));
            EffectOwnershipApi.claim(p, MobEffects.WEAVING, WEAVING_EFFECT_OWNER);
        }
        // 登场自身增益：速度等级 +3、海豚的恩惠 I、水下呼吸 III、无限体力
        MobEffectInstance existingSpeed = player.getEffect(MobEffects.MOVEMENT_SPEED);
        int speedAmp = (existingSpeed != null ? existingSpeed.getAmplifier() : -1) + 3;
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, redemptionTicks, speedAmp, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, redemptionTicks, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, redemptionTicks, 2, false, false, true));
        player.addEffect(new MobEffectInstance(ModEffects.INFINITE_STAMINA, redemptionTicks, 0, false, false, true));
        // 水图：深海探索者 III 金靴 + 激流 III 三叉戟
        if (mapCanSpawnWaterGhost(player)) {
            ItemStack boots = new ItemStack(Items.GOLDEN_BOOTS);
            player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).holders()
                    .filter(holder -> holder.is(Enchantments.DEPTH_STRIDER))
                    .findFirst()
                    .ifPresent(holder -> boots.enchant(holder, 3));
            player.setItemSlot(EquipmentSlot.FEET, boots);

            ItemStack trident = new ItemStack(Items.TRIDENT);
            player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).holders()
                    .filter(holder -> holder.is(Enchantments.RIPTIDE))
                    .findFirst()
                    .ifPresent(holder -> trident.enchant(holder, 3));
            player.getInventory().add(trident);
        }
        // 物品顺序：刀 → 德林加 → 撬棍 → 两把一次性手枪
        if (QihaiItems.HOPE_BLADE != null) {
            player.getInventory().add(new ItemStack(QihaiItems.HOPE_BLADE));
        }
        if (QihaiItems.LIGHT_END_STAY != null) {
            player.getInventory().add(LightEndStayItem.createLoadedStack());
        }
        if (QihaiItems.HOPE_CROWBAR != null) {
            player.getInventory().add(new ItemStack(QihaiItems.HOPE_CROWBAR));
        }
        if (QihaiItems.DAWN_RAY != null) {
            player.getInventory().add(new ItemStack(QihaiItems.DAWN_RAY));
            player.getInventory().add(new ItemStack(QihaiItems.DAWN_RAY));
        }
        // 空中图（影隼可刷新）：无限耐久喷气背包 + 无限耐久鞘翅 + 64 烟花
        LastHopeAirGearHandler.grantIfAirMap(player);
        // 登场发光：一次 150 秒
        LastHopeRoleData roleData = RoleData.getNullable(LastHopeRoleData.class, player);
        if (roleData != null) {
            roleData.startGlowPulse();
        }
        LastHopeRedemptionHandler.start(player);
    }

    /** 复活前场上存活玩家数（不含待复活者本人）。 */
    private static int countAlivePlayers(ServerPlayer reviving) {
        int count = 0;
        for (ServerPlayer p : reviving.serverLevel().players()) {
            if (p.getUUID().equals(reviving.getUUID())) {
                continue;
            }
            if (GameUtils.isPlayerAliveAndSurvival(p)) {
                count++;
            }
        }
        return count;
    }

    /**
     * 触发 10 秒全图关灯，并使除「最后的希望」外所有存活玩家获得失明与黑暗
     * （含杀手；默认关灯音效逻辑会对平民生效，此处补齐其余角色并清掉本人效果）。
     */
    private static void triggerReviveBlackout(ServerPlayer lastHopePlayer) {
        SREWorldBlackoutComponent blackout = SREWorldBlackoutComponent.KEY.get(lastHopePlayer.level());
        if (blackout != null) {
            blackout.triggerBlackout(true, REVIVE_BLACKOUT_TICKS);
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(lastHopePlayer.level());
        for (ServerPlayer p : lastHopePlayer.serverLevel().players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            if (game != null && QihaiRoles.LAST_HOPE != null
                    && game.isRole(p, QihaiRoles.LAST_HOPE)) {
                p.removeEffect(MobEffects.BLINDNESS);
                p.removeEffect(MobEffects.DARKNESS);
                continue;
            }
            p.addEffect(new MobEffectInstance(
                    MobEffects.BLINDNESS, REVIVE_BLACKOUT_TICKS, 0, false, false, false));
            p.addEffect(new MobEffectInstance(
                    MobEffects.DARKNESS, REVIVE_BLACKOUT_TICKS, 0, false, false, false));
        }
    }

    /**
     * 当前地图是否会刷新水鬼：未禁用且本局 ROLE_MAX &gt; 0
     * （ROLE_MAX 已按 underwaterRolesMaps 等配置算好）。
     */
    private static boolean mapCanSpawnWaterGhost(ServerPlayer player) {
        AreasWorldComponent areas = AreasWorldComponent.KEY.get(player.level());
        if (areas == null) {
            return false;
        }
        if (areas.disabledRoles != null
                && areas.disabledRoles.contains(ModRoles.WATER_GHOST_ID.toString())) {
            return false;
        }
        return Harpymodloader.ROLE_MAX.getOrDefault(ModRoles.WATER_GHOST_ID, 0) > 0;
    }

    /** 优先本局分配房间出生点；无房间配置时退回地图 spawn / 世界出生点。 */
    private static Vec3 resolveSpawnPos(ServerPlayer player) {
        AreasWorldComponent areas = AreasWorldComponent.KEY.get(player.level());
        if (areas != null && !GameUtils.roomToPlayer.isEmpty()) {
            int room = GameUtils.roomToPlayer.getOrDefault(player.getUUID(), 0);
            Vec3 roomPos = GameUtils.getSpawnPos(areas, room);
            if (roomPos != null) {
                // 与 GameUtils.teleportBackToRoom 一致：房间坐标抬高 1 格
                return new Vec3(roomPos.x, roomPos.y + 1.0, roomPos.z);
            }
        }
        if (areas != null) {
            AreasWorldComponent.PosWithOrientation spawnPos = areas.getSpawnPos();
            if (spawnPos != null && spawnPos.pos != null) {
                return spawnPos.pos;
            }
        }
        BlockPos worldSpawn = player.serverLevel().getSharedSpawnPos();
        return new Vec3(worldSpawn.getX() + 0.5, worldSpawn.getY(), worldSpawn.getZ() + 0.5);
    }

    private static void clearAll(MinecraftServer server) {
        CHECKPOINT_CAPTURED.clear();
        if (PENDING_END.isEmpty()) {
            return;
        }
        for (UUID uuid : PENDING_END.keySet()) {
            ServerPlayer player = server != null ? server.getPlayerList().getPlayer(uuid) : null;
            if (player != null) {
                PacketTracker.sendToClient(player, new LastHopeCountdownS2CPayload(0L));
            }
        }
        PENDING_END.clear();
    }

    public static void clearServerStop() {
        CHECKPOINT_CAPTURED.clear();
        PENDING_END.clear();
    }
}
