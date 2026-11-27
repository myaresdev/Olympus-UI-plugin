package com.myares.olympus.hotelview;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public class HotelViewLandingComposer extends MessageComposer {
    private final boolean canEdit;
    private final HotelViewLanding.Scene scene;
    private final List<HotelViewLanding.Slot> slots;

    public HotelViewLandingComposer(boolean canEdit, HotelViewLanding.Scene scene, List<HotelViewLanding.Slot> slots) {
        this.canEdit = canEdit;
        this.scene = scene;
        this.slots = slots;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(HotelViewLanding.LANDING);
        this.response.appendBoolean(this.canEdit);
        this.response.appendString(this.scene.backgroundUrl);
        this.response.appendString(this.scene.leftUrl);
        this.response.appendString(this.scene.rightUrl);
        this.response.appendString(this.scene.drapeUrl);
        this.response.appendInt(this.slots.size());

        for (HotelViewLanding.Slot slot : this.slots) {
            this.response.appendInt(slot.id);
            this.response.appendBoolean(slot.enabled);
            this.response.appendString(slot.type);
            this.response.appendString(slot.title);
            this.response.appendString(slot.body);
            this.response.appendString(slot.imageUrl);
            this.response.appendString(slot.buttonText);
            this.response.appendString(slot.link);
            this.response.appendInt(slot.progress);
            this.response.appendString(slot.progressLabel);
            this.response.appendString(slot.configJson);
        }

        this.response.appendBoolean(this.scene.hallOfFameEnabled);
        this.response.appendString(this.scene.hallOfFameMode);
        this.response.appendInt(this.scene.hallOfFameCurrencyType);
        this.response.appendInt(this.scene.hallOfFameUsers.size());

        for (HotelViewLanding.HallOfFameUser user : this.scene.hallOfFameUsers) {
            this.response.appendInt(user.id);
            this.response.appendString(user.username);
            this.response.appendString(user.figure);
            this.response.appendString(user.gender);
        }

        this.response.appendInt(this.scene.leftX);
        this.response.appendInt(this.scene.leftY);
        this.response.appendInt(this.scene.rightX);
        this.response.appendInt(this.scene.rightY);
        this.response.appendInt(this.scene.drapeX);
        this.response.appendInt(this.scene.drapeY);
        this.response.appendInt(this.scene.hallOfFameX);
        this.response.appendInt(this.scene.hallOfFameY);
        this.response.appendInt(this.scene.leftScale);
        this.response.appendInt(this.scene.rightScale);
        this.response.appendInt(this.scene.drapeScale);
        this.response.appendInt(this.scene.avatarX);
        this.response.appendInt(this.scene.avatarY);
        this.response.appendInt(this.scene.avatarScale);
        this.response.appendInt(this.scene.avatarDirection);
        this.response.appendString(this.scene.avatarAnimation);
        this.response.appendString(this.scene.hallOfFameLayout);
        // Day/night schedule plus the clock it is read against: internet time, in the hotel's zone.
        this.response.appendString(this.scene.backgroundSchedule);
        this.response.appendInt(HotelClock.nowSeconds());
        this.response.appendString(HotelClock.timeZone());
        // Appended after the clock: a client built before it reads no further.
        this.response.appendInt(this.scene.hallOfFameCount);

        return this.response;
    }
}
