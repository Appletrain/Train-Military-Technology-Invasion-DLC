package io.qihai.content.item;

import io.qihai.register.QihaiItems;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowPlayerOpenLockedDoor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 员工卡 — 带等级（1–{@link #MAX_LEVEL}）。
 * 首次获得为一级；已持有时再次获取则升一级。
 * 达到 {@link #DOOR_OPEN_LEVEL} 级及以上时，主手持卡右键可打开上锁的列车门。
 */
public class EmployeeCardItem extends Item {

    public static final String LEVEL_TAG = "EmployeeCardLevel";
    /** 警长改身份掉落的工卡：仅安德森员工可见 / 可拾取。 */
    public static final String EMPLOYEE_ONLY_DROP_TAG = "EmployeeOnlyDrop";
    public static final int MAX_LEVEL = 5;
    /** 可开门的最低等级（含）。 */
    public static final int DOOR_OPEN_LEVEL = 3;

    public EmployeeCardItem(Properties properties) {
        super(properties);
    }

    /** 注册主手持 3 级及以上员工卡时允许打开上锁列车门。 */
    public static void registerEvents() {
        AllowPlayerOpenLockedDoor.EVENT.register(entity -> {
            if (!(entity instanceof Player player)) {
                return false;
            }
            ItemStack stack = player.getMainHandItem();
            return stack.is(QihaiItems.EMPLOYEE_CARD) && canOpenDoors(stack);
        });
    }

    public static boolean canOpenDoors(ItemStack stack) {
        return stack.is(QihaiItems.EMPLOYEE_CARD) && getLevel(stack) >= DOOR_OPEN_LEVEL;
    }

    public static ItemStack create(int level) {
        ItemStack stack = new ItemStack(QihaiItems.EMPLOYEE_CARD);
        setLevel(stack, clampLevel(level));
        return stack;
    }

    /** 创建仅安德森员工可见、可拾取的掉落用工卡。 */
    public static ItemStack createEmployeeOnlyDrop(int level) {
        ItemStack stack = create(level);
        markEmployeeOnlyDrop(stack);
        return stack;
    }

    public static int clampLevel(int level) {
        return Math.max(1, Math.min(MAX_LEVEL, level));
    }

    public static int getLevel(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return 1;
        }
        CompoundTag tag = data.copyTag();
        int level = tag.getInt(LEVEL_TAG);
        return level <= 0 ? 1 : clampLevel(level);
    }

    public static void setLevel(ItemStack stack, int level) {
        int clamped = clampLevel(level);
        CompoundTag tag = new CompoundTag();
        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        if (existing != null) {
            tag = existing.copyTag();
        }
        tag.putInt(LEVEL_TAG, clamped);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        // 驱动物品模型 overrides（1 煤 / 2 铁 / 3 金 / 4 钻石 / 5 下界合金）
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(clamped));
    }

    public static void markEmployeeOnlyDrop(ItemStack stack) {
        if (!stack.is(QihaiItems.EMPLOYEE_CARD)) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        if (existing != null) {
            tag = existing.copyTag();
        }
        tag.putBoolean(EMPLOYEE_ONLY_DROP_TAG, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean isEmployeeOnlyDrop(ItemStack stack) {
        if (!stack.is(QihaiItems.EMPLOYEE_CARD)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(EMPLOYEE_ONLY_DROP_TAG);
    }

    /** 是否为可感知（看见 / 拾取）员工专属掉落工卡的安德森员工。 */
    public static boolean canPerceiveEmployeeOnlyDrop(Player player) {
        if (player == null || QihaiRoles.ANDERSON_EMPLOYEE == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.isRole(player, QihaiRoles.ANDERSON_EMPLOYEE);
    }

    /** 确保外观与等级一致（兼容旧存档仅有 NBT 等级的工卡）。 */
    public static void syncModelData(ItemStack stack) {
        if (!stack.is(QihaiItems.EMPLOYEE_CARD)) {
            return;
        }
        int level = getLevel(stack);
        CustomModelData cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        if (cmd == null || cmd.value() != level) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(level));
        }
    }

    /** 在背包（含副手）中查找第一张员工卡。 */
    @Nullable
    public static ItemStack findHeldCard(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(QihaiItems.EMPLOYEE_CARD)) {
                return stack;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (stack.is(QihaiItems.EMPLOYEE_CARD)) {
                return stack;
            }
        }
        return null;
    }

    /**
     * 无卡则获得一级；已有则升一级（已满级仅提示）。
     * 凝视警长与捡起专属掉落工卡共用。
     * 成功升一级时叠加一层常规护盾（召唤猎鹰后清除）。
     *
     * @return true 若成功获得 / 升级了一级
     */
    public static boolean grantOrUpgrade(ServerPlayer serverPlayer) {
        ItemStack existing = findHeldCard(serverPlayer);
        if (existing == null) {
            ItemStack card = create(1);
            if (!serverPlayer.getInventory().add(card)) {
                serverPlayer.drop(card, false);
            }
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.employee_card.obtained", 1), true);
            grantCardLevelShield(serverPlayer);
            return true;
        }

        int current = getLevel(existing);
        if (current >= MAX_LEVEL) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.employee_card.max_level", MAX_LEVEL),
                    true);
            return false;
        }

        int next = current + 1;
        setLevel(existing, next);
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.employee_card.upgraded", next), true);
        grantCardLevelShield(serverPlayer);
        return true;
    }

    /** 成功获取一层工卡：叠加 1 层常规护盾。 */
    public static void grantCardLevelShield(ServerPlayer serverPlayer) {
        SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(serverPlayer);
        armor.addArmor();
        serverPlayer.displayClientMessage(
                Component.translatable("message.qihai.employee_card.shield_gained", armor.getArmor()),
                true);
    }

    /** 召唤猎鹰小队后清除工卡叠加护盾。 */
    public static void clearCardLevelShields(ServerPlayer serverPlayer) {
        SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(serverPlayer);
        if (armor.getArmor() <= 0 && armor.timedArmorTicks <= 0) {
            return;
        }
        armor.init();
    }

    @Override
    public Component getName(ItemStack stack) {
        syncModelData(stack);
        return Component.translatable("item.qihai.employee_card.named", getLevel(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents,
            TooltipFlag tooltipFlag) {
        syncModelData(stack);
        tooltipComponents.add(Component.translatable(
                "item.qihai.employee_card.level_line", getLevel(stack), MAX_LEVEL)
                .withStyle(ChatFormatting.GRAY));
        if (canOpenDoors(stack)) {
            tooltipComponents.add(Component.translatable("item.qihai.employee_card.door_hint")
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltipComponents.add(Component.translatable(
                    "item.qihai.employee_card.door_locked_hint", DOOR_OPEN_LEVEL)
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
