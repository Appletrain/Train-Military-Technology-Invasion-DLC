package io.qihai.register;

import io.qihai.QihaiMod;
import io.qihai.content.entity.OlderTrapEntity;
import io.qihai.content.entity.TrainingDummyEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * QiHai 实体注册。
 */
public final class QihaiEntities {

    public static EntityType<TrainingDummyEntity> TRAINING_DUMMY;
    /** 「更老的设陷者」地面陷阱。 */
    public static EntityType<OlderTrapEntity> OLDER_TRAP;

    private QihaiEntities() {
    }

    @SuppressWarnings("deprecation")
    public static void register() {
        TRAINING_DUMMY = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "training_dummy"),
                FabricEntityTypeBuilder
                        .<TrainingDummyEntity>create(MobCategory.MISC, TrainingDummyEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.8F).withEyeHeight(1.62F))
                        .trackRangeBlocks(64)
                        .trackedUpdateRate(2)
                        .build());
        FabricDefaultAttributeRegistry.register(TRAINING_DUMMY, TrainingDummyEntity.createAttributes());
        QihaiMod.LOGGER.info("Registered entity: qihai:training_dummy");

        OLDER_TRAP = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "older_trap"),
                FabricEntityTypeBuilder
                        .<OlderTrapEntity>create(MobCategory.MISC, OlderTrapEntity::new)
                        .dimensions(EntityDimensions.fixed(0.8F, 0.1F))
                        .trackRangeBlocks(48)
                        .trackedUpdateRate(20)
                        .build());
        QihaiMod.LOGGER.info("Registered entity: qihai:older_trap");
    }
}
