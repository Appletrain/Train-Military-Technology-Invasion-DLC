package io.qihai.content.item;

import net.minecraft.world.item.Item;

/**
 * QH轻型单兵RPG。
 * <p>
 * 建模来源：{@code 黄色炮筒-带导弹.bbmodel}（见 {@code qihai/models-source/}）；
 * 物品模型 / 射击逻辑稍后由设计者接入。
 */
public class LightInfantryRpgItem extends Item {

    public LightInfantryRpgItem(Properties properties) {
        super(properties.stacksTo(1));
    }
}
