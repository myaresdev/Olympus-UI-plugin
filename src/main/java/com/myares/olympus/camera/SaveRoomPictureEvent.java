package com.myares.olympus.camera;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboInfo;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.camera.CameraURLComposer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stock CameraRoomPictureEvent inflates a scene JSON and forwards it to an
 * external camera server this stack does not run. The Nitro client renders
 * the photo itself and sends the PNG (int length + bytes), so the camera
 * server collapses into a file write. The stock purchase and publish
 * handlers keep working: they only read the photo fields set here.
 */
public class SaveRoomPictureEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SaveRoomPictureEvent.class);
    private static final String OUTPUT_DIRECTORY_KEY = "imager.location.output.camera";
    private static final String COOLDOWN_CACHE_KEY = "olympus.camera.last_render";

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        HabboInfo info = habbo.getHabboInfo();
        Room room = info.getCurrentRoom();

        if (room == null) return;

        if (!habbo.hasPermission("acc_camera")) {
            habbo.alert(Emulator.getTexts().getValue("camera.permission"));
            return;
        }

        int now = Emulator.getIntUnixTimestamp();
        int delay = Emulator.getConfig().getInt("camera.render.delay", 5);
        Object lastRender = habbo.getHabboStats().cache.get(COOLDOWN_CACHE_KEY);

        if (lastRender instanceof Integer && now - (Integer) lastRender < delay) {
            habbo.alert(Emulator.getTexts().getValue("camera.wait").replace("%seconds%", Integer.toString(delay - (now - (Integer) lastRender))));
            return;
        }

        int length = this.packet.readInt();

        if (length <= 0 || length > RoomThumbnailFile.MAX_BYTES || length > this.packet.bytesAvailable()) {
            LOGGER.warn("Olympus UI -> photo by {} rejected: {} bytes announced, {} available", info.getUsername(), length, this.packet.bytesAvailable());
            habbo.alert(Emulator.getTexts().getValue("camera.error.creation"));
            return;
        }

        byte[] png = new byte[length];
        this.packet.getBuffer().readBytes(png);

        String directory = Emulator.getConfig().getValue(OUTPUT_DIRECTORY_KEY, "");

        if (directory.isEmpty()) {
            LOGGER.error("Olympus UI -> {} is not set in emulator_settings, photos cannot be stored", OUTPUT_DIRECTORY_KEY);
            habbo.alert(Emulator.getTexts().getValue("camera.error.creation"));
            return;
        }

        try {
            String fileName = RoomPictureFile.write(directory, info.getId(), now, png);
            String url = publicUrl(Emulator.getConfig().getValue("camera.url", ""), fileName);

            info.setPhotoURL(url);
            info.setPhotoTimestamp(now);
            info.setPhotoRoomId(room.getId());
            info.setPhotoJSON(Emulator.getConfig().getValue("camera.extradata")
                    .replace("%timestamp%", Integer.toString(now))
                    .replace("%room_id%", Integer.toString(room.getId()))
                    .replace("%url%", url));
            habbo.getHabboStats().cache.put(COOLDOWN_CACHE_KEY, now);

            LOGGER.info("Olympus UI -> photo saved by {} in room {} ({} bytes) -> {}", info.getUsername(), room.getId(), png.length, fileName);
            this.client.sendResponse(new CameraURLComposer(fileName));
        } catch (Exception e) {
            LOGGER.error("Olympus UI -> could not store the photo taken by {}", info.getUsername(), e);
            habbo.alert(Emulator.getTexts().getValue("camera.error.creation"));
        }
    }

    static String publicUrl(String base, String fileName) {
        if (base.isEmpty()) return fileName;

        return (base.endsWith("/") ? base : base + "/") + fileName;
    }
}
