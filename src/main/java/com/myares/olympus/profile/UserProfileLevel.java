package com.myares.olympus.profile;

/**
 * The account level the extended profile shows ("Level N"), derived from the achievement score:
 * level N is reached once the score is at least the N-th threshold. The thresholds come from
 * {@code olympus.profile.level_thresholds} (comma separated, ascending; the first is level 1).
 */
public final class UserProfileLevel {
    public static final String SETTING = "olympus.profile.level_thresholds";
    public static final String DEFAULT_THRESHOLDS =
            "0,50,150,300,500,800,1200,1700,2300,3000,4000,5000,6500,8000,10000,12500,15000,20000,25000,30000";

    private final int level;
    private final int nextLevelStart;

    private UserProfileLevel(int level, int nextLevelStart) {
        this.level = level;
        this.nextLevelStart = nextLevelStart;
    }

    /** The level reached with {@code score} and the score the next one starts at; at the top level that is the score itself. */
    public static UserProfileLevel of(int score, String thresholds) {
        int[] steps = parse(thresholds);

        if (steps.length == 0) steps = parse(DEFAULT_THRESHOLDS);

        int level = 0;

        while (level < steps.length && score >= steps[level]) level++;

        int nextLevelStart = level < steps.length ? steps[level] : score;

        return new UserProfileLevel(level, nextLevelStart);
    }

    public int level() {
        return this.level;
    }

    public int nextLevelStart() {
        return this.nextLevelStart;
    }

    private static int[] parse(String thresholds) {
        if (thresholds == null || thresholds.trim().isEmpty()) return new int[0];

        String[] parts = thresholds.split(",");
        int[] steps = new int[parts.length];
        int count = 0;

        try {
            for (String part : parts) {
                String value = part.trim();
                if (value.isEmpty()) continue;
                steps[count++] = Integer.parseInt(value);
            }
        } catch (NumberFormatException e) {
            return new int[0];
        }

        for (int i = 1; i < count; i++) {
            if (steps[i] <= steps[i - 1]) return new int[0];
        }

        int[] result = new int[count];
        System.arraycopy(steps, 0, result, 0, count);
        return result;
    }
}
