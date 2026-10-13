package com.myares.olympus.hotelview;

import com.eu.habbo.messages.incoming.MessageHandler;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class HotelViewLandingSaveEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(HotelViewLandingSaveEvent.class);
    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MAX_BODY_LENGTH = 500;
    private static final int MAX_URL_LENGTH = 512;
    private static final int MAX_CONFIG_LENGTH = 3000;
    private static final Set<String> SLOT_TYPES = new HashSet<>(Arrays.asList(
            "bonus", "promotion", "catalogpromo", "catalogpromosmall", "expiringcatalogpage", "expiringcatalogpagesmall", "communitygoal", "dailyquest",
            "nextlimitedrarecountdown", "achievementcompetition_hall_of_fame", "achievementcompetition_prizes",
            "habbotalentspromo", "habbowaypromo", "safetyquizpromo", "habbomoderationpromo"));

    @Override
    public void handle() throws Exception {
        if (!HotelViewLanding.canEdit(this.client.getHabbo())) return;

        HotelViewLanding.Slot slot = new HotelViewLanding.Slot(
                this.packet.readInt(),
                this.packet.readBoolean(),
                limited(this.packet.readString(), 48),
                limited(this.packet.readString(), MAX_TITLE_LENGTH),
                limited(this.packet.readString(), MAX_BODY_LENGTH),
                limited(this.packet.readString(), MAX_URL_LENGTH),
                limited(this.packet.readString(), MAX_TITLE_LENGTH),
                limited(this.packet.readString(), MAX_URL_LENGTH),
                this.packet.readInt(),
                limited(this.packet.readString(), MAX_TITLE_LENGTH),
                normalizeConfig(this.packet.readString()));

        if (!SLOT_TYPES.contains(slot.type)) {
            LOGGER.warn("Olympus UI -> rejected hotel view slot {} with unknown type {}", slot.id, slot.type);
            return;
        }

        if (!HotelViewLanding.saveSlot(slot)) {
            LOGGER.warn("Olympus UI -> could not save hotel view slot {} for {}", slot.id, this.client.getHabbo().getHabboInfo().getUsername());
        }
    }

    static String limited(String value, int maxLength) {
        if (value == null) return "";

        String normalized = value.trim();
        return normalized.length() > maxLength ? normalized.substring(0, maxLength) : normalized;
    }

    private static String normalizeConfig(String value) {
        if (value == null || value.trim().isEmpty() || value.length() > MAX_CONFIG_LENGTH) return "{}";

        try {
            JsonElement parsed = JsonParser.parseString(value);
            if (!parsed.isJsonObject()) return "{}";

            parsed.getAsJsonObject().remove("voteCounts");
            parsed.getAsJsonObject().remove("goalProgress");
            parsed.getAsJsonObject().remove("userVote");
            return parsed.toString();
        } catch (RuntimeException ignored) {
            return "{}";
        }
    }
}
