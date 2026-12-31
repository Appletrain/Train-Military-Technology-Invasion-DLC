package io.qihai.register;

import io.qihai.QihaiFeatureFlags;
import io.qihai.QihaiMod;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.content.item.HopeJetpackItem;
import io.qihai.content.item.LightEndStayItem;
import io.qihai.content.item.MagazineItem;
import io.qihai.content.item.PistolMagazineItem;
import io.qihai.content.item.SemiAutoRifleMagazineItem;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 创造模式物品栏分类：「七海附属」。
 */
public final class QihaiItemGroups {

    public static final ResourceKey<CreativeModeTab> QIHAI_GROUP = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "qihai"));

    private QihaiItemGroups() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, QIHAI_GROUP, FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.qihai.qihai"))
                .icon(() -> {
                    Item icon = QihaiItems.QIHAI_GROUP_ICON;
                    return new ItemStack(icon != null ? icon : Items.CHEST);
                })
                .displayItems((params, output) -> {
                    for (int level = 1; level <= EmployeeCardItem.MAX_LEVEL; level++) {
                        output.accept(EmployeeCardItem.create(level));
                    }
                    accept(output, QihaiItems.SEMI_AUTO_PISTOL);
                    accept(output, QihaiItems.SEMI_AUTO_PISTOL_MK2);
                    accept(output, QihaiItems.SEMI_AUTO_PISTOL_MK3);
                    accept(output, QihaiItems.MECHANICAL_RIFLE);
                    accept(output, QihaiItems.MECHANICAL_RIFLE_MK2);
                    accept(output, QihaiItems.SEMI_AUTO_RIFLE);
                    accept(output, QihaiItems.SEMI_AUTO_RIFLE_MK2);
                    if (QihaiItems.MAGAZINE != null) {
                        output.accept(MagazineItem.createFull());
                    }
                    if (QihaiItems.SEMI_AUTO_RIFLE_MAGAZINE != null) {
                        output.accept(SemiAutoRifleMagazineItem.createFull());
                    }
                    if (QihaiItems.PISTOL_MAGAZINE != null) {
                        output.accept(PistolMagazineItem.createFull());
                    }
                    accept(output, QihaiItems.ADMIN_PANEL);
                    accept(output, QihaiItems.TRAINING_GROUND_EDIT);
                    accept(output, QihaiItems.TRACK_MOVE);
                    if (QihaiFeatureFlags.isExperimentalEnabled()) {
                        accept(output, QihaiItems.LIGHT_INFANTRY_RPG);
                        accept(output, QihaiItems.HEAVY_INFANTRY_RPG);
                    }
                    accept(output, QihaiItems.HOPE_BLADE);
                    accept(output, QihaiItems.HOPE_CROWBAR);
                    if (QihaiItems.LIGHT_END_STAY != null) {
                        output.accept(LightEndStayItem.createLoadedStack());
                    }
                    accept(output, QihaiItems.DAWN_RAY);
                    if (QihaiItems.HOPE_JETPACK != null) {
                        output.accept(HopeJetpackItem.createStack());
                    }
                    accept(output, QihaiItems.CIGARETTE);
                    accept(output, QihaiItems.CIGAR);
                })
                .build());
        QihaiMod.LOGGER.info("Registered creative tab: {}", QIHAI_GROUP.location());
    }

    private static void accept(CreativeModeTab.Output output, Item item) {
        if (item != null) {
            output.accept(new ItemStack(item));
        }
    }
}
