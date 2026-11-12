package com.myares.olympus.rooms.ambient;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.hotelview.HotelClock;

public class RoomAmbientComposer extends MessageComposer {
    private final RoomAmbient ambient;

    public RoomAmbientComposer(RoomAmbient ambient) {
        this.ambient = ambient;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(RoomAmbientManager.ROOM_AMBIENT);
        this.response.appendInt(this.ambient.enabled ? 1 : 0);
        this.response.appendInt(this.ambient.mode);
        appendGrade(this.ambient.fixed);
        this.response.appendInt(this.ambient.keyframes.size());
        for (RoomAmbient.Keyframe keyframe : this.ambient.keyframes) {
            this.response.appendInt(keyframe.minute);
            appendGrade(keyframe.grade);
        }
        /* Same tail as the landing packet: the clock the daily cycle is resolved on. */
        this.response.appendInt(HotelClock.nowSeconds());
        this.response.appendString(HotelClock.timeZone());
        return this.response;
    }

    private void appendGrade(RoomAmbient.Grade grade) {
        this.response.appendInt(grade.color);
        this.response.appendInt(grade.brightness);
        this.response.appendInt(grade.saturation);
        this.response.appendInt(grade.contrast);
    }
}
