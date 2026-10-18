package com.myares.olympus.wheel;

/** Per-user spin balance. freeSpins resets daily (lazily, on access); extraSpins persist. */
public final class WheelUserState {
    public int freeSpins;
    public int extraSpins;
    public int lastReset;
}
