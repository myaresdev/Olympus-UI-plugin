package com.myares.olympus.rooms.ambient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Colour grading of a whole room, set from the floorplan editor: one fixed grade, or a
 * day cycle the client interpolates on hotel time between its keyframes.
 * Every value is an int so the packet stays all-int: colour is an 0xRRGGBB multiplier,
 * brightness / saturation / contrast are percents where 100 leaves the room untouched.
 */
public final class RoomAmbient {
    public static final int MODE_FIXED = 0;
    public static final int MODE_SCHEDULE = 1;
    public static final int MAX_KEYFRAMES = 8;
    public static final int LAST_MINUTE = 1439;
    public static final int NEUTRAL_COLOR = 0xFFFFFF;
    public static final int NEUTRAL_PERCENT = 100;
    /*
     * The two floors keep a room from being graded to black: brightness stops at 30 %, and the
     * brightest channel of a tint stops where the darkest moodlight does.
     */
    public static final int MIN_TINT_CHANNEL = 76;
    public static final int MIN_BRIGHTNESS = 30;
    public static final int MAX_BRIGHTNESS = 150;
    public static final int MIN_SATURATION = 0;
    public static final int MAX_SATURATION = 200;
    public static final int MIN_CONTRAST = 50;
    public static final int MAX_CONTRAST = 150;

    public static final class Grade {
        public static final Grade NEUTRAL = new Grade(NEUTRAL_COLOR, NEUTRAL_PERCENT, NEUTRAL_PERCENT, NEUTRAL_PERCENT);

        public final int color;
        public final int brightness;
        public final int saturation;
        public final int contrast;

        public Grade(int color, int brightness, int saturation, int contrast) {
            this.color = liftTint((color < 0 || color > 0xFFFFFF) ? NEUTRAL_COLOR : color);
            this.brightness = clamp(brightness, MIN_BRIGHTNESS, MAX_BRIGHTNESS);
            this.saturation = clamp(saturation, MIN_SATURATION, MAX_SATURATION);
            this.contrast = clamp(contrast, MIN_CONTRAST, MAX_CONTRAST);
        }

        public boolean isNeutral() {
            return color == NEUTRAL_COLOR && brightness == NEUTRAL_PERCENT && saturation == NEUTRAL_PERCENT
                    && contrast == NEUTRAL_PERCENT;
        }
    }

    public static final class Keyframe {
        public final int minute;
        public final Grade grade;

        public Keyframe(int minute, Grade grade) {
            this.minute = clamp(minute, 0, LAST_MINUTE);
            this.grade = grade;
        }
    }

    public final int roomId;
    public final boolean enabled;
    public final int mode;
    public final Grade fixed;
    public final List<Keyframe> keyframes;

    public RoomAmbient(int roomId, boolean enabled, int mode, Grade fixed, List<Keyframe> keyframes) {
        this.roomId = roomId;
        this.enabled = enabled;
        this.fixed = fixed == null ? Grade.NEUTRAL : fixed;
        this.keyframes = Collections.unmodifiableList(normalize(keyframes));
        /* A cycle without keyframes has nothing to interpolate. */
        this.mode = (mode == MODE_SCHEDULE && !this.keyframes.isEmpty()) ? MODE_SCHEDULE : MODE_FIXED;
    }

    public static RoomAmbient defaults(int roomId) {
        return new RoomAmbient(roomId, false, MODE_FIXED, Grade.NEUTRAL, Collections.<Keyframe>emptyList());
    }

    public boolean isDefault() {
        return !enabled && mode == MODE_FIXED && fixed.isNeutral() && keyframes.isEmpty();
    }

    /* minute:color:brightness:saturation:contrast;... */
    public String encodeKeyframes() {
        StringBuilder builder = new StringBuilder();
        for (Keyframe keyframe : keyframes) {
            if (builder.length() > 0) builder.append(';');
            builder.append(keyframe.minute).append(':').append(keyframe.grade.color).append(':')
                    .append(keyframe.grade.brightness).append(':').append(keyframe.grade.saturation).append(':')
                    .append(keyframe.grade.contrast);
        }
        return builder.toString();
    }

    public static List<Keyframe> decodeKeyframes(String encoded) {
        List<Keyframe> keyframes = new ArrayList<>();
        if (encoded == null || encoded.isEmpty()) return keyframes;

        for (String entry : encoded.split(";")) {
            String[] parts = entry.split(":");
            if (parts.length != 5) continue;
            try {
                keyframes.add(new Keyframe(Integer.parseInt(parts[0]), new Grade(Integer.parseInt(parts[1]),
                        Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4]))));
            } catch (NumberFormatException ignored) {
                /* A hand-edited row loses the broken keyframe, not the whole cycle. */
            }
        }
        return keyframes;
    }

    /* Sorted by minute, one keyframe per minute (the last one given wins), at most MAX_KEYFRAMES. */
    private static List<Keyframe> normalize(List<Keyframe> keyframes) {
        Map<Integer, Keyframe> byMinute = new TreeMap<>();
        if (keyframes != null) {
            for (Keyframe keyframe : keyframes) {
                if (keyframe == null || keyframe.grade == null) continue;
                if (byMinute.size() >= MAX_KEYFRAMES && !byMinute.containsKey(keyframe.minute)) continue;
                byMinute.put(keyframe.minute, keyframe);
            }
        }
        return new ArrayList<>(byMinute.values());
    }

    /* Same rounding as the client (Math.round on a double), so both sides settle on the same colour. */
    private static int liftTint(int color) {
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;
        int max = Math.max(red, Math.max(green, blue));
        if (max >= MIN_TINT_CHANNEL) return color;
        if (max == 0) return (MIN_TINT_CHANNEL << 16) | (MIN_TINT_CHANNEL << 8) | MIN_TINT_CHANNEL;
        return (liftChannel(red, max) << 16) | (liftChannel(green, max) << 8) | liftChannel(blue, max);
    }

    private static int liftChannel(int channel, int max) {
        return (int) Math.round((double) channel * MIN_TINT_CHANNEL / max);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
