package io.qihai.role.oldertrapper;

import io.qihai.content.entity.OlderTrapEntity;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * 「更老的设陷者」充能与场上陷阱追踪。
 * <p>
 * 储存（充能）上限 3、开局 3；每次放置消耗 1，每 30 秒回复 1；场上存在数量无上限。
 * 充能耗尽时把剩余回复时间写入技能 {@code SkillState.cooldown}，供 UnifiedSkillHud 显示倒计时。
 */
public class OlderTrapperRoleData extends SimpleRoleData {

    /** 陷阱储存（充能）上限。 */
    public static final int MAX_CHARGES = 3;
    public static final int INITIAL_CHARGES = 3;
    public static final int RECHARGE_TICKS = 30 * 20;

    private final List<UUID> placedTraps = new ArrayList<>();
    /** 下次回复 1 充能的游戏时间；0 表示未在回复中。 */
    private long nextRechargeGameTime;

    public OlderTrapperRoleData(RoleDataContext context) {
        super(context);
    }

    @Override
    public void init() {
        nextRechargeGameTime = 0;
        placedTraps.clear();
        applyInitialCharges();
    }

    @Override
    public void clear() {
        nextRechargeGameTime = 0;
        placedTraps.clear();
    }

    private void applyInitialCharges() {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (ability == null) {
            return;
        }
        ability.ensureSkills(RoleSkill.getDefinitions(QihaiRoles.OLDER_TRAPPER_ID));
        SREAbilityPlayerComponent.SkillState state =
                ability.getSkillState(OlderTrapperSkillHandler.SKILL_ID);
        state.maxCharges = MAX_CHARGES;
        state.charges = INITIAL_CHARGES;
        state.cooldown = 0;
        ability.sync();
    }

    public int livingTrapCount(ServerLevel level) {
        prune(level);
        return placedTraps.size();
    }

    public boolean canPlaceMore(ServerLevel level) {
        prune(level);
        return getCharges() > 0;
    }

    public int getCharges() {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (ability == null) {
            return 0;
        }
        return Math.max(0, ability.getSkillState(OlderTrapperSkillHandler.SKILL_ID).charges);
    }

    /**
     * 客户端：距下次回复 1 充能的剩余 tick；未在回复中返回 0。
     */
    public int getRechargeRemainingTicks() {
        if (nextRechargeGameTime <= 0 || player.level() == null) {
            return 0;
        }
        return (int) Math.max(0L, nextRechargeGameTime - player.level().getGameTime());
    }

    /**
     * 放置成功后登记陷阱；充能消耗由 {@link RoleSkill} / Ability 组件处理。
     * 若未满储存则启动 30 秒回复计时。
     */
    public void onTrapPlaced(UUID trapId) {
        if (trapId != null) {
            placedTraps.add(trapId);
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        // RoleSkill 在 handler 返回 true 后才会扣充能，此处按扣减后预估
        int afterPlace = Math.max(0, getCharges() - 1);
        if (afterPlace < MAX_CHARGES && nextRechargeGameTime <= 0) {
            nextRechargeGameTime = level.getGameTime() + RECHARGE_TICKS;
        }
        sync();
    }

    /**
     * {@link io.wifi.starrailexpress.event.OnRoleSkillUse#AFTER}：在 markSkillUsed 写入冷却后校正。
     * <ul>
     *   <li>仍有充能 → 清冷却，允许立即再放</li>
     *   <li>充能耗尽 → 对齐回复剩余时间，供技能 HUD 倒计时</li>
     * </ul>
     */
    public void afterSkillUsed() {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (ability == null) {
            return;
        }
        SREAbilityPlayerComponent.SkillState state =
                ability.getSkillState(OlderTrapperSkillHandler.SKILL_ID);
        if (state.charges > 0) {
            if (state.cooldown != 0) {
                state.cooldown = 0;
                ability.sync();
            }
            return;
        }
        if (nextRechargeGameTime <= 0) {
            nextRechargeGameTime = level.getGameTime() + RECHARGE_TICKS;
            sync();
        }
        int remaining = (int) Math.max(0L, nextRechargeGameTime - level.getGameTime());
        state.cooldown = remaining;
        ability.sync();
    }

    public void prune(ServerLevel level) {
        if (level == null || placedTraps.isEmpty()) {
            return;
        }
        Iterator<UUID> it = placedTraps.iterator();
        boolean changed = false;
        while (it.hasNext()) {
            UUID id = it.next();
            Entity entity = level.getEntity(id);
            if (!(entity instanceof OlderTrapEntity) || !entity.isAlive()) {
                it.remove();
                changed = true;
            }
        }
        if (changed) {
            sync();
        }
    }

    @Override
    public void serverTick() {
        if (!(player instanceof ServerPlayer) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        prune(level);
        tickRecharge(level);
    }

    private void tickRecharge(ServerLevel level) {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (ability == null) {
            return;
        }
        SREAbilityPlayerComponent.SkillState state =
                ability.getSkillState(OlderTrapperSkillHandler.SKILL_ID);
        if (state.maxCharges < MAX_CHARGES) {
            state.maxCharges = MAX_CHARGES;
        }
        if (state.charges < 0) {
            state.charges = 0;
        }
        if (state.charges >= MAX_CHARGES) {
            boolean changed = false;
            if (nextRechargeGameTime != 0) {
                nextRechargeGameTime = 0;
                changed = true;
            }
            if (state.cooldown != 0) {
                state.cooldown = 0;
                ability.sync();
            }
            if (changed) {
                sync();
            }
            return;
        }
        if (nextRechargeGameTime <= 0) {
            nextRechargeGameTime = level.getGameTime() + RECHARGE_TICKS;
            if (state.charges == 0) {
                state.cooldown = RECHARGE_TICKS;
                ability.sync();
            }
            sync();
            return;
        }
        if (level.getGameTime() < nextRechargeGameTime) {
            if (state.charges == 0 && level.getGameTime() % 20 == 0) {
                int remaining = (int) Math.max(0L, nextRechargeGameTime - level.getGameTime());
                if (state.cooldown != remaining) {
                    state.cooldown = remaining;
                    ability.sync();
                }
            }
            return;
        }
        state.charges = Math.min(MAX_CHARGES, state.charges + 1);
        if (state.charges < MAX_CHARGES) {
            nextRechargeGameTime = level.getGameTime() + RECHARGE_TICKS;
        } else {
            nextRechargeGameTime = 0;
        }
        state.cooldown = 0;
        ability.sync();
        sync();
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putLong("rechargeAt", nextRechargeGameTime);
        ListTag list = new ListTag();
        for (UUID id : placedTraps) {
            list.add(StringTag.valueOf(id.toString()));
        }
        tag.put("traps", list);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        nextRechargeGameTime = tag.getLong("rechargeAt");
        placedTraps.clear();
        ListTag list = tag.getList("traps", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            try {
                placedTraps.add(UUID.fromString(list.getString(i)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }
}
