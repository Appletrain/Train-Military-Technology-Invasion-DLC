package io.qihai.content.item;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.register.QihaiItems;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Unbreakable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 希望喷气背包 — 空中图发放；无限耐久；蹲下漂浮等级与飞行员相同（漂浮 V）。
 */
public class HopeJetpackItem extends ArmorItem {

    /** 与飞行员 {@code JetpackItem} 一致：amplifier 4 = 漂浮 V。 */
    public static final int PILOT_LEVITATION_AMPLIFIER = 4;
    public static final String EFFECT_OWNER = "qihai:hope_jetpack";
    private static final int LEVITATION_DURATION = 20 * 60 * 10;

    private static final Map<UUID, Boolean> WAS_SNEAKING = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> WAS_WEARING = new ConcurrentHashMap<>();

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

    public static void clearPlayer(UUID playerId) {
        if (playerId != null) {
            WAS_SNEAKING.remove(playerId);
            WAS_WEARING.remove(playerId);
        }
    }

    public static void clearAll() {
        WAS_SNEAKING.clear();
        WAS_WEARING.clear();
    }

    /** 每 tick（仅服务端）：穿着本背包时蹲下给予飞行员同级漂浮，避免单机客户端/服务端同 UUID 竞态。 */
    public static void tickEffect(Player player) {
        if (!(player instanceof ServerPlayer sp) || sp.level().isClientSide || sp.isSpectator()) {
            return;
        }
        ItemStack chest = sp.getInventory().getArmor(2);
        boolean wearing = QihaiItems.HOPE_JETPACK != null && chest.is(QihaiItems.HOPE_JETPACK);
        UUID id = sp.getUUID();

        if (!wearing) {
            if (Boolean.TRUE.equals(WAS_WEARING.remove(id))) {
                clearLongLevitation(sp);
            }
            WAS_SNEAKING.remove(id);
            return;
        }
        WAS_WEARING.put(id, Boolean.TRUE);

        if (sp.isShiftKeyDown()) {
            MobEffectInstance levitation = sp.getEffect(MobEffects.LEVITATION);
            if (levitation == null
                    || levitation.getAmplifier() != PILOT_LEVITATION_AMPLIFIER
                    || levitation.getDuration() < LEVITATION_DURATION / 2) {
                sp.addEffect(new MobEffectInstance(
                        MobEffects.LEVITATION, LEVITATION_DURATION, PILOT_LEVITATION_AMPLIFIER,
                        false, false, true));
                EffectOwnershipApi.claim(sp, MobEffects.LEVITATION, EFFECT_OWNER);
            }
            WAS_SNEAKING.put(id, Boolean.TRUE);
        } else if (Boolean.TRUE.equals(WAS_SNEAKING.remove(id))) {
            clearLongLevitation(sp);
        }
    }

    private static void clearLongLevitation(ServerPlayer player) {
        EffectOwnershipApi.releaseAndRemoveIfOwned(player, MobEffects.LEVITATION, EFFECT_OWNER);
    }
}
