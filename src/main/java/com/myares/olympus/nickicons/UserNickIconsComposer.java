package com.myares.olympus.nickicons;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/**
 * USER_NICK_ICONS (7004): the icon catalog with ownership flags, then the display order and the
 * prefix block Olympus-UI reads when bytes remain. Prefixes are not served here, so both prefix lists
 * are empty and the custom-prefix prices are zero.
 */
public class UserNickIconsComposer extends MessageComposer {
    private final List<NickIcons.CatalogIcon> catalog;
    private final NickIcons.UserIcons user;

    public UserNickIconsComposer(List<NickIcons.CatalogIcon> catalog, NickIcons.UserIcons user) {
        this.catalog = catalog;
        this.user = user;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(NickIcons.USER_NICK_ICONS);
        this.response.appendInt(this.catalog.size());

        for (NickIcons.CatalogIcon icon : this.catalog) {
            this.response.appendString(icon.iconKey);
            this.response.appendString(icon.displayName);
            this.response.appendInt(icon.points);
            this.response.appendInt(icon.pointsType);
            this.response.appendInt(this.user.owned.contains(icon.id) ? 1 : 0);
            this.response.appendInt(this.user.activeId == icon.id ? 1 : 0);
            this.response.appendInt(icon.id);
        }

        this.response.appendString(this.user.displayOrder);
        this.response.appendInt(0); // custom prefix max length
        this.response.appendInt(0); // custom prefix price (credits)
        this.response.appendInt(0); // custom prefix price (points)
        this.response.appendInt(0); // custom prefix points type
        this.response.appendInt(0); // font price (credits)
        this.response.appendInt(0); // font price (points)
        this.response.appendInt(0); // font points type
        this.response.appendInt(0); // catalog prefixes
        this.response.appendInt(0); // owned prefixes

        return this.response;
    }
}
