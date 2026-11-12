package com.myares.olympus.rooms.surface;

/**
 * Opacity and tint of a room's floor and walls, and the colour behind the room, set from
 * the floorplan editor. Alpha is a percent so the packet stays all-int; tint is 0xRRGGBB
 * or -1 for none; the background is 0xRRGGBB or -1 for the stock black.
 * Mirrors the room surface style of the renderer.
 */
public final class RoomSurfaceStyle {
    public static final int MIN_ALPHA = 0;
    public static final int MAX_ALPHA = 100;
    public static final int NO_TINT = -1;

    public final int roomId;
    public final int floorAlpha;
    public final int floorTint;
    public final int wallAlpha;
    public final int wallTint;
    public final int backgroundColor;

    public RoomSurfaceStyle(int roomId, int floorAlpha, int floorTint, int wallAlpha, int wallTint, int backgroundColor) {
        this.roomId = roomId;
        this.floorAlpha = clamp(floorAlpha);
        this.floorTint = tint(floorTint);
        this.wallAlpha = clamp(wallAlpha);
        this.wallTint = tint(wallTint);
        this.backgroundColor = background(backgroundColor);
    }

    public static RoomSurfaceStyle defaults(int roomId) {
        return new RoomSurfaceStyle(roomId, MAX_ALPHA, NO_TINT, MAX_ALPHA, NO_TINT, NO_TINT);
    }

    public boolean isDefault() {
        return floorAlpha == MAX_ALPHA && floorTint == NO_TINT && wallAlpha == MAX_ALPHA && wallTint == NO_TINT
                && backgroundColor == NO_TINT;
    }

    private static int clamp(int value) {
        return Math.max(MIN_ALPHA, Math.min(MAX_ALPHA, value));
    }

    private static int tint(int value) {
        return (value < 0 || value > 0xFFFFFF) ? NO_TINT : value;
    }

    /* Black is what a room shows anyway: choosing it is the same as choosing nothing. */
    private static int background(int value) {
        return (value <= 0 || value > 0xFFFFFF) ? NO_TINT : value;
    }
}
