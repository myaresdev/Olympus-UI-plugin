package com.myares.olympus.nickicons;

import com.eu.habbo.messages.ServerMessage;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class PrefixComposersTest {
    private static final Prefixes.Prefix CUSTOM = new Prefixes.Prefix(12, "Caffè", "#FF0000,#00FF00", "\uD83D\uDC51", "glow", "pixel", "", 0, true, 750, 0, true);
    private static final Prefixes.Prefix BOUGHT = new Prefixes.Prefix(9, "VIP", "#FFC107", "", "gold", "", "VIP", 2, false, 600, 0, false);

    private static String readString(ByteBuf buf) {
        byte[] data = new byte[buf.readShort()];
        buf.readBytes(data);
        return new String(data, StandardCharsets.UTF_8);
    }

    private static ByteBuf body(ServerMessage message, int header) {
        ByteBuf buf = message.get();
        assertEquals(buf.readableBytes() - 4, buf.readInt());
        assertEquals(header, buf.readShort());
        return buf;
    }

    private static void assertLook(ByteBuf buf, Prefixes.Prefix prefix) {
        assertEquals(prefix.id, buf.readInt());
        assertEquals(prefix.text, readString(buf));
        assertEquals(prefix.color, readString(buf));
        assertEquals(prefix.icon, readString(buf));
        assertEquals(prefix.effect, readString(buf));
        assertEquals(prefix.font, readString(buf));
    }

    @Test
    public void aPrefixLookIsIdThenFiveStrings() {
        ServerMessage message = new ServerMessage(Prefixes.PREFIX_RECEIVED);
        Prefixes.writeLook(message, CUSTOM);

        ByteBuf buf = body(message, Prefixes.PREFIX_RECEIVED);
        try {
            assertLook(buf, CUSTOM);
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void noActivePrefixIsIdZeroAndEmptyStrings() {
        ServerMessage message = new ServerMessage(Prefixes.ACTIVE_PREFIX_UPDATED);
        Prefixes.writeLook(message, Prefixes.Prefix.NONE);

        ByteBuf buf = body(message, Prefixes.ACTIVE_PREFIX_UPDATED);
        try {
            assertEquals(0, buf.readInt());
            for (int i = 0; i < 5; i++) assertEquals("", readString(buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void theOwnedListCarriesTheActiveFlag() {
        ServerMessage message = new ServerMessage(NickIcons.USER_PREFIXES);
        UserPrefixesComposer.write(message, Arrays.asList(CUSTOM, BOUGHT));

        ByteBuf buf = body(message, NickIcons.USER_PREFIXES);
        try {
            assertEquals(2, buf.readInt());
            assertLook(buf, CUSTOM);
            assertEquals(1, buf.readInt());
            assertLook(buf, BOUGHT);
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void anEmptyOwnedListIsJustTheCount() {
        ServerMessage message = new ServerMessage(NickIcons.USER_PREFIXES);
        UserPrefixesComposer.write(message, Collections.<Prefixes.Prefix>emptyList());

        ByteBuf buf = body(message, NickIcons.USER_PREFIXES);
        try {
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void theIdentityPayloadWritesIconsThenPricesCatalogAndOwnedPrefixes() {
        List<NickIcons.CatalogIcon> icons = Arrays.asList(
                new NickIcons.CatalogIcon(1, "1", "Stella", 250, 0),
                new NickIcons.CatalogIcon(4, "4", "Corona", 500, 0));
        NickIcons.UserIcons user = new NickIcons.UserIcons(new HashSet<>(Collections.singletonList(4)), 4, "prefix-icon-name");
        PrefixPricing pricing = new PrefixPricing(15, 60, 1, 3, 500, 0, 2, 250, 5);
        List<Prefixes.CatalogPrefix> offers = Arrays.asList(
                new Prefixes.CatalogPrefix(1, "Rookie", "Rookie", "#4CAF50", "", "", "", 150, 0),
                new Prefixes.CatalogPrefix(2, "VIP", "VIP", "#FFC107", "", "gold", "", 600, 0));

        ServerMessage message = new ServerMessage(NickIcons.USER_NICK_ICONS);
        UserNickIconsComposer.write(message, icons, user, pricing, offers, Arrays.asList(CUSTOM, BOUGHT));

        ByteBuf buf = body(message, NickIcons.USER_NICK_ICONS);
        try {
            assertEquals(2, buf.readInt());
            assertEquals("1", readString(buf));
            assertEquals("Stella", readString(buf));
            assertEquals(250, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(1, buf.readInt());
            assertEquals("4", readString(buf));
            assertEquals("Corona", readString(buf));
            assertEquals(500, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(1, buf.readInt());
            assertEquals(1, buf.readInt());
            assertEquals(4, buf.readInt());

            assertEquals("prefix-icon-name", readString(buf));
            assertEquals(15, buf.readInt());
            assertEquals(3, buf.readInt());
            assertEquals(500, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(2, buf.readInt());
            assertEquals(250, buf.readInt());
            assertEquals(5, buf.readInt());

            assertEquals(2, buf.readInt());
            assertEquals(1, buf.readInt());
            assertEquals("Rookie", readString(buf));
            assertEquals("Rookie", readString(buf));
            assertEquals("#4CAF50", readString(buf));
            assertEquals("", readString(buf));
            assertEquals("", readString(buf));
            assertEquals("", readString(buf));
            assertEquals(150, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(2, buf.readInt());
            assertEquals("VIP", readString(buf));
            assertEquals("VIP", readString(buf));
            assertEquals("#FFC107", readString(buf));
            assertEquals("", readString(buf));
            assertEquals("gold", readString(buf));
            assertEquals("", readString(buf));
            assertEquals(600, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(1, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(9, buf.readInt());

            assertEquals(2, buf.readInt());
            assertEquals(12, buf.readInt());
            assertEquals("", readString(buf));
            assertEquals("Caffè", readString(buf));
            assertEquals("#FF0000,#00FF00", readString(buf));
            assertEquals("\uD83D\uDC51", readString(buf));
            assertEquals("glow", readString(buf));
            assertEquals("pixel", readString(buf));
            assertEquals(1, buf.readInt());
            assertEquals(1, buf.readInt());
            assertEquals(750, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(9, buf.readInt());
            assertEquals("VIP", readString(buf));
            assertEquals("VIP", readString(buf));
            assertEquals("#FFC107", readString(buf));
            assertEquals("", readString(buf));
            assertEquals("gold", readString(buf));
            assertEquals("", readString(buf));
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(600, buf.readInt());
            assertEquals(0, buf.readInt());
            assertEquals(2, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void theFirstActiveOwnedPrefixIsTheOneWorn() {
        assertEquals(12, Prefixes.active(Arrays.asList(BOUGHT, CUSTOM)).id);
        assertEquals(0, Prefixes.active(Collections.singletonList(BOUGHT)).id);
    }
}
