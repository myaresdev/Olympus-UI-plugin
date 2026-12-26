package com.myares.olympus.session;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.gameclients.GameClient;
import com.eu.habbo.habbohotel.messenger.Messenger;
import com.eu.habbo.habbohotel.messenger.MessengerBuddy;
import com.eu.habbo.habbohotel.modtool.ModToolSanctionItem;
import com.eu.habbo.habbohotel.modtool.ModToolSanctions;
import com.eu.habbo.habbohotel.navigation.NavigatorSavedSearch;
import com.eu.habbo.habbohotel.permissions.Permission;
import com.eu.habbo.habbohotel.rooms.RoomManager;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboManager;
import com.eu.habbo.habbohotel.users.clothingvalidation.ClothingValidationManager;
import com.eu.habbo.habbohotel.users.subscriptions.SubscriptionHabboClub;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.incoming.handshake.IsFirstLoginOfDayComposer;
import com.eu.habbo.messages.incoming.handshake.UsernameEvent;
import com.eu.habbo.messages.outgoing.friends.UpdateFriendComposer;
import com.eu.habbo.messages.outgoing.gamecenter.GameCenterAccountInfoComposer;
import com.eu.habbo.messages.outgoing.gamecenter.GameCenterGameListComposer;
import com.eu.habbo.messages.outgoing.generic.alerts.GenericAlertComposer;
import com.eu.habbo.messages.outgoing.generic.alerts.MessagesForYouComposer;
import com.eu.habbo.messages.outgoing.habboway.nux.NewUserIdentityComposer;
import com.eu.habbo.messages.outgoing.handshake.AvailabilityStatusMessageComposer;
import com.eu.habbo.messages.outgoing.handshake.EnableNotificationsComposer;
import com.eu.habbo.messages.outgoing.handshake.PingComposer;
import com.eu.habbo.messages.outgoing.handshake.SecureLoginOKComposer;
import com.eu.habbo.messages.outgoing.inventory.InventoryAchievementsComposer;
import com.eu.habbo.messages.outgoing.inventory.UserEffectsListComposer;
import com.eu.habbo.messages.outgoing.modtool.CfhTopicsMessageComposer;
import com.eu.habbo.messages.outgoing.modtool.ModToolComposer;
import com.eu.habbo.messages.outgoing.modtool.ModToolSanctionInfoComposer;
import com.eu.habbo.messages.outgoing.mysterybox.MysteryBoxKeysComposer;
import com.eu.habbo.messages.outgoing.navigator.NewNavigatorSavedSearchesComposer;
import com.eu.habbo.messages.outgoing.unknown.BuildersClubExpiredComposer;
import com.eu.habbo.messages.outgoing.users.FavoriteRoomsCountComposer;
import com.eu.habbo.messages.outgoing.users.UserAchievementScoreComposer;
import com.eu.habbo.messages.outgoing.users.UserClothesComposer;
import com.eu.habbo.messages.outgoing.users.UserClubComposer;
import com.eu.habbo.messages.outgoing.users.UserHomeRoomComposer;
import com.eu.habbo.messages.outgoing.users.UserPermissionsComposer;
import com.eu.habbo.plugin.events.users.UserGetIPAddressEvent;
import com.eu.habbo.plugin.events.users.UserLoginEvent;
import gnu.trove.map.hash.THashMap;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;

/**
 * A page can open the game socket before the visitor asks for the hotel. The ticket then signs the
 * socket in without the session going online: the user is loaded and gets his own data, but stays out
 * of HabboManager's online map (no hourly credits, pixels, points, achievements, battle pass time),
 * users.online stays 0 and friends are not told. The ordinary ticket (2419) sent on the same socket
 * later finishes the stock login from where it was split. What the client asks in between is answered
 * as usual, except the request that counts the login (streak, achievements): it waits for the visit.
 *
 * Both halves follow Arcturus 3.5.5's SecureLoginEvent; a client that never sends PREPARE_LOGIN gets
 * the stock handler untouched.
 */
public final class StandbyLogin {
    public static final int PREPARE_LOGIN = 9490;
    public static final int SECURE_LOGIN = 2419;
    public static final int LOGIN_COUNT = 3878;

    private static final Logger LOGGER = LoggerFactory.getLogger(StandbyLogin.class);
    private static final AttributeKey<Boolean> PENDING = AttributeKey.valueOf("olympus.standby.pending");
    private static final AttributeKey<Boolean> LOGIN_COUNT_HELD = AttributeKey.valueOf("olympus.standby.logincount");

    private StandbyLogin() {
    }

    public static boolean isPending(Habbo habbo) {
        return habbo != null && habbo.getClient() != null && isPending(habbo.getClient().getChannel());
    }

    static boolean isPending(Channel channel) {
        return channel != null && Boolean.TRUE.equals(channel.attr(PENDING).get());
    }

    static void markPending(Channel channel) {
        channel.attr(PENDING).set(Boolean.TRUE);
    }

    static boolean takePending(Channel channel) {
        return Boolean.TRUE.equals(channel.attr(PENDING).getAndSet(null));
    }

    /** True when the socket is signed in ahead: the login is then counted by goOnline, not now. */
    static boolean holdLoginCount(Channel channel) {
        if (!isPending(channel)) return false;
        channel.attr(LOGIN_COUNT_HELD).set(Boolean.TRUE);
        return true;
    }

    static boolean takeLoginCount(Channel channel) {
        return channel != null && Boolean.TRUE.equals(channel.attr(LOGIN_COUNT_HELD).getAndSet(null));
    }

    /** Brings a friend read at prepare() up to where he is now; true when that changed what the client shows. */
    static boolean syncFriend(MessengerBuddy buddy, boolean online, boolean inRoom) {
        if ((buddy.getOnline() == 1) == online && buddy.inRoom() == inRoom) return false;
        buddy.setOnline(online);
        buddy.inRoom(inRoom);
        return true;
    }

    /** SecureLoginEvent's choice of the room the client walks into after login. */
    static int roomToEnter(boolean nux, boolean retroStyleHomeRoom, int homeRoom, int hotelHomeRoom) {
        if (!nux || retroStyleHomeRoom && homeRoom != 0) return homeRoom;
        if (retroStyleHomeRoom && hotelHomeRoom > 0) return hotelHomeRoom;
        return 0;
    }

    /**
     * Never kicks anyone: a ticket that is unknown, banned or belongs to a user already connected is left
     * unused, so the ordinary login that follows it meets the stock outcome (refusal, clone kick).
     */
    static void prepare(GameClient client, String sso) {
        int userId = userIdForTicket(sso);
        if (userId <= 0) return;
        if (Emulator.getGameServer().getGameClientManager().getHabbo(userId) != null) return;
        if (Emulator.getGameEnvironment().getModToolManager().checkForBan(userId) != null) return;

        Habbo habbo = Emulator.getGameEnvironment().getHabboManager().loadHabbo(sso);
        if (habbo == null) return;

        try {
            habbo.setClient(client);
            client.setHabbo(habbo);

            // Habbo.connect() checks these too, but only at the click: a banned machine must not get a
            // signed-in socket in the meantime.
            assignLoginIp(habbo);
            if (Emulator.getGameEnvironment().getModToolManager().hasMACBan(client)
                    || Emulator.getGameEnvironment().getModToolManager().hasIPBan(habbo.getHabboInfo().getIpLogin())) {
                Emulator.getGameServer().getGameClientManager().disposeClient(client);
                return;
            }

            if (habbo.getHabboInfo().getRank() == null) {
                throw new NullPointerException(habbo.getHabboInfo().getUsername() + " has a NON EXISTING RANK!");
            }
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
            Emulator.getGameServer().getGameClientManager().disposeClient(client);
            return;
        }

        if (ClothingValidationManager.VALIDATE_ON_LOGIN) {
            String validated = ClothingValidationManager.validateLook(habbo);
            if (!validated.equals(habbo.getHabboInfo().getLook())) {
                habbo.getHabboInfo().setLook(validated);
            }
        }

        markPending(client.getChannel());
        client.sendResponses(sessionMessages(habbo));
        client.sendResponse(new InventoryAchievementsComposer());
    }

    static void goOnline(GameClient client) {
        Habbo habbo = client.getHabbo();

        try {
            refreshFriends(client, habbo);

            if (!habbo.connect()) {
                Emulator.getGameServer().getGameClientManager().disposeClient(client);
                return;
            }

            Emulator.getThreading().run(habbo);
            Emulator.getGameEnvironment().getHabboManager().addHabbo(habbo);
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
            Emulator.getGameServer().getGameClientManager().disposeClient(client);
            return;
        }

        // Held back at prepare(): the client enters the room it names as soon as it arrives.
        int roomIdToEnter = roomToEnter(
                habbo.getHabboStats().nux,
                Emulator.getConfig().getBoolean("retro.style.homeroom"),
                habbo.getHabboInfo().getHomeRoom(),
                RoomManager.HOME_ROOM_ID);
        client.sendResponse(new UserHomeRoomComposer(habbo.getHabboInfo().getHomeRoom(), roomIdToEnter));

        applySanctions(client, habbo);

        UserLoginEvent userLoginEvent = new UserLoginEvent(habbo, habbo.getHabboInfo().getIpLogin());
        Emulator.getPluginManager().fireEvent(userLoginEvent);

        if (userLoginEvent.isCancelled()) {
            Emulator.getGameServer().getGameClientManager().disposeClient(client);
            return;
        }

        if (Emulator.getConfig().getBoolean("hotel.welcome.alert.enabled")) {
            String message = HabboManager.WELCOME_MESSAGE
                    .replace("%username%", habbo.getHabboInfo().getUsername())
                    .replace("%user%", habbo.getHabboInfo().getUsername());
            Emulator.getThreading().run(() -> {
                if (Emulator.getConfig().getBoolean("hotel.welcome.alert.oldstyle")) {
                    client.sendResponse(new MessagesForYouComposer(message.split("<br/>")));
                } else {
                    client.sendResponse(new GenericAlertComposer(message));
                }
            }, Emulator.getConfig().getInt("hotel.welcome.alert.delay", 5000));
        }

        if (SubscriptionHabboClub.HC_PAYDAY_ENABLED) {
            SubscriptionHabboClub.processUnclaimed(habbo);
        }

        SubscriptionHabboClub.processClubBadge(habbo);

        Messenger.checkFriendSizeProgress(habbo);

        if (!habbo.getHabboStats().hasGottenDefaultSavedSearches) {
            habbo.getHabboStats().hasGottenDefaultSavedSearches = true;
            Emulator.getThreading().run(habbo.getHabboStats());

            habbo.getHabboInfo().addSavedSearch(new NavigatorSavedSearch("official-root", ""));
            habbo.getHabboInfo().addSavedSearch(new NavigatorSavedSearch("my", ""));
            habbo.getHabboInfo().addSavedSearch(new NavigatorSavedSearch("favorites", ""));

            client.sendResponse(new NewNavigatorSavedSearchesComposer(habbo.getHabboInfo().getSavedSearches()));
        }

        if (takeLoginCount(client.getChannel())) {
            UsernameEvent loginCount = new UsernameEvent();
            loginCount.client = client;
            try {
                loginCount.handle();
            } catch (Exception e) {
                LOGGER.error("Caught exception", e);
            }
        }
    }

    /**
     * Nobody told this session who came and went while it waited, and Habbo.connect() announces it only to
     * the friends it believes online.
     */
    private static void refreshFriends(GameClient client, Habbo habbo) {
        for (MessengerBuddy buddy : habbo.getMessenger().getFriends().values()) {
            Habbo friend = Emulator.getGameServer().getGameClientManager().getHabbo(buddy.getId());
            boolean online = friend != null && friend.isOnline();
            boolean inRoom = online && friend.getHabboInfo().getCurrentRoom() != null;

            if (syncFriend(buddy, online, inRoom)) {
                client.sendResponse(new UpdateFriendComposer(habbo, buddy, 0));
            }
        }
    }

    private static int userIdForTicket(String sso) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT id FROM users WHERE auth_ticket = ? LIMIT 1")) {
            statement.setString(1, sso);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt("id") : 0;
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return 0;
        }
    }

    /** The address part of Habbo.connect(), which also sets the user online. */
    private static void assignLoginIp(Habbo habbo) {
        String ip = "";
        SocketAddress address = habbo.getClient().getChannel().remoteAddress();

        if (!Emulator.getConfig().getBoolean("networking.tcp.proxy") && address instanceof InetSocketAddress) {
            ip = ((InetSocketAddress) address).getAddress().getHostAddress();
        }

        if (Emulator.getPluginManager().isRegistered(UserGetIPAddressEvent.class, true)) {
            UserGetIPAddressEvent event = Emulator.getPluginManager().fireEvent(new UserGetIPAddressEvent(habbo, ip));
            if (event.hasChangedIP()) {
                ip = event.getUpdatedIp();
            }
        }

        if (!ip.isEmpty()) {
            habbo.getHabboInfo().setIpLogin(ip);
        }
    }

    private static ArrayList<ServerMessage> sessionMessages(Habbo habbo) {
        ArrayList<ServerMessage> messages = new ArrayList<>();

        messages.add(new SecureLoginOKComposer().compose());
        messages.add(new UserEffectsListComposer(habbo, habbo.getInventory().getEffectsComponent().effects.values()).compose());
        messages.add(new UserClothesComposer(habbo).compose());
        messages.add(new NewUserIdentityComposer(habbo).compose());
        messages.add(new UserPermissionsComposer(habbo).compose());
        messages.add(new AvailabilityStatusMessageComposer(true, false, true).compose());
        messages.add(new PingComposer().compose());
        messages.add(new EnableNotificationsComposer(Emulator.getConfig().getBoolean("bubblealerts.enabled", true)).compose());
        messages.add(new UserAchievementScoreComposer(habbo).compose());
        messages.add(new IsFirstLoginOfDayComposer(true).compose());
        messages.add(new MysteryBoxKeysComposer().compose());
        messages.add(new BuildersClubExpiredComposer().compose());
        messages.add(new CfhTopicsMessageComposer().compose());
        messages.add(new FavoriteRoomsCountComposer(habbo).compose());
        messages.add(new GameCenterGameListComposer().compose());
        messages.add(new GameCenterAccountInfoComposer(3, 100).compose());
        messages.add(new GameCenterAccountInfoComposer(0, 100).compose());
        messages.add(new UserClubComposer(habbo, SubscriptionHabboClub.HABBO_CLUB, UserClubComposer.RESPONSE_TYPE_LOGIN).compose());

        if (habbo.hasPermission(Permission.ACC_SUPPORTTOOL)) {
            messages.add(new ModToolComposer(habbo).compose());
        }

        return messages;
    }

    private static void applySanctions(GameClient client, Habbo habbo) {
        if (!Emulator.getConfig().getBoolean("hotel.sanctions.enabled")) return;

        ModToolSanctions modToolSanctions = Emulator.getGameEnvironment().getModToolSanctions();
        THashMap<Integer, ArrayList<ModToolSanctionItem>> sanctionsByUser = modToolSanctions.getSanctions(habbo.getHabboInfo().getId());
        ArrayList<ModToolSanctionItem> sanctions = sanctionsByUser.get(habbo.getHabboInfo().getId());

        if (sanctions == null || sanctions.isEmpty()) return;

        ModToolSanctionItem item = sanctions.get(sanctions.size() - 1);

        if (item.sanctionLevel > 0 && item.probationTimestamp != 0 && item.probationTimestamp > Emulator.getIntUnixTimestamp()) {
            client.sendResponse(new ModToolSanctionInfoComposer(habbo));
        } else if (item.sanctionLevel > 0 && item.probationTimestamp != 0 && item.probationTimestamp <= Emulator.getIntUnixTimestamp()) {
            modToolSanctions.updateSanction(item.id, 0);
        }

        if (item.tradeLockedUntil > 0 && item.tradeLockedUntil <= Emulator.getIntUnixTimestamp()) {
            modToolSanctions.updateTradeLockedUntil(item.id, 0);
            habbo.getHabboStats().setAllowTrade(true);
        } else if (item.tradeLockedUntil > 0 && item.tradeLockedUntil > Emulator.getIntUnixTimestamp()) {
            habbo.getHabboStats().setAllowTrade(false);
        }

        if (item.isMuted && item.muteDuration <= Emulator.getIntUnixTimestamp()) {
            modToolSanctions.updateMuteDuration(item.id, 0);
            habbo.unMute();
        } else if (item.isMuted && item.muteDuration > Emulator.getIntUnixTimestamp()) {
            Date muteDuration = new Date((long) item.muteDuration * 1000);
            long diff = muteDuration.getTime() - Emulator.getDate().getTime();
            habbo.mute(Math.toIntExact(diff), false);
        }
    }
}
