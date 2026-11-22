package com.myares.olympus.nickicons;

import com.eu.habbo.core.ConfigurationManager;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/* Limits and prices of a custom prefix. Read from emulator_settings on every use, so a config reload applies. */
public final class PrefixPricing {
    public static final String MAX_LENGTH_KEY = "olympus.prefix.max.length";
    public static final String MAX_OWNED_KEY = "olympus.prefix.max.owned";
    public static final String MIN_RANK_KEY = "olympus.prefix.min.rank";
    public static final String CREDITS_KEY = "olympus.prefix.price.credits";
    public static final String POINTS_KEY = "olympus.prefix.price.points";
    public static final String POINTS_TYPE_KEY = "olympus.prefix.price.points.type";
    public static final String FONT_CREDITS_KEY = "olympus.prefix.font.price.credits";
    public static final String FONT_POINTS_KEY = "olympus.prefix.font.price.points";
    public static final String FONT_POINTS_TYPE_KEY = "olympus.prefix.font.price.points.type";
    public static final String BLACKLIST_KEY = "olympus.prefix.blacklist";

    /* Priced in duckets like the nick icons; the blacklist keeps players from posing as the hotel team. */
    static final String[][] DEFAULTS = {
            {MAX_LENGTH_KEY, "15"},
            {MAX_OWNED_KEY, "60"},
            {MIN_RANK_KEY, "1"},
            {CREDITS_KEY, "0"},
            {POINTS_KEY, "500"},
            {POINTS_TYPE_KEY, "0"},
            {FONT_CREDITS_KEY, "0"},
            {FONT_POINTS_KEY, "250"},
            {FONT_POINTS_TYPE_KEY, "0"},
            {BLACKLIST_KEY, "admin;staff;moderator;supermod;super mod;owner;founder;support"}
    };

    public final int maxLength;
    public final int maxOwned;
    public final int minRank;
    public final int credits;
    public final int points;
    public final int pointsType;
    public final int fontCredits;
    public final int fontPoints;
    public final int fontPointsType;

    PrefixPricing(int maxLength, int maxOwned, int minRank, int credits, int points, int pointsType, int fontCredits, int fontPoints, int fontPointsType) {
        this.maxLength = Math.max(1, Math.min(maxLength, PrefixRules.MAX_TEXT_LENGTH));
        this.maxOwned = Math.max(0, maxOwned);
        this.minRank = minRank;
        this.credits = Math.max(0, credits);
        this.points = Math.max(0, points);
        this.pointsType = pointsType;
        this.fontCredits = Math.max(0, fontCredits);
        this.fontPoints = Math.max(0, fontPoints);
        this.fontPointsType = fontPointsType;
    }

    static PrefixPricing fromConfig(ConfigurationManager config) {
        return new PrefixPricing(
                config.getInt(MAX_LENGTH_KEY, 15),
                config.getInt(MAX_OWNED_KEY, 60),
                config.getInt(MIN_RANK_KEY, 1),
                config.getInt(CREDITS_KEY, 0),
                config.getInt(POINTS_KEY, 500),
                config.getInt(POINTS_TYPE_KEY, 0),
                config.getInt(FONT_CREDITS_KEY, 0),
                config.getInt(FONT_POINTS_KEY, 250),
                config.getInt(FONT_POINTS_TYPE_KEY, 0));
    }

    Cost cost(boolean withFont) {
        Map<Integer, Integer> byType = new LinkedHashMap<>();
        if (this.points > 0) byType.put(this.pointsType, this.points);
        if (withFont && this.fontPoints > 0) byType.merge(this.fontPointsType, this.fontPoints, Integer::sum);

        return new Cost(this.credits + (withFont ? this.fontCredits : 0), byType);
    }

    /* What a purchase takes from the wallet: credits, and points by currency type. */
    static final class Cost {
        final int credits;
        final Map<Integer, Integer> points;

        Cost(int credits, Map<Integer, Integer> points) {
            this.credits = credits;
            this.points = Collections.unmodifiableMap(points);
        }

        /* A catalog row prices in one currency, with NickIcons.POINTS_TYPE_CREDITS standing for credits. */
        static Cost of(int points, int pointsType) {
            Map<Integer, Integer> byType = new LinkedHashMap<>();
            if (points <= 0) return new Cost(0, byType);
            if (pointsType == NickIcons.POINTS_TYPE_CREDITS) return new Cost(points, byType);

            byType.put(pointsType, points);
            return new Cost(0, byType);
        }

        /* The one amount the client shows on an owned prefix: the main currency, credits when there is none. */
        int shownPoints() {
            return this.points.isEmpty() ? this.credits : this.points.values().iterator().next();
        }

        int shownPointsType() {
            return this.points.isEmpty() ? NickIcons.POINTS_TYPE_CREDITS : this.points.keySet().iterator().next();
        }
    }
}
