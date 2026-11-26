package com.myares.olympus.hotelview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.google.gson.JsonParser;
import org.junit.Test;

public class HotelViewLandingGoalTest {
    @Test
    public void aGoalNeedsAMetricAndATarget() {
        assertNotNull(HotelViewLanding.getGoal("{\"goal\":{\"metric\":\"respects\",\"target\":10}}"));
        assertNull(HotelViewLanding.getGoal("{\"goal\":{\"metric\":\"respects\"}}"));
        assertNull(HotelViewLanding.getGoal("{\"goal\":{\"target\":10}}"));
        assertNull(HotelViewLanding.getGoal("not json"));
    }

    /* A saved config with a metric of the wrong type used to throw out of reload() and freeze the landing. */
    @Test
    public void aMetricOfTheWrongTypeIsNoGoal() {
        assertNull(HotelViewLanding.getGoal("{\"goal\":{\"metric\":{},\"target\":10}}"));
        assertNull(HotelViewLanding.getGoal("{\"goal\":{\"metric\":[\"respects\"],\"target\":10}}"));
    }

    @Test
    public void aFieldOfTheWrongTypeReadsAsEmpty() {
        assertEquals("ACH_1", HotelViewLanding.text(JsonParser.parseString("{\"badgeCode\":\"ACH_1\"}").getAsJsonObject(), "badgeCode"));
        assertEquals("", HotelViewLanding.text(JsonParser.parseString("{\"badgeCode\":{}}").getAsJsonObject(), "badgeCode"));
        assertEquals("", HotelViewLanding.text(JsonParser.parseString("{}").getAsJsonObject(), "badgeCode"));
    }
}
