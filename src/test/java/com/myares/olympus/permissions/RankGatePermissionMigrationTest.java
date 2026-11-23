package com.myares.olympus.permissions;

import com.myares.olympus.hotelview.HotelViewLanding;
import com.myares.olympus.nickicons.Prefixes;
import com.myares.olympus.wired.WiredAccess;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RankGatePermissionMigrationTest {
    private static boolean passed(String column, int rankId, String rankName) {
        return RankGatePermissionMigration.passedBefore(column, rankId, rankName, "Founder", 1);
    }

    @Test
    public void theHotelViewEditorStaysWithRankSevenAndUpAndWithTheToolsRank() {
        assertFalse(passed(HotelViewLanding.PERMISSION_EDIT, 6, "Super Mod"));
        assertTrue(passed(HotelViewLanding.PERMISSION_EDIT, 7, "Administrator"));
        assertTrue(passed(HotelViewLanding.PERMISSION_EDIT, 8, "Founder"));
        assertTrue(passed(HotelViewLanding.PERMISSION_EDIT, 3, " founder "));
    }

    @Test
    public void theWiredToolsStayWithTheNamedRankOnly() {
        assertTrue(passed(WiredAccess.PERMISSION_TOOLS, 8, "Founder"));
        assertTrue(passed(WiredAccess.PERMISSION_TOOLS, 2, " FOUNDER"));
        assertFalse(passed(WiredAccess.PERMISSION_TOOLS, 7, "Administrator"));
        assertFalse(passed(WiredAccess.PERMISSION_TOOLS, 9, null));
        assertTrue(RankGatePermissionMigration.passedBefore(WiredAccess.PERMISSION_TOOLS, 7, "Administrator", " administrator ", 1));
        assertFalse(RankGatePermissionMigration.passedBefore(WiredAccess.PERMISSION_TOOLS, 8, "Founder", null, 1));
    }

    @Test
    public void customPrefixesFollowTheOldMinimumRank() {
        assertTrue(passed(Prefixes.PERMISSION_CUSTOM, 1, "Member"));
        assertFalse(RankGatePermissionMigration.passedBefore(Prefixes.PERMISSION_CUSTOM, 3, "X", "Founder", 4));
        assertTrue(RankGatePermissionMigration.passedBefore(Prefixes.PERMISSION_CUSTOM, 4, "Support", "Founder", 4));
    }

    @Test
    public void anUnknownColumnIsGrantedToNobody() {
        assertFalse(passed("acc_something_else", 8, "Founder"));
    }

    @Test
    public void onlyCustomPrefixesAreOpenToRanksCreatedLater() {
        assertTrue(RankGatePermissionMigration.openByDefault(Prefixes.PERMISSION_CUSTOM));
        assertFalse(RankGatePermissionMigration.openByDefault(HotelViewLanding.PERMISSION_EDIT));
        assertFalse(RankGatePermissionMigration.openByDefault(WiredAccess.PERMISSION_TOOLS));
    }

    @Test
    public void anUnreadableMinimumRankFallsBack() {
        assertEquals(4, RankGatePermissionMigration.parseInt(" 4 ", 1));
        assertEquals(1, RankGatePermissionMigration.parseInt("", 1));
        assertEquals(1, RankGatePermissionMigration.parseInt("seven", 1));
    }

    @Test
    public void everyColumnIsADistinctAccPermissionSoRankLoadAndTheClientPickItUp() {
        assertEquals(3, new HashSet<>(Arrays.asList(RankGatePermissionMigration.COLUMNS)).size());

        for (String column : RankGatePermissionMigration.COLUMNS) assertTrue(column, column.startsWith("acc_"));
    }
}
