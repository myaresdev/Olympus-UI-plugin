package com.myares.olympus.mentions;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * One row of habbo_mentions. Id 0 marks a mention that was never stored: the
 * target was in the room when it was said, so the client only signals it.
 */
public class HabboMention {
    public static final int TYPE_DIRECT = 0;
    public static final int TYPE_BROADCAST = 1;

    private final int id;
    private final int targetUserId;
    private final int senderUserId;
    private final String senderUsername;
    private final String senderFigure;
    private final int roomId;
    private final String roomName;
    private final String message;
    private final int mentionType;
    private final int timestamp;
    private final boolean read;

    public HabboMention(ResultSet set) throws SQLException {
        this.id = set.getInt("id");
        this.targetUserId = set.getInt("target_user_id");
        this.senderUserId = set.getInt("sender_user_id");
        this.senderUsername = set.getString("sender_username");
        this.senderFigure = set.getString("sender_figure");
        this.roomId = set.getInt("room_id");
        this.roomName = set.getString("room_name");
        this.message = set.getString("message");
        this.mentionType = set.getInt("mention_type");
        this.timestamp = set.getInt("timestamp");
        this.read = set.getInt("read") == 1;
    }

    public HabboMention(int id, int targetUserId, Habbo sender, Room room, String roomName, String message, int mentionType, int timestamp) {
        this.id = id;
        this.targetUserId = targetUserId;
        this.senderUserId = sender.getHabboInfo().getId();
        this.senderUsername = sender.getHabboInfo().getUsername();
        this.senderFigure = sender.getHabboInfo().getLook();
        this.roomId = room.getId();
        this.roomName = roomName;
        this.message = message;
        this.mentionType = mentionType;
        this.timestamp = timestamp;
        this.read = false;
    }

    public int getId() {
        return this.id;
    }

    public int getTargetUserId() {
        return this.targetUserId;
    }

    public int getSenderUserId() {
        return this.senderUserId;
    }

    public String getSenderUsername() {
        return this.senderUsername == null ? "" : this.senderUsername;
    }

    public String getSenderFigure() {
        return this.senderFigure == null ? "" : this.senderFigure;
    }

    public int getRoomId() {
        return this.roomId;
    }

    public String getRoomName() {
        return this.roomName == null ? "" : this.roomName;
    }

    public String getMessage() {
        return this.message == null ? "" : this.message;
    }

    public int getMentionType() {
        return this.mentionType;
    }

    public int getTimestamp() {
        return this.timestamp;
    }

    public boolean isRead() {
        return this.read;
    }
}
