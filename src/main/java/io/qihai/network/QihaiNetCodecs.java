package io.qihai.network;

import com.habitrain.core.api.role.v2.C2SValidationGuards;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Shared bounded {@link FriendlyByteBuf} codecs and server-side C2S rate-limit helpers.
 */
public final class QihaiNetCodecs {

    public static final int MAX_NAME_LEN = 64;
    public static final int MAX_ID_LEN = 128;
    public static final int MAX_TEXT_LEN = 256;
    public static final int MAX_SMALL_LIST = 64;
    public static final int MAX_AUDIT_ARGS = 16;
    public static final int MAX_AUDIT_LIST = 160;
    public static final int MAX_PLAYER_LIST = 256;

    public static final StreamCodec<FriendlyByteBuf, String> NAME_UTF = utf(MAX_NAME_LEN);
    public static final StreamCodec<FriendlyByteBuf, String> ID_UTF = utf(MAX_ID_LEN);
    public static final StreamCodec<FriendlyByteBuf, String> TEXT_UTF = utf(MAX_TEXT_LEN);

    private QihaiNetCodecs() {
    }

    public static StreamCodec<FriendlyByteBuf, String> utf(int maxLen) {
        return StreamCodec.of(
                (buf, value) -> writeUtfBounded(buf, value, maxLen),
                buf -> buf.readUtf(maxLen));
    }

    public static void writeUtfBounded(FriendlyByteBuf buf, @Nullable String value, int maxLen) {
        String safe = value == null ? "" : value;
        if (safe.length() > maxLen) {
            safe = safe.substring(0, maxLen);
        }
        buf.writeUtf(safe, maxLen);
    }

    public static <T> List<T> readBoundedList(
            FriendlyByteBuf buf, int maxSize, Function<FriendlyByteBuf, T> reader) {
        int size = buf.readVarInt();
        if (size < 0 || size > maxSize || size > buf.readableBytes()) {
            throw new DecoderException("QiHai payload list size out of bounds: " + size + " (max " + maxSize + ")");
        }
        List<T> list = new ArrayList<>(Math.min(size, 64));
        for (int i = 0; i < size; i++) {
            list.add(reader.apply(buf));
        }
        return list;
    }

    public static <T> void writeBoundedList(
            FriendlyByteBuf buf, @Nullable List<T> items, int maxSize, BiConsumer<FriendlyByteBuf, T> writer) {
        if (items == null || items.isEmpty()) {
            buf.writeVarInt(0);
            return;
        }
        int count = Math.min(items.size(), maxSize);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            writer.accept(buf, items.get(i));
        }
    }

    public static boolean allowRateLimited(@Nullable ServerPlayer player, String channel, long minIntervalMs) {
        if (player == null) {
            return false;
        }
        return C2SValidationGuards.allowRateLimited(player.getUUID(), "qihai:" + channel, minIntervalMs);
    }
}
