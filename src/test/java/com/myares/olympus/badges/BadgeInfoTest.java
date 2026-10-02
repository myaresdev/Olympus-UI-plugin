package com.myares.olympus.badges;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class BadgeInfoTest {
    @Test
    public void rarityFollowsTheOfficialThresholds() {
        assertEquals(BadgeInfo.RARITY_UNIQUE, BadgeInfo.rarityOf(0));
        assertEquals(BadgeInfo.RARITY_UNIQUE, BadgeInfo.rarityOf(1));
        assertEquals(BadgeInfo.RARITY_LEGENDARY, BadgeInfo.rarityOf(3));
        assertEquals(BadgeInfo.RARITY_EPIC, BadgeInfo.rarityOf(10));
        assertEquals(BadgeInfo.RARITY_RARE, BadgeInfo.rarityOf(50));
        assertEquals(BadgeInfo.RARITY_UNCOMMON, BadgeInfo.rarityOf(200));
        assertEquals(BadgeInfo.RARITY_COMMON, BadgeInfo.rarityOf(201));
    }
}
