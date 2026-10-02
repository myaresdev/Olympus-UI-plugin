package com.myares.olympus.camera;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.Outgoing;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Stock CameraRoomThumbnailEvent hands the picture to an external camera
 * server that this stack does not run, so every shot ended in "camera
 * disabled". The Nitro client sends the finished PNG itself (int length +
 * bytes): the room owner's shot is written where the CMS serves
 * thumbnails.url and the client is told it can refresh.
 */
public class SaveRoomThumbnailEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SaveRoomThumbnailEvent.class);
    private static final String OUTPUT_DIRECTORY_KEY = "imager.location.output.thumbnail";

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        Room room = habbo.getHabboInfo().getCurrentRoom();

        if (room == null) return;
        if (!room.isOwner(habbo) && !habbo.hasPermission("acc_anyroomowner")) return;

        int length = this.packet.readInt();

        if (length <= 0 || length > RoomThumbnailFile.MAX_BYTES || length > this.packet.bytesAvailable()) {
            LOGGER.warn("Olympus UI -> room {} thumbnail rejected: {} bytes announced, {} available", room.getId(), length, this.packet.bytesAvailable());
            this.client.sendResponse(status(false));
            return;
        }

        byte[] png = new byte[length];
        this.packet.getBuffer().readBytes(png);

        String directory = Emulator.getConfig().getValue(OUTPUT_DIRECTORY_KEY, "");

        if (directory.isEmpty()) {
            LOGGER.error("Olympus UI -> {} is not set in emulator_settings, room thumbnails cannot be stored", OUTPUT_DIRECTORY_KEY);
            this.client.sendResponse(status(false));
            return;
        }

        try {
            Path written = RoomThumbnailFile.write(directory, room.getId(), png);
            LOGGER.info("Olympus UI -> room {} thumbnail saved by {} ({} bytes) -> {}", room.getId(), habbo.getHabboInfo().getUsername(), png.length, written);
            this.client.sendResponse(status(true));
        } catch (Exception e) {
            LOGGER.error("Olympus UI -> could not store the thumbnail of room {}", room.getId(), e);
            this.client.sendResponse(status(false));
        }
    }

    /* The client's ThumbnailStatus parser reads (ok, renderLimitHit) when the
       body is not empty; the stock composer sends an empty body, read as ok. */
    private static ServerMessage status(boolean ok) {
        ServerMessage message = new ServerMessage(Outgoing.CameraRoomThumbnailSavedComposer);
        message.appendBoolean(ok);
        message.appendBoolean(false);
        return message;
    }
}
