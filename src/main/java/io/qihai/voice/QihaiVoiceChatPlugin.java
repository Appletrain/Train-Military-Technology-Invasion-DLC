package io.qihai.voice;

import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EntitySoundPacketEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.LocationalSoundPacketEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.StaticSoundPacketEvent;
import io.qihai.QihaiMod;
import io.qihai.content.admin.DarkRoomTracker;
import io.qihai.role.lasthope.LastHopeRedemptionHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Simple Voice Chat 钩子：
 * <ul>
 *   <li>小黑屋独立语音频道：屋内互听（无视距离），屋内外互不可闻</li>
 *   <li>希望时刻：「最后的希望」无法说话，仍可听见他人</li>
 * </ul>
 */
public class QihaiVoiceChatPlugin implements VoicechatPlugin {

    @Override
    public String getPluginId() {
        return QihaiMod.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        VoicechatPlugin.super.initialize(api);
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
        registration.registerEvent(EntitySoundPacketEvent.class, this::onEntitySound);
        registration.registerEvent(StaticSoundPacketEvent.class, this::onStaticSound);
        registration.registerEvent(LocationalSoundPacketEvent.class, this::onLocationalSound);
    }

    private void onMicrophone(MicrophonePacketEvent event) {
        VoicechatConnection senderCon = event.getSenderConnection();
        if (senderCon == null || !(senderCon.getPlayer().getPlayer() instanceof ServerPlayer sender)) {
            return;
        }
        // 希望时刻：最后的希望禁麦（不转发），仍可接收他人 Entity/Static/Locational 语音包
        if (LastHopeRedemptionHandler.isActive(sender.getUUID())) {
            event.cancel();
            return;
        }
        if (!DarkRoomTracker.contains(sender)) {
            return;
        }
        // 取消默认近距广播，仅转发给其他小黑屋成员（独立频道）
        event.cancel();
        VoicechatServerApi api = event.getVoicechat();
        for (ServerPlayer other : sender.server.getPlayerList().getPlayers()) {
            if (other.getUUID().equals(sender.getUUID()) || !DarkRoomTracker.contains(other)) {
                continue;
            }
            VoicechatConnection con = api.getConnectionOf(other.getUUID());
            if (con == null || !con.isInstalled() || !con.isConnected()) {
                continue;
            }
            api.sendLocationalSoundPacketTo(con, event.getPacket()
                    .locationalSoundPacketBuilder()
                    .position(api.createPosition(other.getX(), other.getY(), other.getZ()))
                    .distance((float) api.getVoiceChatDistance())
                    .build());
        }
    }

    private void onEntitySound(EntitySoundPacketEvent event) {
        if (shouldIsolate(event.getSenderConnection(), event.getReceiverConnection())) {
            event.cancel();
        }
    }

    private void onStaticSound(StaticSoundPacketEvent event) {
        if (shouldIsolate(event.getSenderConnection(), event.getReceiverConnection())) {
            event.cancel();
        }
    }

    private void onLocationalSound(LocationalSoundPacketEvent event) {
        if (shouldIsolate(event.getSenderConnection(), event.getReceiverConnection())) {
            event.cancel();
        }
    }

    /**
     * 一方在小黑屋、另一方不在时隔离。
     * 双方都在小黑屋时：允许（含本插件自定义转发）；双方都不在：不干预。
     */
    private static boolean shouldIsolate(VoicechatConnection senderCon, VoicechatConnection receiverCon) {
        if (senderCon == null || receiverCon == null) {
            return false;
        }
        if (!(senderCon.getPlayer().getPlayer() instanceof Player sender)) {
            return false;
        }
        if (!(receiverCon.getPlayer().getPlayer() instanceof Player receiver)) {
            return false;
        }
        boolean senderIn = DarkRoomTracker.contains(sender);
        boolean receiverIn = DarkRoomTracker.contains(receiver);
        return senderIn != receiverIn;
    }
}
