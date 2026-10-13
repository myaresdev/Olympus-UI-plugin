package com.myares.olympus.friends;

import com.eu.habbo.habbohotel.messenger.MessengerBuddy;
import com.eu.habbo.habbohotel.users.HabboGender;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.Outgoing;
import gnu.trove.set.hash.THashSet;

import java.util.ArrayList;
import java.util.Collection;

/**
 * Same wire format as FriendsComposer (header 3130). The stock composer blanks
 * the look of offline friends; the Olympus-UI friends dock shows offline avatars,
 * so the look is always sent.
 */
public class FriendsWithLookComposer extends MessageComposer {
    private final int totalPages;
    private final int pageIndex;
    private final Collection<MessengerBuddy> friends;

    public FriendsWithLookComposer(int totalPages, int pageIndex, Collection<MessengerBuddy> friends) {
        this.totalPages = totalPages;
        this.pageIndex = pageIndex;
        this.friends = friends;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.FriendsComposer);

        this.response.appendInt(this.totalPages);
        this.response.appendInt(this.pageIndex);
        this.response.appendInt(this.friends.size());

        for (MessengerBuddy row : this.friends) {
            this.response.appendInt(row.getId());
            this.response.appendString(row.getUsername());
            this.response.appendInt(row.getGender().equals(HabboGender.M) ? 0 : 1);
            this.response.appendBoolean(row.getOnline() == 1);
            this.response.appendBoolean(row.inRoom());
            this.response.appendString(row.getLook());
            this.response.appendInt(row.getCategoryId());
            this.response.appendString(row.getMotto());
            this.response.appendString("");
            this.response.appendString("");
            this.response.appendBoolean(false);
            this.response.appendBoolean(false);
            this.response.appendBoolean(false);
            this.response.appendShort(row.getRelation());
        }

        return this.response;
    }

    public static ArrayList<ServerMessage> getMessagesForBuddyList(Collection<MessengerBuddy> buddies) {
        ArrayList<ServerMessage> messages = new ArrayList<>();
        THashSet<MessengerBuddy> friends = new THashSet<>();

        int totalPages = (int) Math.ceil(buddies.size() / 750.0);
        int page = 0;

        for (MessengerBuddy buddy : buddies) {
            friends.add(buddy);

            if (friends.size() == 750) {
                messages.add(new FriendsWithLookComposer(totalPages, page, friends).compose());
                friends = new THashSet<>();
                page++;
            }
        }

        if (page == 0 || friends.size() > 0) {
            messages.add(new FriendsWithLookComposer(totalPages, page, friends).compose());
        }

        return messages;
    }
}
