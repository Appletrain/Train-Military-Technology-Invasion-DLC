package io.qihai.content.entity;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import io.qihai.QihaiMod;
import net.minecraft.resources.ResourceLocation;

/** 训练人偶默认皮肤与 GameProfile 标记。 */
public final class TrainingDummySkin {

    public static final String DEFAULT_NAME = "training dummy";
    public static final String PROFILE_PROPERTY = "qihai_training_dummy";
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "textures/entity/training_dummy.png");

    private TrainingDummySkin() {
    }

    public static void markProfile(GameProfile profile) {
        if (profile == null) {
            return;
        }
        profile.getProperties().put(PROFILE_PROPERTY, new Property(PROFILE_PROPERTY, "1"));
    }

    public static boolean isMarked(GameProfile profile) {
        return profile != null && profile.getProperties().containsKey(PROFILE_PROPERTY);
    }
}
