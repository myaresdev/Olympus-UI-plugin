package com.myares.olympus.badges;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class BadgeInfoTest {
    @Test
    public void rarityFollowsTheOfficialThresholds() {
        assertEquals(BadgeInfo.RARITY_UNIQUE, BadgeInfo.rarityOf(0, 3, 10, 50));
        assertEquals(BadgeInfo.RARITY_UNIQUE, BadgeInfo.rarityOf(1, 3, 10, 50));
        assertEquals(BadgeInfo.RARITY_LEGENDARY, BadgeInfo.rarityOf(3, 3, 10, 50));
        assertEquals(BadgeInfo.RARITY_EPIC, BadgeInfo.rarityOf(10, 3, 10, 50));
        assertEquals(BadgeInfo.RARITY_RARE, BadgeInfo.rarityOf(50, 3, 10, 50));
        assertEquals(BadgeInfo.RARITY_UNCOMMON, BadgeInfo.rarityOf(200, 3, 10, 50));
        assertEquals(BadgeInfo.RARITY_COMMON, BadgeInfo.rarityOf(201, 3, 10, 50));
    }

    @Test
    public void rarityFollowsTheThresholdsOfTheHotel() {
        assertEquals(BadgeInfo.RARITY_LEGENDARY, BadgeInfo.rarityOf(5, 5, 20, 100));
        assertEquals(BadgeInfo.RARITY_EPIC, BadgeInfo.rarityOf(20, 5, 20, 100));
        assertEquals(BadgeInfo.RARITY_RARE, BadgeInfo.rarityOf(100, 5, 20, 100));
        assertEquals(BadgeInfo.RARITY_UNCOMMON, BadgeInfo.rarityOf(101, 5, 20, 100));
    }
}
