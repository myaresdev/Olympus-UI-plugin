package com.myares.olympus.battlepass;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the in-client editor may store. A row that does not pass comes back as null and
 * the handler drops the whole save: the editor sends full lists, so skipping one row
 * would delete the tier or task it was meant to change.
 */
public final class BattlePassEdits {
    public static final int MAX_TIERS = 200;
    public static final int MAX_TASKS = 40;
    public static final int MAX_TASK_LEVELS = 10;

    /* Ceilings keep the XP sums inside an int and a furni reward from creating items without end. */
    static final int MAX_NUMBER = 1_000_000;
    static final int MAX_FURNI_AMOUNT = 50;

    static final int NAME_LENGTH = 64;
    static final int TEXT_LENGTH = 255;

    private BattlePassEdits() {
    }

    public static final class Season {
        public final int id;
        public final String name;
        public final String description;
        public final int startsAt;
        public final int endsAt;

        Season(int id, String name, String description, int startsAt, int endsAt) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.startsAt = startsAt;
            this.endsAt = endsAt;
        }
    }

    public static final class Tier {
        public final int id;
        public final int level;
        public final boolean premium;
        public final int xpRequired;
        public final String rewardType;
        public final int amount;
        public final int pointsType;
        public final String data;

        Tier(int id, int level, boolean premium, int xpRequired, String rewardType, int amount, int pointsType, String data) {
            this.id = id;
            this.level = level;
            this.premium = premium;
            this.xpRequired = xpRequired;
            this.rewardType = rewardType;
            this.amount = amount;
            this.pointsType = pointsType;
            this.data = data;
        }
    }

    public static final class Task {
        public final int id;
        public final String type;
        public final String title;
        public final String description;
        public final List<BattlePassTask.Level> levels;

        Task(int id, String type, String title, String description, List<BattlePassTask.Level> levels) {
            this.id = id;
            this.type = type;
            this.title = title;
            this.description = description;
            this.levels = levels;
        }
    }

    static String clip(String value, int max) {
        String text = value == null ? "" : value.trim();

        return text.length() > max ? text.substring(0, max) : text;
    }

    public static Season season(int id, String name, String description, int startsAt, int endsAt) {
        String cleanName = clip(name, NAME_LENGTH);

        if (id < 0 || cleanName.isEmpty() || startsAt <= 0 || endsAt <= startsAt) return null;

        return new Season(id, cleanName, clip(description, TEXT_LENGTH), startsAt, endsAt);
    }

    public static Tier tier(int id, int level, boolean premium, int xpRequired, String rewardType, int amount, int pointsType, String data) {
        if (level < 1 || xpRequired < 0 || amount < 0 || pointsType < 0 || !BattlePassTier.REWARD_TYPES.contains(rewardType)) return null;
        if (xpRequired > MAX_NUMBER || amount > MAX_NUMBER) return null;
        if (BattlePassTier.REWARD_FURNI.equals(rewardType) && amount > MAX_FURNI_AMOUNT) return null;

        boolean named = BattlePassTier.REWARD_BADGE.equals(rewardType) || BattlePassTier.REWARD_FURNI.equals(rewardType);
        String cleanData = clip(data, NAME_LENGTH);

        if (named ? cleanData.isEmpty() : amount < 1) return null;

        return new Tier(
                Math.max(0, id),
                level,
                premium,
                xpRequired,
                rewardType,
                Math.max(1, amount),
                BattlePassTier.REWARD_POINTS.equals(rewardType) ? pointsType : 0,
                named ? cleanData : "");
    }

    /* One reward per level on each track: the claim packet names a tier by level and track. */
    public static boolean distinctSlots(List<Tier> tiers) {
        Set<Integer> slots = new HashSet<>();

        for (Tier tier : tiers) {
            if (!slots.add(tier.premium ? -tier.level : tier.level)) return false;
        }

        return true;
    }

    /* An id names the row to update: twice in one list, the second edit would silently replace the first. */
    public static boolean distinctIds(List<Integer> ids) {
        Set<Integer> seen = new HashSet<>();

        for (int id : ids) {
            if (id > 0 && !seen.add(id)) return false;
        }

        return true;
    }

    public static Task task(int id, String type, String title, String description, List<BattlePassTask.Level> levels) {
        String cleanTitle = clip(title, NAME_LENGTH);

        if (!BattlePassTask.TYPES.contains(type) || cleanTitle.isEmpty() || levels.isEmpty() || levels.size() > MAX_TASK_LEVELS) return null;

        List<BattlePassTask.Level> sorted = new ArrayList<>(levels);
        sorted.sort(Comparator.comparingInt(level -> level.goal));

        int previousGoal = 0;

        for (BattlePassTask.Level level : sorted) {
            if (level.goal <= previousGoal || level.goal > MAX_NUMBER || level.points < 0 || level.points > MAX_NUMBER) return null;

            previousGoal = level.goal;
        }

        return new Task(Math.max(0, id), type, cleanTitle, clip(description, TEXT_LENGTH), sorted);
    }
}
