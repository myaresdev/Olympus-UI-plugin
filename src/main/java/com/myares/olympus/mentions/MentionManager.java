package com.myares.olympus.mentions;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.bots.Bot;
import com.eu.habbo.habbohotel.messenger.MessengerBuddy;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Port of Polaris' MentionManager (habbo_mentions, mentions.* settings, cooldowns).
 * Every mention is stored, so the Mentions window lists @room ones too; the client
 * decides from the room id whether a mention said in front of the target counts on
 * the bell.
 */
public class MentionManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(MentionManager.class);

    public static final int MENTION_RECEIVED = 4801;
    public static final int MENTIONS_LIST = 4802;
    public static final int REQUEST_MENTIONS = 4803;
    public static final int MARK_MENTIONS_READ = 4804;
    public static final int DELETE_MENTION = 4805;

    public static final String PERMISSION_EVERYONE = "acc_mention_everyone";
    public static final String PERMISSION_FRIENDS = "acc_mention_friends";

    private static final int ROOM_NAME_MAX_LENGTH = 64;
    private static final int MESSAGE_MAX_LENGTH = 255;
    private static final long PRUNE_INTERVAL_MS = 5 * 60_000L;
    private static final String TRAILING_PUNCTUATION = ".,!?;:)]}\"'";

    private static volatile MentionManager instance;

    public static MentionManager get() {
        MentionManager current = instance;

        if (current == null) {
            synchronized (MentionManager.class) {
                current = instance;
                if (current == null) {
                    current = new MentionManager();
                    instance = current;
                }
            }
        }

        return current;
    }

    enum BroadcastScope {
        NONE,
        ROOM,
        FRIENDS,
        EVERYONE
    }

    private final MentionPreferences preferences = new MentionPreferences();
    private final ConcurrentHashMap<Integer, Long> cooldowns = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Long> broadcastCooldowns = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Long> requestListCooldowns = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Long> markReadCooldowns = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Long> markAllCooldowns = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Long> deleteCooldowns = new ConcurrentHashMap<>();
    private volatile long lastPrune = System.currentTimeMillis();

    public boolean isEnabled() {
        return Emulator.getConfig().getInt("mentions.enabled", 1) == 1;
    }

    public void forgetPreferences(int userId) {
        this.preferences.forget(userId);
    }

    public void process(Habbo sender, Room room, String message) {
        try {
            if (!this.isEnabled() || sender == null || room == null || message == null) return;
            if (message.isEmpty() || message.indexOf('@') < 0) return;

            int senderId = sender.getHabboInfo().getId();
            long now = System.currentTimeMillis();
            Long last = this.cooldowns.get(senderId);
            if (last != null && (now - last) < Emulator.getConfig().getInt("mentions.cooldown.ms", 3000)) return;

            Set<String> roomAliases = this.aliases("mentions.room.aliases", "room,stanza");
            Set<String> friendsAliases = this.aliases("mentions.friends.aliases", "friends,amici");
            Set<String> everyoneAliases = this.aliases("mentions.everyone.aliases", "all,everyone,tutti");

            BroadcastScope scope = BroadcastScope.NONE;
            LinkedHashSet<String> directTokens = new LinkedHashSet<>();

            for (String token : message.split("\\s+")) {
                if (token.length() < 2 || token.charAt(0) != '@') continue;

                String raw = token.substring(1);
                String alias = trimTrailingPunctuation(raw).toLowerCase();
                BroadcastScope tokenScope = classifyAlias(alias, everyoneAliases, friendsAliases, roomAliases);

                if (tokenScope != BroadcastScope.NONE) {
                    if (tokenScope.ordinal() > scope.ordinal()) scope = tokenScope;
                } else {
                    directTokens.add(raw);
                }
            }

            if (scope == BroadcastScope.EVERYONE && !sender.hasPermission(PERMISSION_EVERYONE)) scope = BroadcastScope.NONE;
            else if (scope == BroadcastScope.FRIENDS && !sender.hasPermission(PERMISSION_FRIENDS)) scope = BroadcastScope.NONE;

            if (scope == BroadcastScope.NONE && directTokens.isEmpty()) return;

            if (scope != BroadcastScope.NONE) {
                Long lastBroadcast = this.broadcastCooldowns.get(senderId);
                if (lastBroadcast != null && (now - lastBroadcast) < Emulator.getConfig().getInt("mentions.room.cooldown.ms", 15000)) return;
            }

            int maxTargets = Math.max(1, Emulator.getConfig().getInt("mentions.max.targets", 50));
            List<Habbo> targets = new ArrayList<>();
            Set<Integer> seen = new HashSet<>();

            switch (scope) {
                case EVERYONE:
                    this.collectEveryoneTargets(senderId, targets, seen, maxTargets);
                    break;
                case FRIENDS:
                    this.collectFriendsTargets(sender, senderId, targets, seen, maxTargets);
                    break;
                case ROOM:
                    this.collectRoomTargets(room, senderId, targets, seen, maxTargets);
                    break;
                default:
                    this.collectDirectTargets(room, senderId, directTokens, targets, seen, maxTargets);
                    break;
            }

            if (targets.isEmpty()) return;

            this.cooldowns.put(senderId, now);
            if (scope != BroadcastScope.NONE) this.broadcastCooldowns.put(senderId, now);
            this.pruneCooldownsIfDue(now);

            int mentionType = scope != BroadcastScope.NONE ? HabboMention.TYPE_BROADCAST : HabboMention.TYPE_DIRECT;
            int timestamp = Emulator.getIntUnixTimestamp();
            String roomName = truncate(room.getName(), ROOM_NAME_MAX_LENGTH);
            String storedMessage = truncate(message, MESSAGE_MAX_LENGTH);

            for (Habbo target : targets) {
                this.deliver(target, sender, room, storedMessage, mentionType, timestamp, roomName);
            }
        } catch (Exception e) {
            LOGGER.error("Olympus UI -> failed to process mentions", e);
        }
    }

    private void deliver(Habbo target, Habbo sender, Room room, String message, int mentionType, int timestamp, String roomName) {
        int targetId = target.getHabboInfo().getId();
        int id = this.store(targetId, sender, room, message, mentionType, timestamp, roomName);

        if (id <= 0) return;

        if (target.getClient() != null) {
            target.getClient().sendResponse(new MentionReceivedComposer(new HabboMention(id, targetId, sender, room, roomName, message, mentionType, timestamp)));
        }
    }

    private int store(int targetId, Habbo sender, Room room, String message, int mentionType, int timestamp, String roomName) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO habbo_mentions (target_user_id, sender_user_id, sender_username, room_id, room_name, message, mention_type, timestamp, `read`) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)",
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, targetId);
            statement.setInt(2, sender.getHabboInfo().getId());
            statement.setString(3, sender.getHabboInfo().getUsername());
            statement.setInt(4, room.getId());
            statement.setString(5, roomName);
            statement.setString(6, message);
            statement.setInt(7, mentionType);
            statement.setInt(8, timestamp);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to store mention", e);
            return 0;
        }
    }

    private void collectDirectTargets(Room room, int senderId, Set<String> tokens, List<Habbo> targets, Set<Integer> seen, int maxTargets) {
        int processed = 0;

        for (String token : tokens) {
            if (processed++ >= maxTargets) break;

            Habbo habbo = this.resolveHabbo(room, token);
            if (habbo == null || habbo.getHabboInfo().getId() == senderId) continue;
            if (!this.acceptsMention(habbo, false)) continue;
            if (seen.add(habbo.getHabboInfo().getId())) targets.add(habbo);
            if (targets.size() >= maxTargets) break;
        }
    }

    private void collectRoomTargets(Room room, int senderId, List<Habbo> targets, Set<Integer> seen, int maxTargets) {
        for (Habbo habbo : room.getHabbos()) {
            if (habbo == null || habbo.getHabboInfo().getId() == senderId) continue;
            if (!this.acceptsMention(habbo, true)) continue;
            if (seen.add(habbo.getHabboInfo().getId())) targets.add(habbo);
            if (targets.size() >= maxTargets) break;
        }
    }

    private void collectFriendsTargets(Habbo sender, int senderId, List<Habbo> targets, Set<Integer> seen, int maxTargets) {
        if (sender.getMessenger() == null) return;

        HabboManager habboManager = Emulator.getGameEnvironment().getHabboManager();

        for (MessengerBuddy buddy : sender.getMessenger().getFriends().values()) {
            if (buddy == null || buddy.getId() == senderId) continue;

            Habbo online = habboManager.getHabbo(buddy.getId());
            if (online == null || !this.acceptsMention(online, true)) continue;
            if (seen.add(buddy.getId())) targets.add(online);
            if (targets.size() >= maxTargets) break;
        }
    }

    private void collectEveryoneTargets(int senderId, List<Habbo> targets, Set<Integer> seen, int maxTargets) {
        for (Habbo habbo : Emulator.getGameEnvironment().getHabboManager().getOnlineHabbos().values()) {
            if (habbo == null || habbo.getHabboInfo().getId() == senderId) continue;
            if (!this.acceptsMention(habbo, true)) continue;
            if (seen.add(habbo.getHabboInfo().getId())) targets.add(habbo);
            if (targets.size() >= maxTargets) break;
        }
    }

    private boolean acceptsMention(Habbo recipient, boolean broadcast) {
        if (recipient == null || recipient.getClient() == null) return false;

        return this.preferences.accepts(recipient.getHabboInfo().getId(), broadcast);
    }

    private Habbo resolveHabbo(Room room, String rawToken) {
        String trimmed = trimTrailingPunctuation(rawToken);

        if (isBotName(room, rawToken) || isBotName(room, trimmed)) return null;

        HabboManager habboManager = Emulator.getGameEnvironment().getHabboManager();
        Habbo habbo = room.getHabbo(rawToken);
        if (habbo == null) habbo = habboManager.getHabbo(rawToken);
        if (habbo == null && !trimmed.isEmpty() && !trimmed.equals(rawToken)) {
            habbo = room.getHabbo(trimmed);
            if (habbo == null) habbo = habboManager.getHabbo(trimmed);
        }

        return habbo;
    }

    private static boolean isBotName(Room room, String token) {
        if (token == null || token.isEmpty()) return false;

        List<Bot> bots = room.getBots(token);

        return bots != null && !bots.isEmpty();
    }

    public List<HabboMention> getMentions(int userId, int limit) {
        List<HabboMention> mentions = new ArrayList<>();
        int rows = limit <= 0 ? 50 : Math.min(limit, 200);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT habbo_mentions.*, users.look AS sender_figure FROM habbo_mentions LEFT JOIN users ON users.id = habbo_mentions.sender_user_id WHERE target_user_id = ? ORDER BY id DESC LIMIT ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, rows);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    mentions.add(new HabboMention(set));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to load mentions", e);
        }

        return mentions;
    }

    public void markRead(int userId, int mode, int mentionId) {
        if (mode != 0 && mode != 1) return;
        if (mode == 1 && mentionId <= 0) return;

        String query = mode == 1
                ? "UPDATE habbo_mentions SET `read` = 1 WHERE target_user_id = ? AND id = ? AND `read` = 0"
                : "UPDATE habbo_mentions SET `read` = 1 WHERE target_user_id = ? AND `read` = 0";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setInt(1, userId);
            if (mode == 1) statement.setInt(2, mentionId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to mark mentions as read", e);
        }
    }

    public void delete(int userId, int mentionId) {
        if (mentionId <= 0) return;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM habbo_mentions WHERE target_user_id = ? AND id = ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, mentionId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to delete mention", e);
        }
    }

    public boolean tryAcquireRequestList(int userId) {
        return this.tryAcquire(this.requestListCooldowns, userId, Emulator.getConfig().getInt("mentions.request.cooldown.ms", 2000));
    }

    public boolean tryAcquireMarkRead(int userId, int mode) {
        if (mode == 1) return this.tryAcquire(this.markReadCooldowns, userId, Emulator.getConfig().getInt("mentions.markread.cooldown.ms", 500));

        return this.tryAcquire(this.markAllCooldowns, userId, Emulator.getConfig().getInt("mentions.markall.cooldown.ms", 5000));
    }

    public boolean tryAcquireDelete(int userId) {
        return this.tryAcquire(this.deleteCooldowns, userId, Emulator.getConfig().getInt("mentions.delete.cooldown.ms", 500));
    }

    private boolean tryAcquire(ConcurrentHashMap<Integer, Long> bucket, int userId, long cooldownMs) {
        long now = System.currentTimeMillis();
        Long last = bucket.get(userId);
        if (last != null && (now - last) < cooldownMs) return false;

        bucket.put(userId, now);
        this.pruneCooldownsIfDue(now);

        return true;
    }

    private void pruneCooldownsIfDue(long now) {
        if (now - this.lastPrune < PRUNE_INTERVAL_MS) return;
        this.lastPrune = now;

        prune(this.cooldowns, now, Emulator.getConfig().getInt("mentions.cooldown.ms", 3000));
        prune(this.broadcastCooldowns, now, Emulator.getConfig().getInt("mentions.room.cooldown.ms", 15000));
        prune(this.requestListCooldowns, now, Emulator.getConfig().getInt("mentions.request.cooldown.ms", 2000));
        prune(this.markReadCooldowns, now, Emulator.getConfig().getInt("mentions.markread.cooldown.ms", 500));
        prune(this.markAllCooldowns, now, Emulator.getConfig().getInt("mentions.markall.cooldown.ms", 5000));
        prune(this.deleteCooldowns, now, Emulator.getConfig().getInt("mentions.delete.cooldown.ms", 500));
    }

    private static void prune(ConcurrentHashMap<Integer, Long> bucket, long now, long windowMs) {
        Iterator<Map.Entry<Integer, Long>> it = bucket.entrySet().iterator();

        while (it.hasNext()) {
            Long value = it.next().getValue();
            if (value == null || (now - value) >= windowMs) it.remove();
        }
    }

    private Set<String> aliases(String configKey, String defaultValue) {
        Set<String> aliases = new HashSet<>();

        for (String alias : Emulator.getConfig().getValue(configKey, defaultValue).split(",")) {
            String trimmed = alias.trim().toLowerCase();
            if (!trimmed.isEmpty()) aliases.add(trimmed);
        }

        return aliases;
    }

    private static BroadcastScope classifyAlias(String alias, Set<String> everyone, Set<String> friends, Set<String> room) {
        if (alias.isEmpty()) return BroadcastScope.NONE;
        if (everyone.contains(alias)) return BroadcastScope.EVERYONE;
        if (friends.contains(alias)) return BroadcastScope.FRIENDS;
        if (room.contains(alias)) return BroadcastScope.ROOM;

        return BroadcastScope.NONE;
    }

    private static String trimTrailingPunctuation(String value) {
        int end = value.length();

        while (end > 0 && TRAILING_PUNCTUATION.indexOf(value.charAt(end - 1)) >= 0) end--;

        return value.substring(0, end);
    }

    private static String truncate(String value, int max) {
        if (value == null) return "";

        return value.length() <= max ? value : value.substring(0, max);
    }
}
