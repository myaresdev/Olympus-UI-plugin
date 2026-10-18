package com.myares.olympus.wheel;

/** A row of the "latest winners" panel; username and look are frozen at win time. */
public final class WheelRecentWin {
    public final String username;
    public final String look;
    public final String prizeLabel;

    public WheelRecentWin(String username, String look, String prizeLabel) {
        this.username = username != null ? username : "";
        this.look = look != null ? look : "";
        this.prizeLabel = prizeLabel != null ? prizeLabel : "";
    }
}
