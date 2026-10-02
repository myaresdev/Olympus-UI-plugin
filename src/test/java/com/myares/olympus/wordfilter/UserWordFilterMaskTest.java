package com.myares.olympus.wordfilter;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class UserWordFilterMaskTest {
    @Test
    public void masksEveryOccurrenceIgnoringCase() {
        assertEquals("bobba e bobba, BOBBA!".replace("BOBBA", "bobba"), UserWordFilter.mask(Arrays.asList("pippo"), "Pippo e pippo, PIPPO!"));
    }

    @Test
    public void masksSeveralWordsOfDifferentLength() {
        assertEquals("ciao bobba e bobba", UserWordFilter.mask(Arrays.asList("pluto", "x"), "ciao x e pluto"));
    }

    @Test
    public void returnsTheSameInstanceWhenNothingMatches() {
        String text = "tutto bene";
        assertSame(text, UserWordFilter.mask(Arrays.asList("pippo"), text));
        assertSame(text, UserWordFilter.mask(Collections.<String>emptyList(), text));
    }

    @Test
    public void normalizesTrimAndCaseAndRefusesBlankOrHugeWords() {
        assertEquals("pippo", UserWordFilter.normalize("  PipPo "));
        assertEquals("", UserWordFilter.normalize("   "));
        assertEquals("", UserWordFilter.normalize(null));
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < 70; i++) huge.append('a');
        assertEquals("", UserWordFilter.normalize(huge.toString()));
    }
}
