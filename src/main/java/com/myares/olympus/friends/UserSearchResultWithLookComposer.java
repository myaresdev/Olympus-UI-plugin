package com.myares.olympus.friends;

import com.eu.habbo.habbohotel.messenger.MessengerBuddy;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.Outgoing;
import gnu.trove.set.hash.THashSet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Same wire format as UserSearchResultComposer (header 973), look sent for offline users too. */
public class UserSearchResultWithLookComposer extends MessageComposer {
    private static final Comparator<MessengerBuddy> COMPARATOR = Comparator
            .comparing((MessengerBuddy b) -> b.getUsername().length())
            .thenComparing((MessengerBuddy b, MessengerBuddy b2) -> b.getUsername().compareToIgnoreCase(b2.getUsername()));

    private final THashSet<MessengerBuddy> users;
    private final THashSet<MessengerBuddy> friends;

    public UserSearchResultWithLookComposer(THashSet<MessengerBuddy> users, THashSet<MessengerBuddy> friends) {
        this.users = users;
        this.friends = friends;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.UserSearchResultComposer);

        List<MessengerBuddy> others = new ArrayList<>();

        for (MessengerBuddy buddy : this.users) {
            if (!this.inFriendList(buddy)) others.add(buddy);
        }

        List<MessengerBuddy> friends = new ArrayList<>(this.friends);

        others.sort(COMPARATOR);
        friends.sort(COMPARATOR);

        this.response.appendInt(friends.size());
        for (MessengerBuddy buddy : friends) appendBuddy(buddy);

        this.response.appendInt(others.size());
        for (MessengerBuddy buddy : others) appendBuddy(buddy);

        return this.response;
    }

    private void appendBuddy(MessengerBuddy buddy) {
        this.response.appendInt(buddy.getId());
        this.response.appendString(buddy.getUsername());
        this.response.appendString(buddy.getMotto());
        this.response.appendBoolean(false);
        this.response.appendBoolean(false);
        this.response.appendString("");
        this.response.appendInt(1);
        this.response.appendString(buddy.getLook());
        this.response.appendString("");
    }

    private boolean inFriendList(MessengerBuddy buddy) {
        for (MessengerBuddy friend : this.friends) {
            if (friend.getUsername().equals(buddy.getUsername())) return true;
        }

        return false;
    }
}
