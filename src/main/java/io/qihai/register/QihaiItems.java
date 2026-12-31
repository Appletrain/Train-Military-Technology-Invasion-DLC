package io.qihai.register;

import io.qihai.QihaiFeatureFlags;
import io.qihai.QihaiMod;
import io.qihai.content.item.AdminPanelItem;
import io.qihai.content.item.CigarItem;
import io.qihai.content.item.CigaretteItem;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.content.item.HeavyInfantryRpgItem;
import io.qihai.content.item.DawnRayItem;
import io.qihai.content.item.HopeBladeItem;
import io.qihai.content.item.HopeCrowbarItem;
import io.qihai.content.item.HopeJetpackItem;
import io.qihai.content.item.LightEndStayItem;
import io.qihai.content.item.LightInfantryRpgItem;
import io.qihai.content.item.MagazineItem;
import io.qihai.content.item.PistolMagazineItem;
import io.qihai.content.item.MechanicalRifleItem;
import io.qihai.content.item.SemiAutoPistolItem;
import io.qihai.content.item.SemiAutoRifleItem;
import io.qihai.content.item.SemiAutoRifleMagazineItem;
import io.qihai.content.item.TrackMoveItem;
import io.qihai.content.item.TrainingGroundEditItem;
import io.wifi.starrailexpress.index.TMMDescItems;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.function.Supplier;

/**
 * QiHai 物品注册。
 */
public final class QihaiItems {

    public static final ResourceLocation EMPLOYEE_CARD_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "employee_card");
    public static final ResourceLocation SEMI_AUTO_PISTOL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_pistol");
    public static final ResourceLocation SEMI_AUTO_PISTOL_MK2_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_pistol_mk2");
    public static final ResourceLocation SEMI_AUTO_PISTOL_MK3_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_pistol_mk3");
    public static final ResourceLocation MECHANICAL_RIFLE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "mechanical_rifle");
    public static final ResourceLocation MECHANICAL_RIFLE_MK2_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "mechanical_rifle_mk2");
    public static final ResourceLocation SEMI_AUTO_RIFLE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_rifle");
    public static final ResourceLocation SEMI_AUTO_RIFLE_MK2_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_rifle_mk2");
    public static final ResourceLocation MAGAZINE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "magazine");
    public static final ResourceLocation PISTOL_MAGAZINE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "pistol_magazine");
    public static final ResourceLocation SEMI_AUTO_RIFLE_MAGAZINE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_rifle_magazine");
    public static final ResourceLocation ADMIN_PANEL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel");
    public static final ResourceLocation TRAINING_GROUND_EDIT_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "training_ground_edit");
    public static final ResourceLocation TRACK_MOVE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "track_move");
    public static final ResourceLocation LIGHT_INFANTRY_RPG_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "light_infantry_rpg");
    public static final ResourceLocation HEAVY_INFANTRY_RPG_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "heavy_infantry_rpg");
    public static final ResourceLocation HOPE_BLADE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "hope_blade");
    public static final ResourceLocation HOPE_CROWBAR_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "hope_crowbar");
    public static final ResourceLocation LIGHT_END_STAY_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "light_end_stay");
    public static final ResourceLocation DAWN_RAY_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "dawn_ray");
    public static final ResourceLocation HOPE_JETPACK_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "hope_jetpack");
    public static final ResourceLocation CIGARETTE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "cigarette");
    public static final ResourceLocation CIGAR_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "cigar");
    public static final ResourceLocation QIHAI_GROUP_ICON_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "qihai_group_icon");

    /** 员工卡 — 安德森员工：升级至 3 级及以上可开门 */
    public static Item EMPLOYEE_CARD;
    /** 半自动手枪 */
    public static Item SEMI_AUTO_PISTOL;
    /** 半自动手枪 QH2 型 — 无射击间隔，不可长按连发 */
    public static Item SEMI_AUTO_PISTOL_MK2;
    /** 半自动手枪 QH3 型 — 射击数据同半自动手枪；按 R 用手枪弹夹换弹，耗时 2 秒 */
    public static Item SEMI_AUTO_PISTOL_MK3;
    /** 机械步枪 — 射程 100；左轮弹道；音量 1/15；25 发；0.1s 间隔；换弹 12s；共算 18 发 */
    public static Item MECHANICAL_RIFLE;
    /** 机械步枪 QH2 型 — 属性与模型同机械步枪 */
    public static Item MECHANICAL_RIFLE_MK2;
    /** 射手步枪 — 狙击枪外观（100 格 / 15 发 / 2s / 换弹 12s / 头50 身35 四肢30） */
    public static Item SEMI_AUTO_RIFLE;
    /** 射手步枪 QH2 型 — 射击数据同射手步枪；按 R 用步枪弹夹换弹，耗时 2 秒 */
    public static Item SEMI_AUTO_RIFLE_MK2;
    /** 弹夹 — 悬停显示剩余弹药；模型为花盆 */
    public static Item MAGAZINE;
    /** 手枪弹夹 — 7 发；右键 15 秒装填；模型为花盆 */
    public static Item PISTOL_MAGAZINE;
    /** 射手步枪弹夹 — 15 发；右键 30 秒装填；模型为花盆 */
    public static Item SEMI_AUTO_RIFLE_MAGAZINE;
    /** 管理面板 — 独立物品；授权玩家可打开界面 / 潜行放置原版讲台（自带书与笔） */
    public static Item ADMIN_PANEL;
    /** 训练场编辑 — 外观木镐；用途待定 */
    public static Item TRAINING_GROUND_EDIT;
    /** 轨道移动 — 外观铁块；蹲下右键训练假人绑定/解绑 */
    public static Item TRACK_MOVE;
    /** QH轻型单兵RPG — 建模稍后接入（源文件 models-source/light_infantry_rpg.bbmodel） */
    public static Item LIGHT_INFANTRY_RPG;
    /** QH重型单兵RPG — 建模稍后接入（源文件 models-source/heavy_infantry_rpg.bbmodel） */
    public static Item HEAVY_INFANTRY_RPG;
    /** 希望之刃 — 最后的希望登场发放；普通刀；不显示蓄力条 */
    public static Item HOPE_BLADE;
    /** 希望撬棍 — 最后的希望登场发放；CD 5s；普通撬门，无特殊效果 */
    public static Item HOPE_CROWBAR;
    /** 光末羁留 — 德林加外观；弹药上限 1，自身击杀后装填 1；无开火范围缓慢 */
    public static Item LIGHT_END_STAY;
    /** 一缕曙光 — 左轮；无 CD；开火销毁；死亡不掉落 */
    public static Item DAWN_RAY;
    /** 希望喷气背包 — 空中图发放；无限耐久；飞行员上升速度 */
    public static Item HOPE_JETPACK;
    /** 香烟 — 耐久 3；右键使用，冷却 5 秒 */
    public static Item CIGARETTE;
    /** 雪茄 — 耐久 6；右键使用，冷却 5 秒，恢复 5 点理智 */
    public static Item CIGAR;
    /** 创造栏「七海附属」图标用物品（不加入分类列表） */
    public static Item QIHAI_GROUP_ICON;

    private QihaiItems() {
    }

    public static void register() {
        EMPLOYEE_CARD = registerIntro(EMPLOYEE_CARD_ID,
                () -> new EmployeeCardItem(new Item.Properties().stacksTo(1)));

        SEMI_AUTO_PISTOL = registerIntro(SEMI_AUTO_PISTOL_ID,
                () -> new SemiAutoPistolItem(new Item.Properties().stacksTo(1)));
        SEMI_AUTO_PISTOL_MK2 = registerIntro(SEMI_AUTO_PISTOL_MK2_ID,
                () -> new SemiAutoPistolItem(new Item.Properties().stacksTo(1)));
        SEMI_AUTO_PISTOL_MK3 = registerIntro(SEMI_AUTO_PISTOL_MK3_ID,
                () -> new SemiAutoPistolItem(new Item.Properties().stacksTo(1)));

        MECHANICAL_RIFLE = registerIntro(MECHANICAL_RIFLE_ID,
                () -> new MechanicalRifleItem(new Item.Properties().stacksTo(1)));
        MECHANICAL_RIFLE_MK2 = registerIntro(MECHANICAL_RIFLE_MK2_ID,
                () -> new MechanicalRifleItem(new Item.Properties().stacksTo(1)));

        SEMI_AUTO_RIFLE = registerIntro(SEMI_AUTO_RIFLE_ID,
                () -> new SemiAutoRifleItem(new Item.Properties().stacksTo(1)));
        SEMI_AUTO_RIFLE_MK2 = registerIntro(SEMI_AUTO_RIFLE_MK2_ID,
                () -> new SemiAutoRifleItem(new Item.Properties().stacksTo(1)));

        MAGAZINE = registerIntro(MAGAZINE_ID,
                () -> new MagazineItem(new Item.Properties().stacksTo(1)));
        PISTOL_MAGAZINE = registerIntro(PISTOL_MAGAZINE_ID,
                () -> new PistolMagazineItem(new Item.Properties().stacksTo(1)));
        SEMI_AUTO_RIFLE_MAGAZINE = registerIntro(SEMI_AUTO_RIFLE_MAGAZINE_ID,
                () -> new SemiAutoRifleMagazineItem(new Item.Properties().stacksTo(1)));

        ADMIN_PANEL = registerIntro(ADMIN_PANEL_ID,
                () -> new AdminPanelItem(new Item.Properties().stacksTo(1)));
        if (ADMIN_PANEL != null) {
            Item.BY_BLOCK.put(Blocks.LECTERN, Items.LECTERN);
        }

        TRAINING_GROUND_EDIT = registerIntro(TRAINING_GROUND_EDIT_ID,
                () -> new TrainingGroundEditItem(new Item.Properties().stacksTo(1)));
        TRACK_MOVE = registerIntro(TRACK_MOVE_ID,
                () -> new TrackMoveItem(new Item.Properties().stacksTo(1)));

        boolean experimental = QihaiFeatureFlags.isExperimentalEnabled();
        LIGHT_INFANTRY_RPG = registerItem(LIGHT_INFANTRY_RPG_ID,
                () -> new LightInfantryRpgItem(new Item.Properties().stacksTo(1)), experimental);
        HEAVY_INFANTRY_RPG = registerItem(HEAVY_INFANTRY_RPG_ID,
                () -> new HeavyInfantryRpgItem(new Item.Properties().stacksTo(1)), experimental);

        HOPE_BLADE = registerIntro(HOPE_BLADE_ID,
                () -> new HopeBladeItem(new Item.Properties().stacksTo(1)));
        HOPE_CROWBAR = registerIntro(HOPE_CROWBAR_ID,
                () -> new HopeCrowbarItem(new Item.Properties().stacksTo(1)));
        LIGHT_END_STAY = registerIntro(LIGHT_END_STAY_ID,
                () -> new LightEndStayItem(new Item.Properties().stacksTo(1)));
        DAWN_RAY = registerIntro(DAWN_RAY_ID,
                () -> new DawnRayItem(new Item.Properties().stacksTo(1)));
        HOPE_JETPACK = registerIntro(HOPE_JETPACK_ID,
                () -> new HopeJetpackItem(ArmorMaterials.IRON, ArmorItem.Type.CHESTPLATE,
                        new Item.Properties().stacksTo(1)));

        CIGARETTE = registerIntro(CIGARETTE_ID,
                () -> new CigaretteItem(new Item.Properties()));
        CIGAR = registerIntro(CIGAR_ID,
                () -> new CigarItem(new Item.Properties()));

        QIHAI_GROUP_ICON = registerItem(QIHAI_GROUP_ICON_ID,
                () -> new Item(new Item.Properties().stacksTo(1)), false);

        logPresence("light_infantry_rpg", LIGHT_INFANTRY_RPG_ID, LIGHT_INFANTRY_RPG);
        logPresence("heavy_infantry_rpg", HEAVY_INFANTRY_RPG_ID, HEAVY_INFANTRY_RPG);
        logPresence("hope_blade", HOPE_BLADE_ID, HOPE_BLADE);
        logPresence("hope_crowbar", HOPE_CROWBAR_ID, HOPE_CROWBAR);
        logPresence("light_end_stay", LIGHT_END_STAY_ID, LIGHT_END_STAY);
        logPresence("dawn_ray", DAWN_RAY_ID, DAWN_RAY);
        logPresence("hope_jetpack", HOPE_JETPACK_ID, HOPE_JETPACK);
        logPresence("cigarette", CIGARETTE_ID, CIGARETTE);
        logPresence("cigar", CIGAR_ID, CIGAR);
    }

    private static Item registerIntro(ResourceLocation id, Supplier<Item> factory) {
        return registerItem(id, factory, true);
    }

    private static Item registerItem(ResourceLocation id, Supplier<Item> factory, boolean intro) {
        Item registered = Registry.register(BuiltInRegistries.ITEM, id, factory.get());
        if (intro) {
            TMMDescItems.introItems.add(registered);
        }
        QihaiMod.LOGGER.info("Registered item: {}", id);
        return registered;
    }

    private static void logPresence(String label, ResourceLocation id, Item item) {
        boolean inRegistry = BuiltInRegistries.ITEM.getOptional(id).isPresent();
        QihaiMod.LOGGER.info(
                "Item presence [{}]: field={} registry={}",
                label,
                item != null,
                inRegistry);
    }
}
