package io.qihai.content.item;

import io.wifi.starrailexpress.content.item.KnifeItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 希望之刃 — 普通刀；不显示蓄力条；刺杀冷却为 0（见 {@link HopeBladeCooldownHandler}）。
 * 刺杀命中玩家后，若光末羁留无弹则装填 1 发（见 {@link HopeBladeCooldownHandler}）。
 */
public class HopeBladeItem extends KnifeItem {

    public HopeBladeItem(Properties properties) {
        super(properties);
    }

    @Override
    public String getItemSkinType() {
        return "knife";
    }

    @Override
    public void inventoryTick(ItemStack itemStack, Level level, Entity entity, int slot, boolean selected) {
        // 不写入 SKIN，避免创造栏取出时多组件触发解码失败
    }
}
