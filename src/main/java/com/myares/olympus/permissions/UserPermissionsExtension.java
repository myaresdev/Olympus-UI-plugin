package com.myares.olympus.permissions;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.permissions.PermissionSetting;
import com.eu.habbo.habbohotel.permissions.Rank;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.Outgoing;
import com.eu.habbo.messages.outgoing.users.UserPermissionsComposer;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageEncoder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Olympus-UI gates its staff UI (mod tools, housekeeping, ...) on the permission map that
 * Arcturus-Morningstar-Extended appends to UserPermissionsComposer; stock 3.5.x only sends
 * club level, rank level and the ambassador flag, so on this emulator every staff button
 * disappears. This outbound handler appends the missing block to that one packet:
 * rank id, name, badge, prefix, prefix colour, then (count, key, value)* for every
 * permission that is not DISALLOWED, with 1 = ALLOWED and 2 = ROOM_OWNER, exactly as
 * the client's UserPermissionsParser reads it.
 */
public final class UserPermissionsExtension extends MessageToMessageEncoder<ServerMessage> {
    /** int club level + int rank level + boolean ambassador. */
    static final int STOCK_BODY_BYTES = 4 + 4 + 1;
    /** int length prefix + short header, written by ServerMessage.init. */
    private static final int FRAME_PREFIX_BYTES = 4 + 2;

    static final int ALLOWED = 1;
    static final int ROOM_OWNER = 2;

    @Override
    protected void encode(ChannelHandlerContext ctx, ServerMessage message, List<Object> out) {
        out.add(extend(message));
    }

    /**
     * Returns the message to send: the original for anything that is not a stock
     * UserPermissionsComposer, otherwise a new message with the same body plus the
     * extension. The original is left untouched, so a packet written twice cannot be
     * extended twice.
     */
    static ServerMessage extend(ServerMessage message) {
        if (message.getHeader() != Outgoing.UserPermissionsComposer || !(message.getComposer() instanceof UserPermissionsComposer)) {
            return message;
        }

        Habbo habbo = ((UserPermissionsComposer) message.getComposer()).getHabbo();
        if (habbo == null || habbo.getHabboInfo() == null || habbo.getHabboInfo().getRank() == null) {
            return message;
        }

        ByteBuf frame = message.get();
        try {
            // A longer body means another plugin already extended it.
            if (frame.readableBytes() != FRAME_PREFIX_BYTES + STOCK_BODY_BYTES) {
                return message;
            }

            byte[] body = new byte[STOCK_BODY_BYTES];
            frame.getBytes(FRAME_PREFIX_BYTES, body);

            ServerMessage extended = new ServerMessage(Outgoing.UserPermissionsComposer);
            extended.appendRawBytes(body);
            Rank rank = habbo.getHabboInfo().getRank();
            appendRank(extended, rank.getId(), rank.getName(), rank.getBadge(), rank.getPrefix(), rank.getPrefixColor(), rank.getPermissions().values());
            extended.setComposer(message.getComposer());
            return extended;
        } finally {
            frame.release();
        }
    }

    static void appendRank(ServerMessage message, int id, String name, String badge, String prefix, String prefixColor, Collection<Permission> permissions) {
        message.appendInt(id);
        message.appendString(name);
        message.appendString(badge);
        message.appendString(prefix);
        message.appendString(prefixColor);

        List<Permission> granted = new ArrayList<Permission>();
        for (Permission permission : permissions) {
            if (permission != null && permission.setting != null && permission.setting != PermissionSetting.DISALLOWED) {
                granted.add(permission);
            }
        }

        message.appendInt(granted.size());
        for (Permission permission : granted) {
            message.appendString(permission.key);
            message.appendInt(permission.setting == PermissionSetting.ALLOWED ? ALLOWED : ROOM_OWNER);
        }
    }
}
