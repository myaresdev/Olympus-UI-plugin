package com.myares.olympus.infostand;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class InfostandDecorationTest {
    @Test
    public void negativeIdsFromAMalformedPacketBecomeDefault() {
        InfostandDecoration.Decoration decoration = new InfostandDecoration.Decoration(-1, 3, -7, 0, 0);

        assertEquals(0, decoration.background);
        assertEquals(3, decoration.stand);
        assertEquals(0, decoration.overlay);
    }

    @Test
    public void onlyAllZeroIsDefault() {
        assertTrue(InfostandDecoration.NONE.isDefault());
        assertTrue(new InfostandDecoration.Decoration(0, 0, 0, 0, 0).isDefault());
        assertFalse(new InfostandDecoration.Decoration(0, 0, 8, 0, 0).isDefault());
        assertFalse(new InfostandDecoration.Decoration(0, 0, 0, 0, 2).isDefault());
    }
}
