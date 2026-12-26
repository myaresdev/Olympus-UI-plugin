package com.myares.olympus.profile;

import org.junit.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class UserPreferencesTest {
    private static UserPreferences.Item item(UserPreferences.Description description, String key) {
        for (UserPreferences.Group group : description.groups) {
            for (UserPreferences.Item item : group.preferences) if (item.key.equals(key)) return item;
        }

        throw new AssertionError("no preference " + key);
    }

    @Test
    public void theWindowIsDescribedTabByTabWithTheValuesOfTheUser() {
        Map<String, Integer> current = new HashMap<>();
        current.put("volumeTrax", 35);
        current.put("chatBubbleWidth", 2);

        UserPreferences.Description description = UserPreferences.describe(current);

        assertEquals("audio", description.groups.get(0).key);
        assertEquals("privacy", description.groups.get(description.groups.size() - 1).key);
        assertEquals(35, item(description, "volumeTrax").value);
        assertEquals(2, item(description, "chatBubbleWidth").value);
        assertEquals(UserPreferences.VOLUME_MAX, item(description, "volumeSystem").value);
    }

    @Test
    public void everyPreferenceHasOneKeyAndAChoiceHasItsDefaultAmongTheOptions() {
        Set<String> keys = new HashSet<>();
        int described = 0;

        for (UserPreferences.Group group : UserPreferences.describe(new HashMap<>()).groups) {
            assertFalse(group.key, group.preferences.isEmpty());

            for (UserPreferences.Item item : group.preferences) {
                described++;
                assertTrue(item.key, keys.add(item.key));
                assertFalse(item.key, item.fallback.isEmpty());

                if (!item.kind.equals(UserPreferences.CHOICE)) continue;

                boolean offered = false;
                for (UserPreferences.Option option : item.options) offered |= option.value == item.value;
                assertTrue(item.key, offered);
            }
        }

        assertEquals(UserPreferences.DEFINITIONS.size(), described);
    }

    @Test
    public void aPreferenceOfTheBrowserCarriesItsKeyAndNeverAValueOfTheHotel() {
        Map<String, Integer> current = new HashMap<>();
        current.put("gridDensity", 0);

        UserPreferences.Item density = item(UserPreferences.describe(current), "gridDensity");

        assertEquals("catalogGridDensity", density.storage);
        assertEquals(1, density.value);
        assertEquals("\"standard\"", density.options.get(1).stored);
        assertNull(item(UserPreferences.describe(current), "oldChat").storage);
        assertNotNull(item(UserPreferences.describe(current), "cameraSpeed").options.get(0).stored);
    }

    @Test
    public void onlyWhatTheHotelKeepsIsStoredAndWithinItsRange() {
        Map<String, Integer> wanted = new HashMap<>();
        wanted.put("volumeSystem", 250);
        wanted.put("volumeFurni", -3);
        wanted.put("oldChat", 7);
        wanted.put("chatMode", 1);
        wanted.put("chatScrollSpeed", 9);
        wanted.put("onlineStatus", 0);
        wanted.put("gridDensity", 2);
        wanted.put("somethingElse", 1);

        Map<String, Integer> values = UserPreferences.clean(wanted);

        assertEquals(Integer.valueOf(100), values.get("volumeSystem"));
        assertEquals(Integer.valueOf(0), values.get("volumeFurni"));
        assertEquals(Integer.valueOf(1), values.get("oldChat"));
        assertEquals(Integer.valueOf(1), values.get("chatMode"));
        assertEquals(Integer.valueOf(0), values.get("onlineStatus"));
        assertFalse(values.containsKey("chatScrollSpeed"));
        assertFalse(values.containsKey("gridDensity"));
        assertFalse(values.containsKey("somethingElse"));
        assertEquals(5, values.size());
    }
}
