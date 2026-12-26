package com.myares.olympus.profile;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings window of the client, described for a site that offers the same choices (RCON
 * "userpreferences"). The site keeps no list of its own: a preference added here shows there. The
 * texts are keys of the client's texts with an English fallback, as in the window. A preference the
 * client keeps in the browser carries its localStorage key: the site reads and writes it there.
 */
public final class UserPreferences {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserPreferences.class);

    public static final String RCON_KEY = "userpreferences";

    static final String TOGGLE = "toggle";
    static final String CHOICE = "choice";
    static final String VOLUME = "volume";
    static final int VOLUME_MAX = 100;

    public static final class Option {
        final int value;
        final String text;
        final String fallback;
        /** JSON the client stores for this option, for a preference kept in the browser. */
        final String stored;

        Option(int value, String text, String fallback, String stored) {
            this.value = value;
            this.text = text;
            this.fallback = fallback;
            this.stored = stored;
        }
    }

    static final class Definition {
        final String group;
        final String key;
        final String kind;
        final String text;
        final String fallback;
        final int standard;
        final List<Option> options;
        final String storage;

        Definition(String group, String key, String kind, String text, String fallback, int standard, List<Option> options, String storage) {
            this.group = group;
            this.key = key;
            this.kind = kind;
            this.text = text;
            this.fallback = fallback;
            this.standard = standard;
            this.options = options;
            this.storage = storage;
        }

        Definition inBrowser(String storage) {
            return new Definition(group, key, kind, text, fallback, standard, options, storage);
        }

        boolean accepts(int value) {
            if (options == null) return true;
            for (Option option : options) if (option.value == value) return true;
            return false;
        }
    }

    static final class Item {
        final String key;
        final String kind;
        final String text;
        final String fallback;
        final int value;
        final List<Option> options;
        final String storage;

        Item(Definition definition, int value) {
            this.key = definition.key;
            this.kind = definition.kind;
            this.text = definition.text;
            this.fallback = definition.fallback;
            this.value = value;
            this.options = definition.options;
            this.storage = definition.storage;
        }
    }

    static final class Group {
        final String key;
        final String text;
        final String fallback;
        final List<Item> preferences = new ArrayList<>();

        Group(String key, String text, String fallback) {
            this.key = key;
            this.text = text;
            this.fallback = fallback;
        }
    }

    static final class Description {
        final List<Group> groups = new ArrayList<>();
    }

    private static Definition toggle(String group, String key, String text, String fallback) {
        return new Definition(group, key, TOGGLE, text, fallback, 0, null, null);
    }

    private static Definition volume(String key, String text, String fallback) {
        return new Definition("audio", key, VOLUME, text, fallback, VOLUME_MAX, null, null);
    }

    private static Definition choice(String group, String key, String text, String fallback, int standard, Option... options) {
        return new Definition(group, key, CHOICE, text, fallback, standard, Collections.unmodifiableList(Arrays.asList(options)), null);
    }

    private static Option option(int value, String text, String fallback) {
        return new Option(value, text, fallback, null);
    }

    private static Option stored(int value, String stored, String text, String fallback) {
        return new Option(value, text, fallback, stored);
    }

    /* The tabs of the window, in its order, under the titles of their headers. */
    private static final String[][] GROUPS = {
            {"audio", "widget.memenu.settings.audio", "Sound settings"},
            {"chat", "widget.memenu.settings.chat", "Chat settings"},
            {"other", "widget.memenu.settings.other", "Other settings"},
            {"catalog", "catalog.title", "Catalog"},
            {"privacy", "purse.settings.game_privacy", "Game privacy"},
    };

    static final List<Definition> DEFINITIONS = Collections.unmodifiableList(Arrays.asList(
            volume("volumeSystem", "widget.memenu.settings.volume.ui", "System"),
            volume("volumeFurni", "widget.memenu.settings.volume.furni", "Furni"),
            volume("volumeTrax", "widget.memenu.settings.volume.trax", "Trax"),
            volume("volumeSoundboard", "widget.memenu.settings.volume.soundboard", "Soundboard"),

            toggle("chat", "oldChat", "memenu.settings.chat.prefer.old.chat", "Prefer old chat"),
            toggle("chat", "chatWindow", "memenu.settings.other.enable.chat.window", "Enable chat window").inBrowser("chatWindowEnabled"),
            choice("chat", "chatMode", "toolbar.chat.settings.mode", "Chat mode", 0,
                    option(0, "navigator.roomsettings.chat.mode.free.flow", "Free flow"),
                    option(1, "navigator.roomsettings.chat.mode.line.by.line", "Line by line")),
            choice("chat", "chatBubbleWidth", "toolbar.chat.settings.bubble_width", "Bubble width", 1,
                    option(0, "navigator.roomsettings.chat.bubbles.width.wide", "Wide"),
                    option(1, "navigator.roomsettings.chat.bubbles.width.normal", "Normal"),
                    option(2, "navigator.roomsettings.chat.bubbles.width.thin", "Thin")),
            choice("chat", "chatScrollSpeed", "toolbar.chat.settings.scroll_speed", "Scroll speed", 1,
                    option(0, "navigator.roomsettings.chat.speed.fast", "Fast"),
                    option(1, "navigator.roomsettings.chat.speed.normal", "Normal"),
                    option(2, "navigator.roomsettings.chat.speed.slow", "Slow")),

            toggle("other", "ignoreRoomInvites", "memenu.settings.other.ignore.room.invites", "Ignore room invites"),
            toggle("other", "cameraFollowOff", "memenu.settings.other.disable.room.camera.follow", "Don't focus on own avatar"),
            toggle("other", "keyboardMovement", "memenu.settings.other.keyboard.movement", "Move with the arrow keys").inBrowser("keyboardMovement"),
            choice("other", "cameraSpeed", "memenu.settings.other.camera.speed", "Camera speed", 1,
                    stored(0, "24", "memenu.settings.other.camera.speed.slow", "Slow"),
                    stored(1, "12", "memenu.settings.other.camera.speed.normal", "Normal"),
                    stored(2, "6", "memenu.settings.other.camera.speed.fast", "Fast"),
                    stored(3, "2", "memenu.settings.other.camera.speed.instant", "Instant")).inBrowser("cameraMoveSpeed"),
            toggle("other", "wiredWhisperOff", "memenu.settings.wired_whisper_read_disable", "Turn off Wired whispers"),
            choice("other", "friendOnline", "memenu.settings.other.friend.online.notification.title", "Tell me when a friend comes online", 0,
                    option(0, "memenu.settings.other.friend.online.notification.0", "All friends"),
                    option(1, "memenu.settings.other.friend.online.notification.1", "Friends in a relationship only"),
                    option(2, "memenu.settings.other.friend.online.notification.2", "Nobody")),

            toggle("catalog", "placeMultiple", "memenu.settings.other.place.multiple.objects", "Place multiple catalog items").inBrowser("catalogPlaceMultipleObjects"),
            toggle("catalog", "skipConfirmation", "memenu.settings.other.skip.purchase.confirmation", "Skip catalog purchase confirmation").inBrowser("catalogSkipPurchaseConfirmation"),
            new Definition("catalog", "showPrices", TOGGLE, "memenu.settings.other.catalog.show.prices", "Show prices on catalog items", 1, null, "catalogShowTilePrices"),
            choice("catalog", "gridDensity", "memenu.settings.other.catalog.grid.density", "Catalog item size", 1,
                    stored(0, "\"compact\"", "generic.compact", "Compact"),
                    stored(1, "\"standard\"", "generic.standard", "Standard"),
                    stored(2, "\"large\"", "generic.large", "Large")).inBrowser("catalogGridDensity"),

            choice("privacy", "onlineStatus", "settings.privacy.online_status_description", "Who can see your online status", 1,
                    option(1, "settings.privacy.everyone", "Everyone"),
                    option(0, "settings.privacy.noone", "Nobody")),
            new Definition("privacy", "friendsCanFollow", TOGGLE, "settings.privacy.follow_description", "My friends can follow me from one room to another", 1, null, null),
            new Definition("privacy", "friendRequests", TOGGLE, "settings.privacy.friend_requests_description", "Others can send me a friend request", 1, null, null),
            choice("privacy", "profileVisible", "settings.privacy.profile_page_description", "Who can see my profile page", 1,
                    option(1, "settings.privacy.everyone", "Everyone"),
                    option(0, "settings.privacy.noone", "Nobody"))
    ));

    /* The preferences the emulator keeps on HabboStats, with their users_settings column. Inverted: the window asks what is allowed, the column stores what is blocked. */
    private static final String[][] STATS = {
            {"volumeSystem", "volume_system", VOLUME},
            {"volumeFurni", "volume_furni", VOLUME},
            {"volumeTrax", "volume_trax", VOLUME},
            {"oldChat", "old_chat", TOGGLE},
            {"ignoreRoomInvites", "block_roominvites", TOGGLE},
            {"cameraFollowOff", "block_camera_follow", TOGGLE},
            {"friendsCanFollow", "block_following", "inverted"},
            {"friendRequests", "block_friendrequests", "inverted"},
    };

    private UserPreferences() {
    }

    /** The window with the values of one user: `current` holds the ones the hotel keeps, the rest take their default. */
    static Description describe(Map<String, Integer> current) {
        Description description = new Description();

        for (String[] group : GROUPS) {
            Group described = new Group(group[0], group[1], group[2]);

            for (Definition definition : DEFINITIONS) {
                if (!definition.group.equals(group[0])) continue;

                Integer value = definition.storage == null ? current.get(definition.key) : null;
                described.preferences.add(new Item(definition, value == null ? definition.standard : value));
            }

            description.groups.add(described);
        }

        return description;
    }

    /** What of `wanted` the hotel can store: known preferences it keeps itself, within their range. */
    static Map<String, Integer> clean(Map<String, Integer> wanted) {
        Map<String, Integer> values = new LinkedHashMap<>();

        for (Definition definition : DEFINITIONS) {
            Integer value = wanted.get(definition.key);
            if (value == null || definition.storage != null) continue;

            if (definition.kind.equals(VOLUME)) values.put(definition.key, ProfilePrefs.clamp(value, VOLUME_MAX));
            else if (definition.kind.equals(TOGGLE)) values.put(definition.key, value == 0 ? 0 : 1);
            else if (definition.accepts(value)) values.put(definition.key, value);
        }

        return values;
    }

    private static int fromStats(HabboStats stats, String column) {
        switch (column) {
            case "volume_system": return stats.volumeSystem;
            case "volume_furni": return stats.volumeFurni;
            case "volume_trax": return stats.volumeTrax;
            case "old_chat": return stats.preferOldChat ? 1 : 0;
            case "block_roominvites": return stats.blockRoomInvites ? 1 : 0;
            case "block_camera_follow": return stats.blockCameraFollow ? 1 : 0;
            case "block_following": return stats.blockFollowing ? 1 : 0;
            default: return stats.blockFriendRequests ? 1 : 0;
        }
    }

    private static void toStats(HabboStats stats, String column, int stored) {
        switch (column) {
            case "volume_system": stats.volumeSystem = stored; break;
            case "volume_furni": stats.volumeFurni = stored; break;
            case "volume_trax": stats.volumeTrax = stored; break;
            case "old_chat": stats.preferOldChat = stored == 1; break;
            case "block_roominvites": stats.blockRoomInvites = stored == 1; break;
            case "block_camera_follow": stats.blockCameraFollow = stored == 1; break;
            case "block_following": stats.blockFollowing = stored == 1; break;
            default: stats.blockFriendRequests = stored == 1;
        }
    }

    private static int shown(String[] stat, int stored) {
        return stat[2].equals("inverted") ? 1 - stored : stored;
    }

    public static Description of(int userId) {
        Map<String, Integer> current = new LinkedHashMap<>();
        Habbo habbo = Emulator.getGameEnvironment().getHabboManager().getHabbo(userId);

        if (habbo != null) {
            for (String[] stat : STATS) current.put(stat[0], shown(stat, fromStats(habbo.getHabboStats(), stat[1])));
        } else {
            readStored(userId, current);
        }

        ProfilePrefs.Prefs prefs = ProfilePrefs.of(userId);
        current.put("volumeSoundboard", prefs.volumeSoundboard);
        current.put("chatMode", prefs.chatMode);
        current.put("chatBubbleWidth", prefs.chatBubbleWidth);
        current.put("chatScrollSpeed", prefs.chatScrollSpeed);
        current.put("wiredWhisperOff", prefs.wiredWhisperDisabled ? 1 : 0);
        current.put("friendOnline", prefs.onlineIndicatorPreference);
        current.put("onlineStatus", prefs.hideOnline ? 0 : 1);
        current.put("profileVisible", prefs.hideProfile ? 0 : 1);

        return describe(current);
    }

    private static void readStored(int userId, Map<String, Integer> current) {
        StringBuilder columns = new StringBuilder();
        for (String[] stat : STATS) columns.append(columns.length() == 0 ? "" : ", ").append(stat[1]);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT " + columns + " FROM `" + ProfilePrefs.TABLE + "` WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return;

                for (String[] stat : STATS) {
                    int stored = stat[2].equals(VOLUME) ? set.getInt(stat[1]) : ("1".equals(set.getString(stat[1])) ? 1 : 0);
                    current.put(stat[0], shown(stat, stored));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read the settings of user {}", userId, e);
        }
    }

    /** Stores what the site sends. A user in the hotel has it applied at once, and the open client is told. */
    public static void save(int userId, Map<String, Integer> wanted) {
        Map<String, Integer> values = clean(wanted);
        if (values.isEmpty()) return;

        Habbo habbo = Emulator.getGameEnvironment().getHabboManager().getHabbo(userId);

        if (habbo != null) {
            for (String[] stat : STATS) {
                Integer value = values.get(stat[0]);
                if (value != null) toStats(habbo.getHabboStats(), stat[1], shown(stat, value));
            }
            habbo.getHabboStats().run();
        } else {
            writeStored(userId, values);
        }

        ProfilePrefs.Prefs prefs = ProfilePrefs.of(userId);

        if (values.containsKey("volumeSoundboard")) ProfilePrefs.saveSoundboardVolume(userId, values.get("volumeSoundboard"));
        if (values.containsKey("chatMode") || values.containsKey("chatBubbleWidth") || values.containsKey("chatScrollSpeed")) {
            ProfilePrefs.saveChatPreferences(userId, values.getOrDefault("chatMode", prefs.chatMode),
                    values.getOrDefault("chatBubbleWidth", prefs.chatBubbleWidth), values.getOrDefault("chatScrollSpeed", prefs.chatScrollSpeed));
        }
        if (values.containsKey("wiredWhisperOff")) ProfilePrefs.saveWiredWhisperDisabled(userId, values.get("wiredWhisperOff") == 1);
        if (values.containsKey("friendOnline")) ProfilePrefs.saveOnlineIndicator(userId, values.get("friendOnline"));
        if (values.containsKey("onlineStatus") || values.containsKey("profileVisible")) {
            ProfilePrefs.savePrivacy(userId, values.getOrDefault("onlineStatus", prefs.hideOnline ? 0 : 1) == 0,
                    values.getOrDefault("profileVisible", prefs.hideProfile ? 0 : 1) == 0);
        }

        if (habbo != null && habbo.getClient() != null) habbo.getClient().sendResponse(new OlympusMeMenuSettingsComposer(habbo));
    }

    private static void writeStored(int userId, Map<String, Integer> values) {
        StringBuilder assignments = new StringBuilder();
        List<String[]> written = new ArrayList<>();

        for (String[] stat : STATS) {
            if (!values.containsKey(stat[0])) continue;

            assignments.append(written.isEmpty() ? "" : ", ").append(stat[1]).append(" = ?");
            written.add(stat);
        }

        if (written.isEmpty()) return;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE `" + ProfilePrefs.TABLE + "` SET " + assignments + " WHERE user_id = ? LIMIT 1")) {
            int index = 1;

            for (String[] stat : written) {
                int stored = shown(stat, values.get(stat[0]));

                if (stat[2].equals(VOLUME)) statement.setInt(index++, stored);
                else statement.setString(index++, stored == 1 ? "1" : "0");
            }

            statement.setInt(index, userId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save the settings of user " + userId, e);
        }
    }
}
