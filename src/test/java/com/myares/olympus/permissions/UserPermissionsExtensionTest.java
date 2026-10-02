package com.myares.olympus.permissions;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.permissions.PermissionSetting;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.Outgoing;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class UserPermissionsExtensionTest {
    private static String readString(ByteBuf buf) {
        byte[] data = new byte[buf.readShort()];
        buf.readBytes(data);
        return new String(data, StandardCharsets.UTF_8);
    }

    @Test
    public void appendsRankMetadataThenOnlyTheGrantedPermissionsInParserOrder() {
        ServerMessage message = new ServerMessage(Outgoing.UserPermissionsComposer);
        message.appendInt(0);
        message.appendInt(7);
        message.appendBoolean(false);

        UserPermissionsExtension.appendRank(message, 7, "Administrator", "ADM", "[ADM]", null, Arrays.asList(
                new Permission("acc_supporttool", PermissionSetting.ALLOWED),
                new Permission("acc_anyroomowner", PermissionSetting.DISALLOWED),
                new Permission("acc_placefurni", PermissionSetting.ROOM_OWNER),
                new Permission("acc_housekeeping", PermissionSetting.ALLOWED)));

        ByteBuf buf = message.get();
        try {
            assertEquals(buf.readableBytes() - 4, buf.readInt());
            assertEquals(Outgoing.UserPermissionsComposer, buf.readShort());
            assertEquals(0, buf.readInt());
            assertEquals(7, buf.readInt());
            assertEquals(false, buf.readBoolean());

            assertEquals(7, buf.readInt());
            assertEquals("Administrator", readString(buf));
            assertEquals("ADM", readString(buf));
            assertEquals("[ADM]", readString(buf));
            assertEquals("", readString(buf));

            assertEquals(3, buf.readInt());
            assertEquals("acc_supporttool", readString(buf));
            assertEquals(UserPermissionsExtension.ALLOWED, buf.readInt());
            assertEquals("acc_placefurni", readString(buf));
            assertEquals(UserPermissionsExtension.ROOM_OWNER, buf.readInt());
            assertEquals("acc_housekeeping", readString(buf));
            assertEquals(UserPermissionsExtension.ALLOWED, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void leavesOtherPacketsAndHandBuiltPermissionPacketsAlone() {
        ServerMessage other = new ServerMessage(Outgoing.UserPermissionsComposer + 1);
        assertSame(other, UserPermissionsExtension.extend(other));

        ServerMessage withoutComposer = new ServerMessage(Outgoing.UserPermissionsComposer);
        withoutComposer.appendInt(0);
        withoutComposer.appendInt(1);
        withoutComposer.appendBoolean(false);
        assertSame(withoutComposer, UserPermissionsExtension.extend(withoutComposer));
    }
}
