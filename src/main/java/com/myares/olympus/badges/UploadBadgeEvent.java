package com.myares.olympus.badges;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.myares.olympus.custombadges.CustomBadgeException;
import com.myares.olympus.custombadges.CustomBadgeFile;

/** badgeCode, then the PNG as int length + bytes like the custom badge save. */
public class UploadBadgeEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(BadgeAdmin.PERMISSION)) return;

        String badgeCode = this.packet.readString();
        int length = this.packet.readInt();

        if (length <= 0 || length > CustomBadgeFile.MAX_BYTES || length > this.packet.bytesAvailable()) {
            this.client.sendResponse(BadgeAdminResultComposer.failed(BadgeAdmin.ACTION_UPLOAD, badgeCode,
                    new CustomBadgeException("too_large", "Badge image exceeds " + CustomBadgeFile.MAX_BYTES + " bytes.")));
            return;
        }

        byte[] png = new byte[length];
        this.packet.getBuffer().readBytes(png);

        try {
            String saved = BadgeAdmin.upload(habbo.getHabboInfo().getId(), badgeCode, png);
            this.client.sendResponse(BadgeAdminResultComposer.done(BadgeAdmin.ACTION_UPLOAD, saved, ""));
        } catch (CustomBadgeException e) {
            this.client.sendResponse(BadgeAdminResultComposer.failed(BadgeAdmin.ACTION_UPLOAD, badgeCode, e));
        }
    }
}
