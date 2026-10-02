package com.myares.olympus.rooms;

import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;

/**
 * Stock RequestRoomSettingsEvent / RoomRequestBannedUsersEvent bail out with
 * `!hasRights || !ACC_ANYROOMOWNER`: a room owner without the staff permission
 * never gets an answer, so the settings window silently fails to open for
 * everyone but staff. Saving (RoomSettingsSaveEvent) requires the owner, so
 * opening does too.
 */
public final class RoomSettingsAccess {
    private RoomSettingsAccess() {
    }

    public static boolean canOpen(Room room, Habbo habbo) {
        return room != null && habbo != null && (room.isOwner(habbo) || habbo.hasPermission(Permission.ACC_ANYROOMOWNER));
    }
}
