package io.qihai.client;

import com.mojang.authlib.GameProfile;
import io.qihai.content.entity.TrainingDummySkin;
import net.minecraft.client.resources.PlayerSkin;

/** 客户端：训练人偶固定使用模组内置皮肤。 */
public final class TrainingDummyClientSkin {

    private static final PlayerSkin SKIN = new PlayerSkin(
            TrainingDummySkin.TEXTURE,
            null,
            null,
            null,
            PlayerSkin.Model.WIDE,
            true);

    private TrainingDummyClientSkin() {
    }

    public static boolean isDummy(GameProfile profile) {
        return TrainingDummySkin.isMarked(profile);
    }

    public static PlayerSkin skin() {
        return SKIN;
    }
}
