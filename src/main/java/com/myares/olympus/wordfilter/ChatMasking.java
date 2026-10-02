package com.myares.olympus.wordfilter;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.rooms.users.RoomUserShoutComposer;
import com.eu.habbo.messages.outgoing.rooms.users.RoomUserTalkComposer;
import com.eu.habbo.messages.outgoing.rooms.users.RoomUserWhisperComposer;
import io.netty.buffer.ByteBuf;

import java.util.List;

/**
 * Room.talk composes one chat packet and sends it to every Habbo in range, so the only per-recipient
 * hook is OutgoingPacketEvent. The packet is int roomUnitId, string message, then the fields the
 * filter does not touch (emotion, bubble, links, tracking id), copied byte for byte.
 */
public final class ChatMasking {
    private static final int LENGTH_PREFIX_AND_HEADER = 4 + 2;

    private ChatMasking() {
    }

    public static boolean isChatPacket(MessageComposer composer) {
        return composer instanceof RoomUserTalkComposer || composer instanceof RoomUserShoutComposer || composer instanceof RoomUserWhisperComposer;
    }

    /** The masked copy for {@code recipient}, or {@code null} when the packet can go out unchanged. */
    public static ServerMessage maskFor(Habbo recipient, MessageComposer composer, ServerMessage original) {
        if (recipient == null || original == null || !isChatPacket(composer)) return null;

        int userId = recipient.getHabboInfo().getId();
        if (!UserWordFilter.hasWords(userId)) return null;

        return rewrite(original, UserWordFilter.of(userId));
    }

    static ServerMessage rewrite(ServerMessage original, List<String> words) {
        ByteBuf buffer = original.get();
        try {
            buffer.readerIndex(LENGTH_PREFIX_AND_HEADER);
            int roomUnitId = buffer.readInt();
            int length = buffer.readShort() & 0xFFFF;
            byte[] raw = new byte[length];
            buffer.readBytes(raw);
            String message = new String(raw); // ServerMessage.appendString uses the platform charset too

            String masked = UserWordFilter.mask(words, message);
            if (masked.equals(message)) return null;

            byte[] rest = new byte[buffer.readableBytes()];
            buffer.readBytes(rest);

            ServerMessage copy = new ServerMessage(original.getHeader());
            copy.appendInt(roomUnitId);
            copy.appendString(masked);
            copy.appendRawBytes(rest);
            return copy;
        } finally {
            buffer.release();
        }
    }
}
