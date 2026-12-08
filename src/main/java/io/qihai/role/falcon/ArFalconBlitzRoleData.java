package io.qihai.role.falcon;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.QihaiMod;
import io.qihai.network.BlitzCameraS2CPayload;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * AR猎鹰「急袭」技能「剑载核心」：速度 I + 钻石剑；
 * 命中目标有受击特效且不击退；持续时间结束后附加缓慢 I {@link #END_SLOW_TICKS}。
 */
public class ArFalconBlitzRoleData extends SimpleRoleData {

    public static final String EFFECT_OWNER = "qihai:falcon_blitz";
    /** 未指定时长时与死射/突击对齐为 20 秒 */
    public static final int SKILL_DURATION_TICKS = GameConstants.getInTicks(0, 20);
    /** 技能自然结束后的缓慢 I 时长 */
    public static final int END_SLOW_TICKS = GameConstants.getInTicks(0, 15);
    public static final String SWORD_TAG = "qihai_blitz_core_sword";
    /**
     * 钻石剑攻击速度修正（与基础 4.0 相加）。
     * 原版钻石剑为 -2.4（约 1.6 次/秒）；此处 -0.4 → 约 3.6 次/秒，缩短挥击间隔。
     */
    public static final double SWORD_ATTACK_SPEED_BONUS = -0.4;

    private long skillEndGameTime;
    /** 结束后缓慢惩罚结束时间；0 表示无 */
    private long slowPenaltyEndGameTime;

    public ArFalconBlitzRoleData(RoleDataContext context) {
        super(context);
    }

    public static boolean isSkillActive(Player player) {
        ArFalconBlitzRoleData data = RoleData.getNullable(ArFalconBlitzRoleData.class, player);
        return data != null && data.isSkillActive();
    }

    /** 是否处于剑载核心结束后的缓慢惩罚（供猎鹰减速免疫放行）。 */
    public static boolean hasEndSkillSlowPenalty(Player player) {
        ArFalconBlitzRoleData data = RoleData.getNullable(ArFalconBlitzRoleData.class, player);
        return data != null && data.hasEndSkillSlowPenalty();
    }

    public boolean isSkillActive() {
        if (skillEndGameTime <= 0 || player.level() == null) {
            return false;
        }
        return player.level().getGameTime() < skillEndGameTime;
    }

    public boolean hasEndSkillSlowPenalty() {
        if (slowPenaltyEndGameTime <= 0 || player.level() == null) {
            return false;
        }
        return player.level().getGameTime() < slowPenaltyEndGameTime;
    }

    public static boolean isBlitzCoreSword(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.is(Items.DIAMOND_SWORD)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return false;
        }
        return data.copyTag().getBoolean(SWORD_TAG);
    }

    public static ItemStack createBlitzCoreSword() {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(SWORD_TAG, true);
        sword.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        sword.set(DataComponents.CUSTOM_NAME,
                Component.translatable("item.qihai.blitz_core_sword").withStyle(ChatFormatting.GOLD));
        // 覆盖默认属性：保留钻石剑伤害，提高攻击速度以缩短挥击间隔
        ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(
                                ResourceLocation.withDefaultNamespace("base_attack_damage"),
                                6.0,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(
                                ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "blitz_core_attack_speed"),
                                SWORD_ATTACK_SPEED_BONUS,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
        sword.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
        return sword;
    }

    /** @return true 若成功开启 */
    public boolean tryActivate() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            return false;
        }
        if (isSkillActive()) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.blitz.already_active")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        skillEndGameTime = serverPlayer.level().getGameTime() + SKILL_DURATION_TICKS;
        applySpeed(serverPlayer);
        grantSword(serverPlayer);
        ArFalconBlitzSwordHandler.resetShooter(serverPlayer.getUUID());
        BlitzCameraS2CPayload.send(serverPlayer, true);
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.blitz.activated", SKILL_DURATION_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        sync();
        return true;
    }

    @Override
    public void serverTick() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!isSkillActive()) {
            if (skillEndGameTime > 0) {
                endSkill(serverPlayer, true);
            }
            tickEndSkillSlow(serverPlayer);
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            endSkill(serverPlayer, false);
            return;
        }
        applySpeed(serverPlayer);
        // 技能期间确保剑仍在（被丢弃则补发）
        if (!hasBlitzSword(serverPlayer)) {
            grantSword(serverPlayer);
        }
    }

    private static void applySpeed(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SPEED, 40, 0, false, false, true));
        EffectOwnershipApi.claim(player, MobEffects.MOVEMENT_SPEED, EFFECT_OWNER);
    }

    private static void grantSword(ServerPlayer player) {
        ItemStack sword = createBlitzCoreSword();
        if (!player.getInventory().add(sword)) {
            player.drop(sword, false);
        }
    }

    private static boolean hasBlitzSword(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (isBlitzCoreSword(player.getInventory().getItem(i))) {
                return true;
            }
        }
        return false;
    }

    private static void clearBlitzSwords(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (isBlitzCoreSword(stack)) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
    }

    private void endSkill(ServerPlayer serverPlayer, boolean announce) {
        skillEndGameTime = 0;
        EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SPEED, EFFECT_OWNER);
        clearBlitzSwords(serverPlayer);
        ArFalconBlitzSwordHandler.resetShooter(serverPlayer.getUUID());
        BlitzCameraS2CPayload.send(serverPlayer, false);
        if (announce) {
            applyEndSkillSlow(serverPlayer);
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.blitz.ended")
                            .withStyle(ChatFormatting.GRAY),
                    true);
        } else {
            clearEndSkillSlow(serverPlayer);
        }
        sync();
    }

    private void applyEndSkillSlow(ServerPlayer serverPlayer) {
        slowPenaltyEndGameTime = serverPlayer.level().getGameTime() + END_SLOW_TICKS;
        serverPlayer.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SLOWDOWN, END_SLOW_TICKS, 0, false, true, true));
        EffectOwnershipApi.claim(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, EFFECT_OWNER);
    }

    private void tickEndSkillSlow(ServerPlayer serverPlayer) {
        if (!hasEndSkillSlowPenalty()) {
            if (slowPenaltyEndGameTime > 0) {
                slowPenaltyEndGameTime = 0;
                EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, EFFECT_OWNER);
            }
            return;
        }
        int remaining = (int) Math.max(1, slowPenaltyEndGameTime - serverPlayer.level().getGameTime());
        serverPlayer.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SLOWDOWN, remaining, 0, false, true, true));
        EffectOwnershipApi.claim(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, EFFECT_OWNER);
    }

    private void clearEndSkillSlow(ServerPlayer serverPlayer) {
        slowPenaltyEndGameTime = 0;
        EffectOwnershipApi.releaseAndRemoveIfOwned(serverPlayer, MobEffects.MOVEMENT_SLOWDOWN, EFFECT_OWNER);
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, Provider registryLookup) {
        tag.putLong("skillEnd", skillEndGameTime);
        tag.putLong("slowPenaltyEnd", slowPenaltyEndGameTime);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, Provider registryLookup) {
        skillEndGameTime = tag.getLong("skillEnd");
        slowPenaltyEndGameTime = tag.getLong("slowPenaltyEnd");
    }

    @Override
    public void clear() {
        if (player instanceof ServerPlayer serverPlayer && skillEndGameTime > 0) {
            endSkill(serverPlayer, false);
        } else if (player instanceof ServerPlayer serverPlayer) {
            skillEndGameTime = 0;
            clearEndSkillSlow(serverPlayer);
        } else {
            skillEndGameTime = 0;
            slowPenaltyEndGameTime = 0;
        }
    }
}
