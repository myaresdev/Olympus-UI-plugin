package com.myares.olympus.attachments;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomChatMessage;
import com.eu.habbo.habbohotel.rooms.RoomChatMessageBubbles;
import com.eu.habbo.habbohotel.rooms.RoomChatType;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Packet: string gifUrl, int bubbleId. The user "says" the GIF marker line. */
public class SendChatGifEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SendChatGifEvent.class);

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        Room room = habbo.getHabboInfo().getCurrentRoom();

        if (room == null || !habbo.getHabboStats().allowTalk()) return;

        String url = this.packet.readString();
        int bubbleId = this.packet.readInt();

        if (!ChatAttachments.isAllowedGifUrl(url)) {
            LOGGER.warn("Olympus UI -> GIF by {} rejected: {}", habbo.getHabboInfo().getUsername(), url);
            return;
        }

        RoomChatMessageBubbles bubble;
        try {
            bubble = RoomChatMessageBubbles.getBubble(bubbleId);
        } catch (Exception e) {
            bubble = RoomChatMessageBubbles.NORMAL;
        }

        room.talk(habbo, new RoomChatMessage(ChatAttachments.gifMessage(url), habbo, bubble), RoomChatType.TALK);
    }
}
