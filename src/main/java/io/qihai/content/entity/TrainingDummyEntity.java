package io.qihai.content.entity;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * 管理面板训练人偶常量与召唤入口（实际运行时实体为 {@link TrainingDummyFakePlayer}，不再向注册表注册冗余 Mob EntityType）。
 */
public final class TrainingDummyEntity {

    /** 原版史蒂夫账号 UUID，客户端用其默认宽型皮肤。 */
    public static final UUID STEVE_UUID = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    public static final int MAX_NAME_LENGTH = 32;
    /** 场上同时存在的人偶数量硬上限，防止无界 FakePlayer 堆积。 */
    public static final int MAX_ACTIVE_DUMMIES = 16;
    /** 只展示并切换玩家快捷栏 9 格。 */
    public static final int HOTBAR_SIZE = 9;
    public static final int SLOTS_PER_PAGE = HOTBAR_SIZE;
    public static final int INV_SIZE = HOTBAR_SIZE;

    private TrainingDummyEntity() {
    }

    public static String sanitizeName(String raw) {
        if (raw == null) {
            return "";
        }
        String name = raw.replace('\n', ' ').replace('\r', ' ').trim();
        if (name.length() > MAX_NAME_LENGTH) {
            name = name.substring(0, MAX_NAME_LENGTH);
        }
        return name;
    }

    /** @return 展示名；失败时返回 {@code null} */
    public static String spawnAt(ServerPlayer player) {
        return TrainingDummyFakePlayer.spawnAt(player);
    }
}

