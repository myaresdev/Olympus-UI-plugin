package com.myares.olympus.battlepass;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One counter per user and task; every level whose goal the counter has reached
 * pays its points, so the XP a task is worth is derived like the rest of the pass.
 * LOGIN_DAYS and ONLINE_TIME have no counter of their own: see BattlePassProgress.
 */
public class BattlePassTask {
    public static final String VISIT_ROOMS = "visit_rooms";
    public static final String CHAT = "chat";
    public static final String DANCE = "dance";
    public static final String WAVE = "wave";
    public static final String RESPECT = "respect";
    public static final String PURCHASE = "purchase";
    public static final String LOGIN_DAYS = "login_days";
    public static final String ONLINE_TIME = "online_time";
    public static final String ADD_FRIEND = "add_friend";
    public static final String TRADE = "trade";
    public static final String PHOTO = "photo";
    public static final String VOTE_ROOM = "vote_room";
    public static final String ACHIEVEMENT = "achievement";
    /* The `type` column is VARCHAR(16): a longer name would be cut on save and never match again. */
    public static final Set<String> TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            VISIT_ROOMS, CHAT, DANCE, WAVE, RESPECT, PURCHASE,
            LOGIN_DAYS, ONLINE_TIME, ADD_FRIEND, TRADE, PHOTO, VOTE_ROOM, ACHIEVEMENT)));

    public static final class Level {
        public final int goal;
        public final int points;

        public Level(int goal, int points) {
            this.goal = goal;
            this.points = points;
        }
    }

    private final int id;
    private final String type;
    private final String title;
    private final String description;
    private final List<Level> levels;

    public BattlePassTask(int id, String type, String title, String description, List<Level> levels) {
        List<Level> sorted = new ArrayList<>(levels);
        sorted.sort(Comparator.comparingInt(level -> level.goal));

        this.id = id;
        this.type = type;
        this.title = title;
        this.description = description;
        this.levels = Collections.unmodifiableList(sorted);
    }

    public int getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public List<Level> getLevels() {
        return levels;
    }

    /* Counting stops here: past the last goal there is nothing left to earn. */
    public int maxGoal() {
        return levels.isEmpty() ? 0 : levels.get(levels.size() - 1).goal;
    }

    public int pointsFor(int progress) {
        int points = 0;

        for (Level level : levels) {
            if (progress >= level.goal) points += level.points;
        }

        return points;
    }
}
