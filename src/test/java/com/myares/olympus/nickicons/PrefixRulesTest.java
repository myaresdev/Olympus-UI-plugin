package com.myares.olympus.nickicons;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PrefixRulesTest {
    private static final List<String> BLOCKED = Arrays.asList("staff", "super mod", " ", null);

    @Test
    public void trimsTheTextAndKeepsAccents() {
        assertEquals("Caffè", PrefixRules.cleanText("  Caffè ", 15));
    }

    @Test
    public void refusesEmptyAndTooLongText() {
        assertNull(PrefixRules.cleanText(null, 15));
        assertNull(PrefixRules.cleanText("   ", 15));
        assertEquals("123456789012345", PrefixRules.cleanText("123456789012345", 15));
        assertNull(PrefixRules.cleanText("1234567890123456", 15));
    }

    @Test
    public void neverAllowsMoreThanTheColumnHolds() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i <= PrefixRules.MAX_TEXT_LENGTH; i++) text.append('a');

        assertNull(PrefixRules.cleanText(text.toString(), 500));
    }

    @Test
    public void refusesMarkupControlAndInvisibleCharacters() {
        assertNull(PrefixRules.cleanText("<b>VIP", 15));
        assertNull(PrefixRules.cleanText("VIP>", 15));
        assertNull(PrefixRules.cleanText("VI\nP", 15));
        assertNull(PrefixRules.cleanText("VI\u200BP", 15));
        assertNull(PrefixRules.cleanText("\u202EVIP", 15));
    }

    @Test
    public void acceptsAnEmojiIconWithJoinersAndNoIcon() {
        assertTrue(PrefixRules.validIcon(""));
        assertTrue(PrefixRules.validIcon("\uD83D\uDC51"));
        assertTrue(PrefixRules.validIcon("\uD83D\uDC69\u200D\uD83D\uDE80"));
    }

    @Test
    public void refusesAnIconThatIsMarkupOrTooLong() {
        assertFalse(PrefixRules.validIcon(null));
        assertFalse(PrefixRules.validIcon("<img>"));
        assertFalse(PrefixRules.validIcon("12345678901234567"));
    }

    @Test
    public void acceptsOneColourOrOnePerCharacter() {
        assertTrue(PrefixRules.validColor("#FFAA00", "VIP"));
        assertTrue(PrefixRules.validColor("#ff0000,#00ff00,#0000ff", "VIP"));
    }

    @Test
    public void refusesMoreColoursThanCharactersAndAnythingThatIsNotHex() {
        assertFalse(PrefixRules.validColor("#FF0000,#00FF00,#0000FF,#FFFFFF", "VIP"));
        assertFalse(PrefixRules.validColor(null, "VIP"));
        assertFalse(PrefixRules.validColor("", "VIP"));
        assertFalse(PrefixRules.validColor("red", "VIP"));
        assertFalse(PrefixRules.validColor("#FFF", "VIP"));
        assertFalse(PrefixRules.validColor("#FF0000,", "VIP"));
        assertFalse(PrefixRules.validColor("#FF0000;background:url(x)", "VIP"));
    }

    @Test
    public void countsAnEmojiInTheTextAsOneCharacter() {
        assertTrue(PrefixRules.validColor("#FF0000,#00FF00", "A\uD83D\uDC51"));
        assertFalse(PrefixRules.validColor("#FF0000,#00FF00,#0000FF", "A\uD83D\uDC51"));
    }

    @Test
    public void findsABlockedWordWhateverTheCaseOrAccents() {
        assertTrue(PrefixRules.containsBlocked("STAFF", BLOCKED));
        assertTrue(PrefixRules.containsBlocked("xStaffx", BLOCKED));
        assertTrue(PrefixRules.containsBlocked("Stàff", BLOCKED));
        assertTrue(PrefixRules.containsBlocked("Ｓｔａｆｆ", BLOCKED));
        assertTrue(PrefixRules.containsBlocked("Super Mod", BLOCKED));
    }

    @Test
    public void letsOtherTextThrough() {
        assertFalse(PrefixRules.containsBlocked("VIP", BLOCKED));
        assertFalse(PrefixRules.containsBlocked("Staf", BLOCKED));
        assertFalse(PrefixRules.containsBlocked("Staff", Collections.<String>emptyList()));
    }

    @Test
    public void readsTheBlacklistSetting() {
        assertEquals(Arrays.asList("admin", "super mod"), PrefixRules.parseBlacklist(" admin ;; super mod;"));
        assertTrue(PrefixRules.parseBlacklist(null).isEmpty());
        assertTrue(PrefixRules.parseBlacklist("").isEmpty());
    }

    @Test
    public void knowsTheEffectsAndFontsTheClientOffers() {
        assertTrue(PrefixRules.EFFECTS.contains(""));
        assertTrue(PrefixRules.EFFECTS.contains("rainbow"));
        assertFalse(PrefixRules.EFFECTS.contains("Rainbow"));
        assertEquals(22, PrefixRules.EFFECTS.size());
        assertTrue(PrefixRules.FONTS.contains(""));
        assertTrue(PrefixRules.FONTS.contains("vampiro"));
        assertFalse(PrefixRules.FONTS.contains("comic"));
    }
}
