package com.myares.olympus.wheel;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.Item;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fortune wheel: weighted prize draw with a daily free spin and paid extra spins.
 * Port of the Polaris WheelManager; the packet layout is the one the Olympus client
 * already speaks (headers 9301-9305 in, 9401-9404 out).
 */
public final class WheelManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(WheelManager.class);

    public static final int WHEEL_OPEN = 9301;
    public static final int WHEEL_SPIN = 9302;
    public static final int WHEEL_BUY_SPIN = 9303;
    public static final int WHEEL_ADMIN_GET_PRIZES = 9304;
    public static final int WHEEL_ADMIN_SAVE_PRIZES = 9305;

    public static final int WHEEL_DATA = 9401;
    public static final int WHEEL_RESULT = 9402;
    public static final int WHEEL_RECENT_WINS = 9403;
    public static final int WHEEL_ADMIN_PRIZES = 9404;

    public static final String PERMISSION_ADMIN = "acc_wheeladmin";

    static final String CONFIG_FREE_SPINS = "wheel.free_spins_per_day";
    static final String CONFIG_SPIN_COST = "wheel.spin_cost";
    static final String CONFIG_SPIN_COST_TYPE = "wheel.spin_cost_type";
    static final int DEFAULT_FREE_SPINS = 1;
    static final int DEFAULT_SPIN_COST = 50;
    static final int DEFAULT_SPIN_COST_TYPE = 5;

    public static final Set<String> VALID_PRIZE_TYPES = Set.of("credits", "points", "spin", "item", "badge", "nothing");
    public static final int MAX_PRIZES_PER_SAVE = 64;
    public static final int MAX_STRING_LEN = 64;
    public static final int MAX_PRIZE_AMOUNT = 1_000_000;
    public static final int MAX_ITEM_QUANTITY = 100;
    public static final int MAX_WEIGHT = 1_000_000;
    public static final int MAX_EXTRA_SPINS = 10_000;
    public static final int RECENT_WINS_LIMIT = 50;

    private static final int POINTS_TYPE_CREDITS = -1;
    private static final int SECONDS_PER_DAY = 86400;
    private static final long MIN_SPIN_INTERVAL_MS = 1500L;

    private static volatile WheelManager instance;

    public static WheelManager get() {
        WheelManager current = instance;

        if (current == null) {
            synchronized (WheelManager.class) {
                current = instance;
                if (current == null) {
                    current = new WheelManager();
                    instance = current;
                }
            }
        }

        return current;
    }

    private volatile List<WheelPrize> prizes = Collections.emptyList();
    private volatile int totalWeight = 0;

    private final ConcurrentHashMap<Integer, Long> lastSpinAt = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, WheelUserState> userStateCache = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<WheelRecentWin> recentWins = new CopyOnWriteArrayList<>();

    private WheelManager() {
        reload();
    }

    public void reload() {
        loadPrizes();
        loadRecentWins();
    }

    public List<WheelPrize> getPrizes() {
        return this.prizes;
    }

    public int getSpinCost() {
        return Emulator.getConfig().getInt(CONFIG_SPIN_COST, DEFAULT_SPIN_COST);
    }

    public int getSpinCostType() {
        return Emulator.getConfig().getInt(CONFIG_SPIN_COST_TYPE, DEFAULT_SPIN_COST_TYPE);
    }

    private int freeSpinsPerDay() {
        return Emulator.getConfig().getInt(CONFIG_FREE_SPINS, DEFAULT_FREE_SPINS);
    }

    private static int today() {
        return Emulator.getIntUnixTimestamp() / SECONDS_PER_DAY;
    }

    public void forget(int userId) {
        this.userStateCache.remove(userId);
        this.lastSpinAt.remove(userId);
    }

    private void loadPrizes() {
        List<WheelPrize> loaded = new ArrayList<>();
        int weight = 0;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM `wheel_prizes` WHERE `enabled` = 1 ORDER BY `sort_order` ASC, `id` ASC");
             ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                WheelPrize prize = new WheelPrize(set);
                loaded.add(prize);
                weight += prize.weight;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the fortune wheel prizes", e);
        }

        this.prizes = Collections.unmodifiableList(loaded);
        this.totalWeight = weight;
    }

    private void loadRecentWins() {
        List<WheelRecentWin> loaded = new ArrayList<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT `username`, `look`, `prize_label` FROM `wheel_recent_wins` ORDER BY `id` DESC LIMIT ?")) {
            statement.setInt(1, RECENT_WINS_LIMIT);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    loaded.add(new WheelRecentWin(set.getString("username"), set.getString("look"), set.getString("prize_label")));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the fortune wheel recent wins", e);
        }

        this.recentWins.clear();
        this.recentWins.addAll(loaded);
    }

    public List<WheelRecentWin> getRecentWins() {
        return new ArrayList<>(this.recentWins);
    }

    public synchronized WheelUserState getUserState(int userId) {
        int today = today();
        WheelUserState cached = this.userStateCache.get(userId);

        if (cached != null) {
            if (cached.lastReset != today) {
                cached.freeSpins = freeSpinsPerDay();
                cached.lastReset = today;
                persistUserState(userId, cached);
            }
            return cached;
        }

        WheelUserState state = new WheelUserState();
        boolean exists = false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT `free_spins`, `extra_spins`, `last_reset` FROM `wheel_user_state` WHERE `user_id` = ?")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    state.freeSpins = set.getInt("free_spins");
                    state.extraSpins = set.getInt("extra_spins");
                    state.lastReset = set.getInt("last_reset");
                    exists = true;
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read the wheel state of user {}", userId, e);
        }

        if (!exists || state.lastReset != today) {
            state.freeSpins = freeSpinsPerDay();
            state.lastReset = today;
            persistUserState(userId, state);
        }

        this.userStateCache.put(userId, state);
        return state;
    }

    private void persistUserState(int userId, WheelUserState state) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `wheel_user_state` (`user_id`, `free_spins`, `extra_spins`, `last_reset`) VALUES (?, ?, ?, ?) "
                             + "ON DUPLICATE KEY UPDATE `free_spins` = VALUES(`free_spins`), `extra_spins` = VALUES(`extra_spins`), `last_reset` = VALUES(`last_reset`)")) {
            statement.setInt(1, userId);
            statement.setInt(2, state.freeSpins);
            statement.setInt(3, state.extraSpins);
            statement.setInt(4, state.lastReset);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not persist the wheel state of user {}", userId, e);
        }
    }

    /** Returns the prize won, or null when the user has no spins left, is spamming, or the wheel is empty. */
    public synchronized WheelPrize spin(Habbo habbo) {
        int userId = habbo.getHabboInfo().getId();
        long now = System.currentTimeMillis();
        Long last = this.lastSpinAt.get(userId);

        if (last != null && (now - last) < MIN_SPIN_INTERVAL_MS) return null;

        WheelPrize prize = pickWeighted();
        if (prize == null) return null;

        WheelUserState state = getUserState(userId);

        if (state.freeSpins > 0) {
            state.freeSpins--;
        } else if (state.extraSpins > 0) {
            state.extraSpins--;
        } else {
            return null;
        }

        this.lastSpinAt.put(userId, now);
        giveReward(habbo, prize, state);
        persistUserState(userId, state);
        recordWin(habbo, prize);

        return prize;
    }

    private WheelPrize pickWeighted() {
        List<WheelPrize> list = this.prizes;
        int weight = this.totalWeight;

        if (list.isEmpty() || weight <= 0) return null;

        int roll = ThreadLocalRandom.current().nextInt(weight);
        int acc = 0;

        for (WheelPrize prize : list) {
            acc += prize.weight;
            if (roll < acc) return prize;
        }

        return list.get(list.size() - 1);
    }

    private void giveReward(Habbo habbo, WheelPrize prize, WheelUserState state) {
        int amount = clamp(prize.amount, 0, MAX_PRIZE_AMOUNT);

        switch (prize.type) {
            case "credits":
                if (amount > 0) habbo.giveCredits(amount);
                break;
            case "points":
                if (amount > 0) habbo.givePoints(prize.pointsType, amount);
                break;
            case "spin":
                state.extraSpins += Math.min(amount, Math.max(0, MAX_EXTRA_SPINS - state.extraSpins));
                break;
            case "item":
                giveItem(habbo, prize, Math.min(amount, MAX_ITEM_QUANTITY));
                break;
            case "badge":
                if (!prize.value.isEmpty()) habbo.addBadge(prize.value);
                break;
            default:
                break;
        }
    }

    private void giveItem(Habbo habbo, WheelPrize prize, int quantity) {
        if (quantity <= 0) return;

        int baseId;
        try {
            baseId = Integer.parseInt(prize.value.trim());
        } catch (NumberFormatException e) {
            LOGGER.error("Olympus UI -> wheel prize {} has a non-numeric item id '{}'", prize.id, prize.value);
            return;
        }

        Item base = Emulator.getGameEnvironment().getItemManager().getItem(baseId);

        if (base == null) {
            LOGGER.error("Olympus UI -> wheel prize {} rewards unknown furni {}", prize.id, baseId);
            return;
        }

        for (int i = 0; i < quantity; i++) {
            HabboItem item = Emulator.getGameEnvironment().getItemManager().createItem(habbo.getHabboInfo().getId(), base, 0, 0, "");
            if (item != null) habbo.addFurniture(item);
        }
    }

    private void recordWin(Habbo habbo, WheelPrize prize) {
        WheelRecentWin win = new WheelRecentWin(habbo.getHabboInfo().getUsername(), habbo.getHabboInfo().getLook(), prize.label);

        this.recentWins.add(0, win);
        while (this.recentWins.size() > RECENT_WINS_LIMIT) {
            this.recentWins.remove(this.recentWins.size() - 1);
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO `wheel_recent_wins` (`user_id`, `username`, `look`, `prize_label`, `won_at`) VALUES (?, ?, ?, ?, ?)")) {
                statement.setInt(1, habbo.getHabboInfo().getId());
                statement.setString(2, win.username);
                statement.setString(3, win.look);
                statement.setString(4, win.prizeLabel);
                statement.setInt(5, Emulator.getIntUnixTimestamp());
                statement.executeUpdate();
            }

            try (PreparedStatement trim = connection.prepareStatement(
                    "DELETE FROM `wheel_recent_wins` WHERE `id` < (SELECT `id` FROM (SELECT `id` FROM `wheel_recent_wins` ORDER BY `id` DESC LIMIT 1 OFFSET ?) t)")) {
                trim.setInt(1, RECENT_WINS_LIMIT - 1);
                trim.executeUpdate();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not record the wheel win of user {}", habbo.getHabboInfo().getId(), e);
        }
    }

    public synchronized boolean buySpin(Habbo habbo) {
        int cost = getSpinCost();
        if (cost <= 0) return false;

        int userId = habbo.getHabboInfo().getId();
        WheelUserState state = getUserState(userId);
        if (state.extraSpins >= MAX_EXTRA_SPINS) return false;

        int costType = getSpinCostType();

        if (costType == POINTS_TYPE_CREDITS) {
            if (habbo.getHabboInfo().getCredits() < cost) return false;
            habbo.giveCredits(-cost);
        } else {
            if (habbo.getHabboInfo().getCurrencyAmount(costType) < cost) return false;
            habbo.givePoints(costType, -cost);
        }

        state.extraSpins++;
        persistUserState(userId, state);
        return true;
    }

    /**
     * Saves one prize from the admin editor. id <= 0 inserts, a positive id updates
     * (and re-enables) the row. Returns the effective row id, 0 when the write failed.
     */
    public int savePrize(int id, String type, String value, int amount, int pointsType, int weight, String label, int sortOrder) {
        String safeType = (type != null && VALID_PRIZE_TYPES.contains(type)) ? type : "nothing";
        String safeValue = truncate(value, MAX_STRING_LEN);
        String safeLabel = truncate(label, MAX_STRING_LEN);
        int safeAmount = clamp(amount, 0, MAX_PRIZE_AMOUNT);
        int safeWeight = clamp(weight, 0, MAX_WEIGHT);
        int safeSort = clamp(sortOrder, 0, MAX_PRIZES_PER_SAVE);

        if (id > 0) {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "UPDATE `wheel_prizes` SET `type` = ?, `value` = ?, `amount` = ?, `points_type` = ?, `weight` = ?, `label` = ?, `sort_order` = ?, `enabled` = 1 WHERE `id` = ?")) {
                statement.setString(1, safeType);
                statement.setString(2, safeValue);
                statement.setInt(3, safeAmount);
                statement.setInt(4, pointsType);
                statement.setInt(5, safeWeight);
                statement.setString(6, safeLabel);
                statement.setInt(7, safeSort);
                statement.setInt(8, id);
                statement.executeUpdate();
                return id;
            } catch (SQLException e) {
                LOGGER.error("Olympus UI -> could not update wheel prize {}", id, e);
                return 0;
            }
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `wheel_prizes` (`type`, `value`, `amount`, `points_type`, `weight`, `label`, `enabled`, `sort_order`) VALUES (?, ?, ?, ?, ?, ?, 1, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, safeType);
            statement.setString(2, safeValue);
            statement.setInt(3, safeAmount);
            statement.setInt(4, pointsType);
            statement.setInt(5, safeWeight);
            statement.setString(6, safeLabel);
            statement.setInt(7, safeSort);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not insert a wheel prize", e);
        }

        return 0;
    }

    /** Soft-disables every enabled prize whose id is not in keptIds (an empty set disables all). */
    public void disablePrizesNotIn(Set<Integer> keptIds) {
        StringBuilder sql = new StringBuilder("UPDATE `wheel_prizes` SET `enabled` = 0 WHERE `enabled` = 1");

        if (!keptIds.isEmpty()) {
            StringJoiner ids = new StringJoiner(",", " AND `id` NOT IN (", ")");
            for (Integer keptId : keptIds) ids.add(Integer.toString(keptId));
            sql.append(ids);
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not disable the removed wheel prizes", e);
        }
    }

    static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
