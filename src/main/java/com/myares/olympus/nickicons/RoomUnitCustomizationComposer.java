package com.myares.olympus.nickicons;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.Outgoing;
import com.myares.olympus.infostand.InfostandDecoration;

/**
 * Arcturus' RoomUserDataComposer plus the trailing block Olympus-UI's RoomUnitInfoParser reads when
 * bytes remain: infostand decoration, nick icon, active prefix, display order and border.
 * This is the only room packet whose Arcturus dialect still carries them, so it doubles as the
 * "icon/prefix/decoration changed" broadcast.
 */
public class RoomUnitCustomizationComposer extends MessageComposer {
    private final Habbo habbo;
    private final NickIcons.UserIcons icons;
    private final Prefixes.Prefix prefix;
    private final InfostandDecoration.Decoration decoration;

    public RoomUnitCustomizationComposer(Habbo habbo, NickIcons.UserIcons icons, Prefixes.Prefix prefix, InfostandDecoration.Decoration decoration) {
        this.habbo = habbo;
        this.icons = icons;
        this.prefix = prefix;
        this.decoration = decoration;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.RoomUserDataComposer);
        this.response.appendInt(this.habbo.getRoomUnit() == null ? -1 : this.habbo.getRoomUnit().getId());
        this.response.appendString(this.habbo.getHabboInfo().getLook());
        this.response.appendString(this.habbo.getHabboInfo().getGender().name());
        this.response.appendString(this.habbo.getHabboInfo().getMotto());
        this.response.appendInt(this.habbo.getHabboStats().getAchievementScore());
        this.response.appendInt(this.decoration.background);
        this.response.appendInt(this.decoration.stand);
        this.response.appendInt(this.decoration.overlay);
        this.response.appendInt(this.decoration.cardBackground);
        this.response.appendString(this.icons.activeIconKey());
        this.response.appendString(this.prefix.text);
        this.response.appendString(this.prefix.color);
        this.response.appendString(this.prefix.icon);
        this.response.appendString(this.prefix.effect);
        this.response.appendString(this.prefix.font);
        this.response.appendString(this.icons.displayOrder);
        this.response.appendInt(this.decoration.border);

        return this.response;
    }
}
