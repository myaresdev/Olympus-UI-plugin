package com.myares.olympus.nickicons;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/**
 * USER_NICK_ICONS (7004): the icon catalog with ownership flags, the display order, then the prefix
 * block Olympus-UI reads when bytes remain: custom-prefix limits and prices, the prefix catalog and
 * the prefixes the player owns.
 */
public class UserNickIconsComposer extends MessageComposer {
    private final List<NickIcons.CatalogIcon> catalog;
    private final NickIcons.UserIcons user;
    private final PrefixPricing pricing;
    private final List<Prefixes.CatalogPrefix> prefixCatalog;
    private final List<Prefixes.Prefix> ownedPrefixes;

    public UserNickIconsComposer(List<NickIcons.CatalogIcon> catalog, NickIcons.UserIcons user, PrefixPricing pricing,
                                 List<Prefixes.CatalogPrefix> prefixCatalog, List<Prefixes.Prefix> ownedPrefixes) {
        this.catalog = catalog;
        this.user = user;
        this.pricing = pricing;
        this.prefixCatalog = prefixCatalog;
        this.ownedPrefixes = ownedPrefixes;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(NickIcons.USER_NICK_ICONS);
        write(this.response, this.catalog, this.user, this.pricing, this.prefixCatalog, this.ownedPrefixes);

        return this.response;
    }

    static void write(ServerMessage message, List<NickIcons.CatalogIcon> catalog, NickIcons.UserIcons user, PrefixPricing pricing,
                      List<Prefixes.CatalogPrefix> prefixCatalog, List<Prefixes.Prefix> ownedPrefixes) {
        message.appendInt(catalog.size());

        for (NickIcons.CatalogIcon icon : catalog) {
            message.appendString(icon.iconKey);
            message.appendString(icon.displayName);
            message.appendInt(icon.points);
            message.appendInt(icon.pointsType);
            message.appendInt(user.owned.contains(icon.id) ? 1 : 0);
            message.appendInt(user.activeId == icon.id ? 1 : 0);
            message.appendInt(icon.id);
        }

        message.appendString(user.displayOrder);
        message.appendInt(pricing.maxLength);
        message.appendInt(pricing.credits);
        message.appendInt(pricing.points);
        message.appendInt(pricing.pointsType);
        message.appendInt(pricing.fontCredits);
        message.appendInt(pricing.fontPoints);
        message.appendInt(pricing.fontPointsType);

        message.appendInt(prefixCatalog.size());

        for (Prefixes.CatalogPrefix offer : prefixCatalog) {
            Prefixes.Prefix bought = Prefixes.Prefix.NONE;
            for (Prefixes.Prefix prefix : ownedPrefixes) {
                if (prefix.catalogPrefixId == offer.id) {
                    bought = prefix;
                    break;
                }
            }

            message.appendInt(offer.id);
            message.appendString(offer.displayName);
            message.appendString(offer.text);
            message.appendString(offer.color);
            message.appendString(offer.icon);
            message.appendString(offer.effect);
            message.appendString(offer.font);
            message.appendInt(offer.points);
            message.appendInt(offer.pointsType);
            message.appendInt(bought.id > 0 ? 1 : 0);
            message.appendInt(bought.active ? 1 : 0);
            message.appendInt(bought.id);
        }

        message.appendInt(ownedPrefixes.size());

        for (Prefixes.Prefix prefix : ownedPrefixes) {
            message.appendInt(prefix.id);
            message.appendString(prefix.displayName);
            message.appendString(prefix.text);
            message.appendString(prefix.color);
            message.appendString(prefix.icon);
            message.appendString(prefix.effect);
            message.appendString(prefix.font);
            message.appendInt(prefix.active ? 1 : 0);
            message.appendInt(prefix.custom ? 1 : 0);
            message.appendInt(prefix.points);
            message.appendInt(prefix.pointsType);
            message.appendInt(prefix.catalogPrefixId);
        }
    }
}
