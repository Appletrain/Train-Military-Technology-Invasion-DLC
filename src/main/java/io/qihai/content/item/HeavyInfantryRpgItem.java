package io.qihai.content.item;

import net.minecraft.world.item.Item;

/**
 * QH重型单兵RPG。
 * <p>
 * 建模来源：{@code 绿色炮筒.bbmodel}（见 {@code qihai/models-source/}）；
 * 物品模型 / 射击逻辑稍后由设计者接入。
 */
public class HeavyInfantryRpgItem extends Item {

    public HeavyInfantryRpgItem(Properties properties) {
        super(properties.stacksTo(1));
    }
}
