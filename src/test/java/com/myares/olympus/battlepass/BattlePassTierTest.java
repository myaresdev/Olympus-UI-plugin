package com.myares.olympus.battlepass;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BattlePassTierTest {
    private static BattlePassTier tier(String rewardType, String data) {
        return new BattlePassTier(1, 1, false, 100, rewardType, 1, 0, data);
    }

    @Test
    public void aFurniRewardNeedsItsBaseItem() {
        assertTrue(tier(BattlePassTier.REWARD_FURNI, "throne").isDeliverable(true));
        assertFalse(tier(BattlePassTier.REWARD_FURNI, "no_such_furni").isDeliverable(false));
    }

    @Test
    public void theOtherRewardsDoNotDependOnAFurni() {
        assertTrue(tier(BattlePassTier.REWARD_CREDITS, "").isDeliverable(false));
        assertTrue(tier(BattlePassTier.REWARD_BADGE, "ACH_Test1").isDeliverable(false));
    }

    @Test
    public void anUnknownRewardTypeIsNeverHandedOut() {
        assertFalse(tier("diamonds", "").isDeliverable(true));
    }
}
