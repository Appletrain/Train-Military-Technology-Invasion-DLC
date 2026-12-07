package io.qihai.role;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.client.SREClient;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.entity.player.Player;

/**
 * 员工尸体搜刮的客户端判定（避免在服务端加载 {@link SREClient}）。
 */
@Environment(EnvType.CLIENT)
final class AndersonEmployeeCorpseLootClient {

    private AndersonEmployeeCorpseLootClient() {
    }

    /** 激活后真实身份才是潜伏机器人。 */
    static boolean isActivatedRobot(Player player) {
        return SREClient.gameComponent != null
                && SREClient.gameComponent.isRole(player, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT);
    }
}
