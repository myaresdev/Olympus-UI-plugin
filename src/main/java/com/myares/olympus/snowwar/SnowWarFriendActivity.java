package com.myares.olympus.snowwar;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.messenger.MessengerBuddy;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboStats;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.friends.FriendNotificationComposer;
import com.myares.olympus.profile.ProfilePrefs;
import com.myares.olympus.profile.UserBlocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * The "is playing a game" token on a friend's tab of the friend bar. Only online friends who
 * still have the player on their own list are told; nothing goes out for a player who hides
 * their online status, and a friend who ignores or blocked the player is skipped.
 */
public final class SnowWarFriendActivity {
    private static final Logger LOGGER = LoggerFactory.getLogger(SnowWarFriendActivity.class);

    public static final String ENABLED = "hotel.friendbar.activity.games";

    /** The game name the client reads as gamecenter.<name>.name. */
    public static final String SNOWSTORM = "snowwar";

    private SnowWarFriendActivity() {
    }

    public static int playingGame(Habbo actor, String gameName) {
        return notifyFriends(actor, FriendNotificationComposer.IS_PLAYING_GAME, gameName);
    }

    public static int finishedGame(Habbo actor, String gameName) {
        return notifyFriends(actor, FriendNotificationComposer.FINISHED_GAME, gameName);
    }

    private static int notifyFriends(Habbo actor, int type, String data) {
        if (data == null || data.isEmpty()) return 0;

        try {
            if (!Emulator.getConfig().getBoolean(ENABLED, true)) return 0;

            List<Habbo> recipients = recipients(actor);
            if (recipients.isEmpty()) return 0;

            ServerMessage message = new FriendNotificationComposer(actor.getHabboInfo().getId(), type, data).compose();
            for (Habbo friend : recipients) friend.getClient().sendResponse(message);
            return recipients.size();
        } catch (RuntimeException e) {
            LOGGER.debug("Olympus UI -> SnowStorm friend bar activity not sent", e);
            return 0;
        }
    }

    private static List<Habbo> recipients(Habbo actor) {
        List<Habbo> recipients = new ArrayList<>();
        if (actor == null || actor.getHabboInfo() == null || actor.getMessenger() == null) return recipients;

        int actorId = actor.getHabboInfo().getId();
        if (ProfilePrefs.of(actorId).hideOnline) return recipients;

        for (MessengerBuddy buddy : actor.getMessenger().getFriends().values()) {
            if (buddy == null || buddy.getId() == actorId) continue;

            Habbo friend = Emulator.getGameEnvironment().getHabboManager().getHabbo(buddy.getId());
            if (friend == null || friend == actor || friend.getClient() == null) continue;
            if (friend.getMessenger() == null || friend.getMessenger().getFriend(actorId) == null) continue;

            HabboStats friendStats = friend.getHabboStats();
            if (friendStats != null && friendStats.userIgnored(actorId)) continue;
            if (UserBlocks.isBlocked(buddy.getId(), actorId)) continue;

            recipients.add(friend);
        }
        return recipients;
    }
}
