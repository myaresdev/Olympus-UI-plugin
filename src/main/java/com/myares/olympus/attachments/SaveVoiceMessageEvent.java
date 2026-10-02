package com.myares.olympus.attachments;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomChatMessage;
import com.eu.habbo.habbohotel.rooms.RoomChatMessageBubbles;
import com.eu.habbo.habbohotel.rooms.RoomChatType;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboInfo;
import com.eu.habbo.messages.incoming.MessageHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Packet: int bubbleId, int length, bytes (WebM/Opus). Stored next to the
 * camera photos ({@code imager.location.output.voice}, served at
 * {@code voice.url}); the user then "says" the voice marker line.
 */
public class SaveVoiceMessageEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SaveVoiceMessageEvent.class);
    private static final String OUTPUT_DIRECTORY_KEY = "imager.location.output.voice";
    private static final String URL_KEY = "voice.url";
    private static final String COOLDOWN_CACHE_KEY = "olympus.voice.last_sent";

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        HabboInfo info = habbo.getHabboInfo();
        Room room = info.getCurrentRoom();

        if (room == null || !habbo.getHabboStats().allowTalk()) return;

        int now = Emulator.getIntUnixTimestamp();
        int delay = Emulator.getConfig().getInt("voice.send.delay", 5);
        Object lastSent = habbo.getHabboStats().cache.get(COOLDOWN_CACHE_KEY);

        if (lastSent instanceof Integer && now - (Integer) lastSent < delay) {
            habbo.whisper(Emulator.getTexts().getValue("olympus.voice.wait", "Aspetta qualche secondo prima di inviare un altro vocale."));
            return;
        }

        int bubbleId = this.packet.readInt();
        int length = this.packet.readInt();

        if (length <= 0 || length > ChatAttachments.MAX_VOICE_BYTES || length > this.packet.bytesAvailable()) {
            LOGGER.warn("Olympus UI -> voice by {} rejected: {} bytes announced, {} available", info.getUsername(), length, this.packet.bytesAvailable());
            return;
        }

        byte[] webm = new byte[length];
        this.packet.getBuffer().readBytes(webm);

        String directory = Emulator.getConfig().getValue(OUTPUT_DIRECTORY_KEY, "");

        if (directory.isEmpty()) {
            LOGGER.error("Olympus UI -> {} is not set in emulator_settings, voice messages cannot be stored", OUTPUT_DIRECTORY_KEY);
            habbo.whisper(Emulator.getTexts().getValue("olympus.voice.error", "Impossibile inviare il vocale."));
            return;
        }

        RoomChatMessageBubbles bubble;
        try {
            bubble = RoomChatMessageBubbles.getBubble(bubbleId);
        } catch (Exception e) {
            bubble = RoomChatMessageBubbles.NORMAL;
        }

        try {
            String fileName = ChatAttachments.writeVoice(directory, info.getId(), now, webm);
            String url = ChatAttachments.publicUrl(Emulator.getConfig().getValue(URL_KEY, ""), fileName);

            habbo.getHabboStats().cache.put(COOLDOWN_CACHE_KEY, now);
            LOGGER.info("Olympus UI -> voice saved by {} in room {} ({} bytes) -> {}", info.getUsername(), room.getId(), webm.length, fileName);

            room.talk(habbo, new RoomChatMessage(ChatAttachments.voiceMessage(url), habbo, bubble), RoomChatType.TALK);
        } catch (Exception e) {
            LOGGER.error("Olympus UI -> could not store the voice message by {}", info.getUsername(), e);
            habbo.whisper(Emulator.getTexts().getValue("olympus.voice.error", "Impossibile inviare il vocale."));
        }
    }
}
