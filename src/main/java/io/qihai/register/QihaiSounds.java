package io.qihai.register;

import dev.doctor4t.ratatouille.util.registrar.SoundEventRegistrar;
import io.qihai.QihaiMod;
import net.minecraft.sounds.SoundEvent;

/**
 * QiHai 音效注册。
 */
public final class QihaiSounds {

    public static final SoundEventRegistrar REGISTRAR = new SoundEventRegistrar(QihaiMod.MOD_ID);

    /** 「希望时刻」BGM（伊吹藍-得田真裕）。 */
    public static final SoundEvent HOPE_MOMENT = REGISTRAR.create("hope_moment");

    private QihaiSounds() {
    }

    public static void register() {
        REGISTRAR.registerEntries();
        QihaiMod.LOGGER.info("Registered QiHai sounds");
    }
}
