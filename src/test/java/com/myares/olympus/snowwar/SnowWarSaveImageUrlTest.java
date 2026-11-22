package com.myares.olympus.snowwar;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The ad image URL is written into a space and line separated layout, so it must stay a single token. */
public class SnowWarSaveImageUrlTest {

    @Test
    public void aPlainWebUrlIsKept() {
        assertEquals("https://cdn.test/ads/a.png", SnowWarSaveCommand.safeImageUrl("  https://cdn.test/ads/a.png "));
    }

    @Test
    public void whitespaceOrAControlCharacterInsideIsRefused() {
        assertEquals("", SnowWarSaveCommand.safeImageUrl("https://cdn.test/a.png 1 2 3"));
        assertEquals("", SnowWarSaveCommand.safeImageUrl("https://cdn.test/a\u0007.png"));
        assertEquals("", SnowWarSaveCommand.safeImageUrl("https://cdn.test/a.png\tx"));
    }

    @Test
    public void anythingButHttpOrHttpsIsRefused() {
        assertEquals("", SnowWarSaveCommand.safeImageUrl("javascript:alert(1)"));
        assertEquals("", SnowWarSaveCommand.safeImageUrl("ftp://cdn.test/a.png"));
        assertEquals("", SnowWarSaveCommand.safeImageUrl(null));
        assertEquals("", SnowWarSaveCommand.safeImageUrl("   "));
    }
}
