package com.myares.olympus.rooms.ambient;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RoomAmbientTest {
    private static RoomAmbient.Keyframe keyframe(int minute, int color) {
        return new RoomAmbient.Keyframe(minute, new RoomAmbient.Grade(color, 100, 100, 100));
    }

    @Test
    public void clampsEveryGradeValueAndRejectsColoursOutsideRgb() {
        RoomAmbient.Grade grade = new RoomAmbient.Grade(0x1000000, 5, 900, -3);
        assertEquals(RoomAmbient.NEUTRAL_COLOR, grade.color);
        assertEquals(RoomAmbient.MIN_BRIGHTNESS, grade.brightness);
        assertEquals(RoomAmbient.MAX_SATURATION, grade.saturation);
        assertEquals(RoomAmbient.MIN_CONTRAST, grade.contrast);
        assertEquals(RoomAmbient.LAST_MINUTE, keyframe(5000, 0).minute);
        assertEquals(0, keyframe(-1, 0).minute);
    }

    @Test
    public void liftsATintThatWouldBlackTheRoomOutKeepingItsHue() {
        assertEquals(0x4C4C4C, keyframe(0, 0x000000).grade.color);
        assertEquals(0x00004C, keyframe(0, 0x000026).grade.color);
        assertEquals(0x26004C, keyframe(0, 0x130026).grade.color);
        assertEquals(0x00004C, keyframe(0, 0x00004C).grade.color);
        assertEquals(0x202060, keyframe(0, 0x202060).grade.color);
    }

    @Test
    public void sortsKeyframesKeepsOnePerMinuteAndCapsThem() {
        RoomAmbient ambient = new RoomAmbient(7, true, RoomAmbient.MODE_SCHEDULE, RoomAmbient.Grade.NEUTRAL,
                Arrays.asList(keyframe(1200, 0xA1A1A1), keyframe(360, 0xA2A2A2), keyframe(1200, 0xA3A3A3)));
        assertEquals(2, ambient.keyframes.size());
        assertEquals(360, ambient.keyframes.get(0).minute);
        assertEquals(0xA3A3A3, ambient.keyframes.get(1).grade.color);

        List<RoomAmbient.Keyframe> many = new ArrayList<>();
        for (int i = 0; i < 20; i++) many.add(keyframe(i * 60, 0x445566));
        assertEquals(RoomAmbient.MAX_KEYFRAMES,
                new RoomAmbient(7, true, RoomAmbient.MODE_SCHEDULE, RoomAmbient.Grade.NEUTRAL, many).keyframes.size());
    }

    @Test
    public void aCycleWithoutKeyframesFallsBackToTheFixedGrade() {
        RoomAmbient ambient = new RoomAmbient(7, true, RoomAmbient.MODE_SCHEDULE, RoomAmbient.Grade.NEUTRAL,
                Collections.<RoomAmbient.Keyframe>emptyList());
        assertEquals(RoomAmbient.MODE_FIXED, ambient.mode);
        assertEquals(RoomAmbient.MODE_FIXED, new RoomAmbient(7, true, 9, RoomAmbient.Grade.NEUTRAL, null).mode);
    }

    @Test
    public void onlyADisabledUntouchedAmbientIsTheDefault() {
        assertTrue(RoomAmbient.defaults(7).isDefault());
        assertFalse(new RoomAmbient(7, true, RoomAmbient.MODE_FIXED, RoomAmbient.Grade.NEUTRAL, null).isDefault());
        assertFalse(new RoomAmbient(7, false, RoomAmbient.MODE_FIXED, new RoomAmbient.Grade(0x8090FF, 70, 100, 100), null)
                .isDefault());
        assertFalse(new RoomAmbient(7, false, RoomAmbient.MODE_FIXED, RoomAmbient.Grade.NEUTRAL,
                Collections.singletonList(keyframe(0, 0xFFFFFF))).isDefault());
    }

    @Test
    public void keyframesSurviveTheDatabaseRoundTripAndSkipBrokenEntries() {
        RoomAmbient ambient = new RoomAmbient(7, true, RoomAmbient.MODE_SCHEDULE, RoomAmbient.Grade.NEUTRAL,
                Arrays.asList(new RoomAmbient.Keyframe(420, new RoomAmbient.Grade(0xFFC9A3, 95, 110, 100)),
                        new RoomAmbient.Keyframe(1320, new RoomAmbient.Grade(0x6E7FD1, 70, 85, 105))));
        assertEquals("420:16763299:95:110:100;1320:7241681:70:85:105", ambient.encodeKeyframes());

        List<RoomAmbient.Keyframe> decoded = RoomAmbient.decodeKeyframes(ambient.encodeKeyframes() + ";oops;1:2:3");
        assertEquals(2, decoded.size());
        assertEquals(1320, decoded.get(1).minute);
        assertEquals(0x6E7FD1, decoded.get(1).grade.color);
        assertEquals(85, decoded.get(1).grade.saturation);
        assertTrue(RoomAmbient.decodeKeyframes(null).isEmpty());
        assertTrue(RoomAmbient.decodeKeyframes("").isEmpty());
    }
}
