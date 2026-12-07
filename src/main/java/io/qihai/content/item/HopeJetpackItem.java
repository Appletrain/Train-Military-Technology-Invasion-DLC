package io.qihai.content.item;

import io.qihai.register.QihaiItems;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Unbreakable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 希望喷气背包 — 空中图发放；无限耐久；蹲下漂浮等级与飞行员相同（漂浮 V）。
 */
public class HopeJetpackItem extends ArmorItem {

    /** 与飞行员 {@code JetpackItem} 一致：amplifier 4 = 漂浮 V。 */
    public static final int PILOT_LEVITATION_AMPLIFIER = 4;
    private static final int LEVITATION_DURATION = 20 * 60 * 10;

    private static final Map<UUID, Boolean> WAS_SNEAKING = new HashMap<>();
    private static final Map<UUID, Boolean> WAS_WEARING = new HashMap<>();

    public HopeJetpackItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public Holder<SoundEvent> getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_IRON;
    }

    /** 创造栏 / 发放用：无限耐久。 */
    public static ItemStack createStack() {
        ItemStack stack = new ItemStack(QihaiItems.HOPE_JETPACK);
        stack.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        return stack;
    }

    /** 每 tick：穿着本背包时蹲下给予飞行员同级漂浮。 */
    public static void tickEffect(Player player) {
        if (player == null || player.isSpectator()) {
            return;
        }
        ItemStack chest = player.getInventory().getArmor(2);
        boolean wearing = QihaiItems.HOPE_JETPACK != null && chest.is(QihaiItems.HOPE_JETPACK);
        UUID id = player.getUUID();

        if (!wearing) {
            if (WAS_WEARING.getOrDefault(id, false)) {
                clearLongLevitation(player);
            }
            WAS_WEARING.put(id, false);
            WAS_SNEAKING.put(id, false);
            return;
        }
        WAS_WEARING.put(id, true);

        if (player.isShiftKeyDown()) {
            MobEffectInstance levitation = player.getEffect(MobEffects.LEVITATION);
            if (levitation == null
                    || levitation.getAmplifier() != PILOT_LEVITATION_AMPLIFIER
                    || levitation.getDuration() < LEVITATION_DURATION / 2) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.LEVITATION, LEVITATION_DURATION, PILOT_LEVITATION_AMPLIFIER,
                        false, false, true));
            }
            WAS_SNEAKING.put(id, true);
        } else if (WAS_SNEAKING.getOrDefault(id, false)) {
            clearLongLevitation(player);
            WAS_SNEAKING.put(id, false);
        }
    }

    private static void clearLongLevitation(Player player) {
        MobEffectInstance levitation = player.getEffect(MobEffects.LEVITATION);
        if (levitation != null && levitation.getDuration() > 100) {
            player.removeEffect(MobEffects.LEVITATION);
        }
    }
}
