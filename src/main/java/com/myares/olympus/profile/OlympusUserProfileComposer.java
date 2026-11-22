package com.myares.olympus.profile;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.gameclients.GameClient;
import com.eu.habbo.habbohotel.guilds.Guild;
import com.eu.habbo.habbohotel.messenger.Messenger;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboInfo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.Outgoing;
import com.myares.olympus.nickicons.NickIcons;
import com.myares.olympus.nickicons.Prefixes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Arcturus' UserProfileComposer plus the trailing blocks the client reads when present: infostand
 * decoration (none here), customization strings (none here), total badges, presence / level and the
 * hidden-profile flag. Every block is appended after the stock payload, so older clients keep working.
 */
public class OlympusUserProfileComposer extends MessageComposer {
    private static final Logger LOGGER = LoggerFactory.getLogger(OlympusUserProfileComposer.class);

    public static final int ONLINE_STATUS_OFFLINE = 0;
    public static final int ONLINE_STATUS_ONLINE = 1;
    public static final int ONLINE_STATUS_HIDDEN = 2;

    private final HabboInfo habboInfo;
    private final Habbo habbo;
    private final GameClient viewer;

    public OlympusUserProfileComposer(HabboInfo habboInfo, GameClient viewer) {
        this.habboInfo = habboInfo;
        this.habbo = null;
        this.viewer = viewer;
    }

    public OlympusUserProfileComposer(Habbo habbo, GameClient viewer) {
        this.habbo = habbo;
        this.habboInfo = habbo.getHabboInfo();
        this.viewer = viewer;
    }

    @Override
    protected ServerMessage composeInternal() {
        if (this.habboInfo == null) return null;

        ProfilePrefs.Prefs prefs = ProfilePrefs.of(this.habboInfo.getId());
        boolean online = this.habboInfo.isOnline();
        boolean ownProfile = this.viewer.getHabbo() != null && this.viewer.getHabbo().getHabboInfo().getId() == this.habboInfo.getId();

        this.response.init(Outgoing.UserProfileComposer);
        this.response.appendInt(this.habboInfo.getId());
        this.response.appendString(this.habboInfo.getUsername());
        this.response.appendString(this.habboInfo.getLook());
        this.response.appendString(this.habboInfo.getMotto());
        this.response.appendString(new SimpleDateFormat("dd-MM-yyyy").format(new Date(this.habboInfo.getAccountCreated() * 1000L)));

        int achievementScore = this.habbo != null ? this.habbo.getHabboStats().getAchievementScore() : this.loadAchievementScore();
        this.response.appendInt(achievementScore);
        this.response.appendInt(Messenger.getFriendCount(this.habboInfo.getId()));
        this.response.appendBoolean(this.viewer.getHabbo().getMessenger().getFriends().containsKey(this.habboInfo.getId()));
        this.response.appendBoolean(Messenger.friendRequested(this.viewer.getHabbo().getHabboInfo().getId(), this.habboInfo.getId()));
        this.response.appendBoolean(online && (!prefs.hideOnline || ownProfile));

        List<Guild> guilds = this.guilds();
        this.response.appendInt(guilds.size());
        for (Guild guild : guilds) {
            this.response.appendInt(guild.getId());
            this.response.appendString(guild.getName());
            this.response.appendString(guild.getBadge());
            this.response.appendString(Emulator.getGameEnvironment().getGuildManager().getSymbolColor(guild.getColorOne()).valueA);
            this.response.appendString(Emulator.getGameEnvironment().getGuildManager().getSymbolColor(guild.getColorTwo()).valueA);
            this.response.appendBoolean(this.habbo != null && guild.getId() == this.habbo.getHabboStats().guild);
            this.response.appendInt(guild.getOwnerId());
            this.response.appendBoolean(guild.getOwnerId() == this.habboInfo.getId());
        }

        this.response.appendInt(Emulator.getIntUnixTimestamp() - this.habboInfo.getLastOnline());
        this.response.appendBoolean(true);

        this.response.appendInt(0); // infostand background
        this.response.appendInt(0); // infostand stand
        this.response.appendInt(0); // infostand overlay
        this.response.appendInt(0); // card background
        NickIcons.UserIcons nickIcons = NickIcons.load(this.habboInfo.getId());
        this.response.appendString(nickIcons.activeIconKey());
        Prefixes.Prefix prefix = Prefixes.active(this.habboInfo.getId());
        this.response.appendString(prefix.text);
        this.response.appendString(prefix.color);
        this.response.appendString(prefix.icon);
        this.response.appendString(prefix.effect);
        this.response.appendString(prefix.font);
        this.response.appendString(nickIcons.displayOrder);
        this.response.appendInt(this.loadTotalBadges());

        this.response.appendInt(onlineStatus(online, prefs.hideOnline, ownProfile));
        UserProfileLevel level = UserProfileLevel.of(achievementScore, Emulator.getConfig().getValue(UserProfileLevel.SETTING, UserProfileLevel.DEFAULT_THRESHOLDS));
        this.response.appendInt(level.level());
        this.response.appendInt(level.nextLevelStart());
        this.response.appendBoolean(prefs.hideProfile);

        return this.response;
    }

    /** 1 online, 0 offline; 2 when the user hides their status and looks at their own profile. Others see a hidden user as offline. */
    static int onlineStatus(boolean online, boolean hideOnline, boolean ownProfile) {
        if (!online) return ONLINE_STATUS_OFFLINE;
        if (!hideOnline) return ONLINE_STATUS_ONLINE;
        return ownProfile ? ONLINE_STATUS_HIDDEN : ONLINE_STATUS_OFFLINE;
    }

    private List<Guild> guilds() {
        if (this.habbo == null) return Emulator.getGameEnvironment().getGuildManager().getGuilds(this.habboInfo.getId());

        List<Guild> guilds = new ArrayList<>();
        List<Integer> toRemove = new ArrayList<>();
        for (int index = this.habbo.getHabboStats().guilds.size(); index > 0; index--) {
            int id = this.habbo.getHabboStats().guilds.get(index - 1);
            if (id == 0) continue;

            Guild guild = Emulator.getGameEnvironment().getGuildManager().getGuild(id);
            if (guild != null) {
                guilds.add(guild);
            } else {
                toRemove.add(id);
            }
        }
        for (int id : toRemove) {
            this.habbo.getHabboStats().removeGuild(id);
        }
        return guilds;
    }

    private int loadAchievementScore() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT achievement_score FROM users_settings WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, this.habboInfo.getId());
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt("achievement_score") : 0;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read achievement score of user " + this.habboInfo.getId(), e);
            return 0;
        }
    }

    private int loadTotalBadges() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(DISTINCT badge_code) FROM users_badges WHERE user_id = ?")) {
            statement.setInt(1, this.habboInfo.getId());
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not count badges of user " + this.habboInfo.getId(), e);
            return 0;
        }
    }
}
