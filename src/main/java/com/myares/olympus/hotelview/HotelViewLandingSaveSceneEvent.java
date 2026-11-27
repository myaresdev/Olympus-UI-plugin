package com.myares.olympus.hotelview;

import com.eu.habbo.messages.incoming.MessageHandler;

import java.util.Collections;

public class HotelViewLandingSaveSceneEvent extends MessageHandler {
    private static final int MAX_URL_LENGTH = 512;

    @Override
    public void handle() throws Exception {
        if (!HotelViewLanding.canEdit(this.client.getHabbo())) return;

        String backgroundUrl = limited(this.packet.readString());
        String leftUrl = limited(this.packet.readString());
        String rightUrl = limited(this.packet.readString());
        String drapeUrl = limited(this.packet.readString());
        int leftX = this.packet.readInt(), leftY = this.packet.readInt();
        int rightX = this.packet.readInt(), rightY = this.packet.readInt();
        int drapeX = this.packet.readInt(), drapeY = this.packet.readInt();
        int hallOfFameX = this.packet.readInt(), hallOfFameY = this.packet.readInt();
        boolean hallOfFameEnabled = this.packet.readBoolean();
        String hallOfFameMode = this.packet.readString();
        int hallOfFameCurrencyType = this.packet.readInt();
        // Scales were appended later: a client built before them stops here.
        int leftScale = optionalInt(HotelViewLanding.Scene.DEFAULT_SCALE);
        int rightScale = optionalInt(HotelViewLanding.Scene.DEFAULT_SCALE);
        int drapeScale = optionalInt(HotelViewLanding.Scene.DEFAULT_SCALE);
        // The own avatar layer came after the scales, same rule.
        int avatarX = optionalInt(-1);
        int avatarY = optionalInt(-1);
        int avatarScale = optionalInt(HotelViewLanding.Scene.DEFAULT_SCALE);
        int avatarDirection = optionalInt(HotelViewLanding.Scene.DEFAULT_DIRECTION);
        String avatarAnimation = optionalString(HotelViewLanding.Scene.NO_ANIMATION);
        String hallOfFameLayout = optionalString("");
        String backgroundSchedule = optionalString("");
        // A client built before the count must not reset the one the owner saved.
        int hallOfFameCount = optionalInt(HotelViewLanding.getScene().hallOfFameCount);

        HotelViewLanding.saveScene(new HotelViewLanding.Scene(
                backgroundUrl, leftUrl, rightUrl, drapeUrl,
                leftX, leftY, rightX, rightY, drapeX, drapeY,
                hallOfFameX, hallOfFameY, hallOfFameEnabled, hallOfFameMode, hallOfFameCurrencyType,
                Collections.<HotelViewLanding.HallOfFameUser>emptyList(),
                leftScale, rightScale, drapeScale,
                avatarX, avatarY, avatarScale, avatarDirection, avatarAnimation, hallOfFameLayout, backgroundSchedule, hallOfFameCount));
    }

    private int optionalInt(int fallback) {
        return this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : fallback;
    }

    private String optionalString(String fallback) {
        return this.packet.bytesAvailable() >= 2 ? this.packet.readString() : fallback;
    }

    static String limited(String value) {
        return HotelViewLandingSaveEvent.limited(value, MAX_URL_LENGTH);
    }
}
