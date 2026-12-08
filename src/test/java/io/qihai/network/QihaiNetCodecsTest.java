package io.qihai.network;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QihaiNetCodecsTest {

    @Test
    void negativeListSizeThrowsDecoderExceptionWithoutOom() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeVarInt(-1);
            assertThrows(
                    DecoderException.class,
                    () -> QihaiNetCodecs.readBoundedList(buf, 64, FriendlyByteBuf::readVarInt));
        } finally {
            buf.release();
        }
    }

    @Test
    void listSizeExceedingMaxThrowsDecoderException() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeVarInt(65);
            buf.writeZero(128);
            assertThrows(
                    DecoderException.class,
                    () -> QihaiNetCodecs.readBoundedList(buf, 64, FriendlyByteBuf::readByte));
        } finally {
            buf.release();
        }
    }

    @Test
    void truncatedPayloadWithCountExceedingReadableBytesThrowsImmediately() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeVarInt(200);
            buf.writeByte(1);
            assertThrows(
                    DecoderException.class,
                    () -> QihaiNetCodecs.readBoundedList(buf, 256, FriendlyByteBuf::readByte));
        } finally {
            buf.release();
        }
    }

    @Test
    void boundedListAndUtfRoundTripAndClampOversizedWrites() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            QihaiNetCodecs.writeBoundedList(
                    buf,
                    List.of("alpha", "beta", "gamma", "delta"),
                    3,
                    (b, s) -> QihaiNetCodecs.writeUtfBounded(b, s, 4));
            List<String> decoded = QihaiNetCodecs.readBoundedList(buf, 3, b -> b.readUtf(4));
            assertEquals(List.of("alph", "beta", "gamm"), decoded);
        } finally {
            buf.release();
        }
    }

    @Test
    void utfDecoderRejectsWireStringsLongerThanMax() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeUtf("0123456789ABCDEF", 32);
            assertThrows(DecoderException.class, () -> QihaiNetCodecs.utf(8).decode(buf));
        } finally {
            buf.release();
        }
    }
}
