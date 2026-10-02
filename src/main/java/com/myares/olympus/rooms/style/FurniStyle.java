package com.myares.olympus.rooms.style;

/**
 * Cosmetic overrides of one floor item. Percentages are ints so the packet stays
 * all-int; tint is 0xRRGGBB or -1 for none. Mirrors IFurniStyle in the renderer.
 */
public final class FurniStyle {
    public static final int MIN_ALPHA = 0;
    public static final int MAX_ALPHA = 100;
    public static final int MIN_SCALE = 25;
    public static final int MAX_SCALE = 300;
    public static final int MAX_OFFSET = 99;
    public static final int NO_TINT = -1;

    public final int itemId;
    public final int alpha;
    public final int scale;
    public final int offsetX;
    public final int offsetY;
    public final int tint;

    public FurniStyle(int itemId, int alpha, int scale, int offsetX, int offsetY, int tint) {
        this.itemId = itemId;
        this.alpha = clamp(alpha, MIN_ALPHA, MAX_ALPHA);
        this.scale = clamp(scale, MIN_SCALE, MAX_SCALE);
        this.offsetX = clamp(offsetX, -MAX_OFFSET, MAX_OFFSET);
        this.offsetY = clamp(offsetY, -MAX_OFFSET, MAX_OFFSET);
        this.tint = (tint < 0 || tint > 0xFFFFFF) ? NO_TINT : tint;
    }

    public static FurniStyle defaults(int itemId) {
        return new FurniStyle(itemId, MAX_ALPHA, 100, 0, 0, NO_TINT);
    }

    public boolean isDefault() {
        return alpha == MAX_ALPHA && scale == 100 && offsetX == 0 && offsetY == 0 && tint == NO_TINT;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
