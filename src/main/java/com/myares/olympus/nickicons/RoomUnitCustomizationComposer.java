package com.myares.olympus.nickicons;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.Outgoing;

/**
 * Arcturus' RoomUserDataComposer plus the trailing block Octane's RoomUnitInfoParser reads when
 * bytes remain: infostand decoration (none), nick icon, prefix strings (none) and display order.
 * This is the only room packet whose Arcturus dialect still carries the icon, so it doubles as the
 * "icon changed" broadcast.
 */
public class RoomUnitCustomizationComposer extends MessageComposer {
    private final Habbo habbo;
    private final NickIcons.UserIcons icons;

    public RoomUnitCustomizationComposer(Habbo habbo, NickIcons.UserIcons icons) {
        this.habbo = habbo;
        this.icons = icons;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.RoomUserDataComposer);
        this.response.appendInt(this.habbo.getRoomUnit() == null ? -1 : this.habbo.getRoomUnit().getId());
        this.response.appendString(this.habbo.getHabboInfo().getLook());
        this.response.appendString(this.habbo.getHabboInfo().getGender().name());
        this.response.appendString(this.habbo.getHabboInfo().getMotto());
        this.response.appendInt(this.habbo.getHabboStats().getAchievementScore());
        this.response.appendInt(0); // infostand background
        this.response.appendInt(0); // infostand stand
        this.response.appendInt(0); // infostand overlay
        this.response.appendInt(0); // card background
        this.response.appendString(this.icons.activeIconKey());
        this.response.appendString(""); // prefix text
        this.response.appendString(""); // prefix color
        this.response.appendString(""); // prefix icon
        this.response.appendString(""); // prefix effect
        this.response.appendString(""); // prefix font
        this.response.appendString(this.icons.displayOrder);

        return this.response;
    }
}
