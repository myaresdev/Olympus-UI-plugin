package com.myares.olympus;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.rooms.RoomChatMessage;
import com.eu.habbo.habbohotel.rooms.RoomChatType;
import com.eu.habbo.habbohotel.users.DanceType;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.PacketManager;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.networking.gameserver.GameServer;
import com.eu.habbo.plugin.EventHandler;
import com.eu.habbo.plugin.EventListener;
import com.eu.habbo.plugin.HabboPlugin;
import com.eu.habbo.plugin.events.emulator.EmulatorConfigUpdatedEvent;
import com.eu.habbo.plugin.events.emulator.EmulatorLoadedEvent;
import com.eu.habbo.plugin.events.emulator.EmulatorStartShutdownEvent;
import com.eu.habbo.plugin.events.emulator.OutgoingPacketEvent;
import com.eu.habbo.plugin.events.furniture.FurnitureBuildheightEvent;
import com.eu.habbo.plugin.events.furniture.FurnitureMovedEvent;
import com.eu.habbo.habbohotel.commands.CommandHandler;
import com.eu.habbo.habbohotel.commands.EjectAllCommand;
import com.eu.habbo.habbohotel.commands.PickallCommand;
import com.eu.habbo.plugin.events.furniture.FurniturePickedUpEvent;
import com.eu.habbo.plugin.events.furniture.FurniturePlacedEvent;
import com.eu.habbo.plugin.events.furniture.wired.WiredStackTriggeredEvent;
import com.eu.habbo.plugin.events.rooms.RoomLoadedEvent;
import com.eu.habbo.plugin.events.rooms.RoomUnloadedEvent;
import com.eu.habbo.plugin.events.rooms.UserVoteRoomEvent;
import com.eu.habbo.plugin.events.support.SupportUserBannedEvent;
import com.eu.habbo.plugin.events.trading.TradeConfirmEvent;
import com.eu.habbo.plugin.events.users.UserCommandEvent;
import com.eu.habbo.plugin.events.users.UserExecuteCommandEvent;
import com.eu.habbo.plugin.events.users.UserPublishPictureEvent;
import com.eu.habbo.plugin.events.users.UserPurchasePictureEvent;
import com.eu.habbo.plugin.events.users.HabboAddedToRoomEvent;
import com.eu.habbo.plugin.events.users.UserDisconnectEvent;
import com.eu.habbo.plugin.events.users.UserEnterRoomEvent;
import com.eu.habbo.plugin.events.users.UserExitRoomEvent;
import com.eu.habbo.plugin.events.users.UserGetIPAddressEvent;
import com.eu.habbo.plugin.events.users.UserIdleEvent;
import com.eu.habbo.plugin.events.users.UserLoginEvent;
import com.eu.habbo.plugin.events.users.UserRankChangedEvent;
import com.eu.habbo.plugin.events.users.UserRespectedEvent;
import com.eu.habbo.plugin.events.users.UserRightsGivenEvent;
import com.eu.habbo.plugin.events.users.UserRightsTakenEvent;
import com.eu.habbo.plugin.events.users.UserTalkEvent;
import com.eu.habbo.plugin.events.users.achievements.UserAchievementLeveledEvent;
import com.eu.habbo.plugin.events.users.catalog.UserCatalogItemPurchasedEvent;
import com.eu.habbo.plugin.events.users.friends.UserAcceptFriendRequestEvent;
import com.myares.olympus.attachments.SaveVoiceMessageEvent;
import com.myares.olympus.attachments.SendChatGifEvent;
import com.myares.olympus.badges.BadgeAdmin;
import com.myares.olympus.badges.BadgeInfo;
import com.myares.olympus.badges.BadgeLeaderboard;
import com.myares.olympus.badges.GetBadgeInfoEvent;
import com.myares.olympus.badges.RequestBadgeAdminPageEvent;
import com.myares.olympus.badges.RequestBadgeLeaderboardEvent;
import com.myares.olympus.badges.SetBadgeRarityEvent;
import com.myares.olympus.badges.UploadBadgeEvent;
import com.myares.olympus.badges.UserWearBadgeSlotsEvent;
import com.myares.olympus.battlepass.BattlePassManager;
import com.myares.olympus.battlepass.BattlePassTask;
import com.myares.olympus.battlepass.ClaimBattlePassTierEvent;
import com.myares.olympus.battlepass.RequestBattlePassAdminEvent;
import com.myares.olympus.battlepass.RequestBattlePassEvent;
import com.myares.olympus.battlepass.SaveBattlePassSeasonEvent;
import com.myares.olympus.battlepass.SaveBattlePassTasksEvent;
import com.myares.olympus.battlepass.SaveBattlePassTiersEvent;
import com.myares.olympus.battlepass.TrackedRoomUserActionEvent;
import com.myares.olympus.gram.GetGramCommentsEvent;
import com.myares.olympus.gram.GetGramFeedEvent;
import com.myares.olympus.gram.GetGramPhotosEvent;
import com.myares.olympus.gram.GetGramProfileEvent;
import com.myares.olympus.gram.Gram;
import com.myares.olympus.gram.GramCommentEvent;
import com.myares.olympus.gram.GramDeleteCommentEvent;
import com.myares.olympus.gram.GramFollowEvent;
import com.myares.olympus.gram.GramLikeEvent;
import com.myares.olympus.gram.GramPublishPhotoEvent;
import com.myares.olympus.gram.GramPublishTextEvent;
import com.myares.olympus.messenger.ClearMessengerConversationEvent;
import com.myares.olympus.messenger.DeleteMessengerMessageEvent;
import com.myares.olympus.messenger.MarkMessengerReadEvent;
import com.myares.olympus.messenger.OlympusMessenger;
import com.myares.olympus.messenger.RequestMessengerConversationsEvent;
import com.myares.olympus.messenger.RequestMessengerHistoryEvent;
import com.myares.olympus.messenger.SendMessengerMessageEvent;
import com.myares.olympus.camera.SaveRoomPictureEvent;
import com.myares.olympus.camera.SaveRoomThumbnailEvent;
import com.myares.olympus.catalog.ClubExtendConfirmEvent;
import com.myares.olympus.commands.AvailableCommandsComposer;
import com.myares.olympus.credits.Credits;
import com.myares.olympus.credits.CreditsResponseEvent;
import com.myares.olympus.custombadges.CustomBadgeDeleteEvent;
import com.myares.olympus.custombadges.CustomBadgeSaveEvent;
import com.myares.olympus.custombadges.CustomBadgeTextsRequestEvent;
import com.myares.olympus.custombadges.CustomBadges;
import com.myares.olympus.db.DatabaseCheck;
import com.myares.olympus.custombadges.CustomBadgesRequestEvent;
import com.myares.olympus.discord.DiscordLinkRequestEvent;
import com.myares.olympus.discord.DiscordLinks;
import com.myares.olympus.discord.DiscordStatusRequestEvent;
import com.myares.olympus.discord.DiscordUnlinkEvent;
import com.myares.olympus.emustats.EmuStats;
import com.myares.olympus.emustats.EmuStatsRequestEvent;
import com.myares.olympus.events.AskForEventEvent;
import com.myares.olympus.events.DeleteScheduledEventEvent;
import com.myares.olympus.events.EventsSchedule;
import com.myares.olympus.events.RequestEventsScheduleEvent;
import com.myares.olympus.events.RequestUpcomingEventsEvent;
import com.myares.olympus.events.SaveScheduledEventEvent;
import com.myares.olympus.footprint.FootprintHook;
import com.myares.olympus.snowwar.SnowWarManager;
import com.myares.olympus.snowwar.SnowWarPackets;
import com.myares.olympus.snowwar.SnowWarSaveCommand;
import com.myares.olympus.friends.ConsoleTypingEvent;
import com.myares.olympus.friends.MarkConsoleReadEvent;
import com.myares.olympus.friends.RequestFriendRoomsEvent;
import com.myares.olympus.friends.RequestInitFriendsWithLookEvent;
import com.myares.olympus.friends.SearchUserWithLookEvent;
import com.myares.olympus.habbicons.UseHabbiconEvent;
import com.myares.olympus.hotelview.HotelViewLanding;
import com.myares.olympus.hotelview.HotelViewLandingRequestEvent;
import com.myares.olympus.hotelview.HotelViewLandingResetVotesEvent;
import com.myares.olympus.hotelview.HotelViewLandingSaveEvent;
import com.myares.olympus.hotelview.HotelViewLandingSaveSceneEvent;
import com.myares.olympus.hotelview.HotelViewLandingVoteEvent;
import com.myares.olympus.hotelview.ReceptionImages;
import com.myares.olympus.hotelview.RequestReceptionImagesEvent;
import com.myares.olympus.hotelview.UploadReceptionImageEvent;
import com.myares.olympus.infostand.InfostandDecoration;
import com.myares.olympus.infostand.SaveInfostandDecorationEvent;
import com.myares.olympus.nickicons.DeletePrefixEvent;
import com.myares.olympus.nickicons.NickIcons;
import com.myares.olympus.nickicons.Prefixes;
import com.myares.olympus.nickicons.PurchaseCatalogPrefixEvent;
import com.myares.olympus.nickicons.PurchaseNickIconEvent;
import com.myares.olympus.nickicons.PurchasePrefixEvent;
import com.myares.olympus.nickicons.RequestNickIconsEvent;
import com.myares.olympus.nickicons.RequestPrefixesEvent;
import com.myares.olympus.nickicons.SetActiveNickIconEvent;
import com.myares.olympus.nickicons.SetActivePrefixEvent;
import com.myares.olympus.nickicons.SetDisplayOrderEvent;
import com.myares.olympus.hotlooks.GetHotLooksEvent;
import com.myares.olympus.hotlooks.HotLooks;
import com.myares.olympus.inventory.FurniDelivery;
import com.myares.olympus.inventory.GiveFurni;
import com.myares.olympus.inventory.RequestInventoryItemsDeleteEvent;
import com.myares.olympus.marketplace.CancelAllOffersEvent;
import com.myares.olympus.marketplace.ClearOwnHistoryEvent;
import com.myares.olympus.marketplace.MarketplaceBatch;
import com.myares.olympus.marketplace.SellMultipleItemsEvent;
import com.myares.olympus.mentions.DeleteMentionEvent;
import com.myares.olympus.mentions.MarkMentionsReadEvent;
import com.myares.olympus.mentions.MentionManager;
import com.myares.olympus.mentions.RequestMentionsEvent;
import com.myares.olympus.navigator.OfficialRooms;
import com.myares.olympus.navigator.RequestOfficialRoomsEvent;
import com.myares.olympus.pluginui.PluginUi;
import com.myares.olympus.pluginui.PluginUiRequestEvent;
import com.myares.olympus.pluginui.PluginUiSendEvent;
import com.myares.olympus.profile.BlockUserEvent;
import com.myares.olympus.profile.GetBlockedUsersEvent;
import com.myares.olympus.profile.RequestMeMenuSettingsEvent;
import com.myares.olympus.profile.RequestUserProfileEvent;
import com.myares.olympus.profile.SaveChatPreferencesEvent;
import com.myares.olympus.profile.SaveGamePrivacySettingsEvent;
import com.myares.olympus.profile.SaveOnlineIndicatorPreferenceEvent;
import com.myares.olympus.profile.SaveWiredMenuSettingsEvent;
import com.myares.olympus.profile.UnblockUserEvent;
import com.myares.olympus.profile.UserBlocks;
import com.myares.olympus.profile.UserPreferences;
import com.myares.olympus.profile.UserPreferencesCommand;
import com.myares.olympus.rarevalues.RareValuesCatalog;
import com.myares.olympus.rarevalues.RequestRareValuesEvent;
import com.myares.olympus.rooms.BuildersToolMoveEvent;
import com.myares.olympus.rooms.RequestRoomSettingsOwnerEvent;
import com.myares.olympus.rooms.RoomRequestBannedUsersOwnerEvent;
import com.myares.olympus.rooms.floorplan.FloorPlanSaveEvent;
import com.myares.olympus.rooms.paint.RoomPaintReset;
import com.myares.olympus.rooms.paint.RoomRemoveBackgroundEvent;
import com.myares.olympus.rooms.paint.RoomRemovePaintEvent;
import com.myares.olympus.rooms.style.BuildersToolRoomStyleEvent;
import com.myares.olympus.rooms.style.BuildersToolStyleEvent;
import com.myares.olympus.rooms.style.FurniStyleManager;
import com.myares.olympus.rooms.ambient.RoomAmbientManager;
import com.myares.olympus.rooms.ambient.SetRoomAmbientEvent;
import com.myares.olympus.rooms.surface.RoomSurfaceStyleManager;
import com.myares.olympus.rooms.surface.SetRoomSurfaceStyleEvent;
import com.myares.olympus.rooms.walktile.BuildersToolRoomWalkTileEvent;
import com.myares.olympus.rooms.walktile.BuildersToolWalkTileEvent;
import com.myares.olympus.rooms.walktile.WalkTileManager;
import com.myares.olympus.rooms.queue.ChangeQueueEvent;
import com.myares.olympus.rooms.queue.RequestRoomLoadQueueEvent;
import com.myares.olympus.rooms.queue.RoomQueue;
import com.myares.olympus.session.DisconnectReasonComposer;
import com.myares.olympus.session.DisconnectReasons;
import com.myares.olympus.session.PrepareLoginEvent;
import com.myares.olympus.session.StandbyLogin;
import com.myares.olympus.session.StandbySecureLoginEvent;
import com.myares.olympus.session.StandbyUsernameEvent;
import com.myares.olympus.ui.UiHttpServer;
import com.myares.olympus.wardrobe.SaveWardrobeUnlimitedEvent;
import com.myares.olympus.websocket.WebSocketServer;
import com.myares.olympus.wired.WiredAccess;
import com.myares.olympus.wired.WiredEnvironmentComposer;
import com.myares.olympus.wired.WiredFurniRuntimeStateRequestEvent;
import com.myares.olympus.wired.WiredMonitor;
import com.myares.olympus.wired.WiredMonitorRequestEvent;
import com.myares.olympus.wired.WiredRoomSettingsRequestEvent;
import com.myares.olympus.wired.WiredRoomSettingsSaveEvent;
import com.myares.olympus.wired.WiredUserInspectMoveEvent;
import com.myares.olympus.wired.WiredUserVariablesRequestEvent;
import com.myares.olympus.wordfilter.AddCustomFilterWordEvent;
import com.myares.olympus.wordfilter.ChatMasking;
import com.myares.olympus.wordfilter.GetCustomFilterEvent;
import com.myares.olympus.wordfilter.RemoveCustomFilterWordEvent;
import com.myares.olympus.wordfilter.UserWordFilter;
import com.myares.olympus.wheel.WheelAdminGetPrizesEvent;
import com.myares.olympus.wheel.WheelAdminSavePrizesEvent;
import com.myares.olympus.wheel.WheelBuySpinEvent;
import com.myares.olympus.wheel.WheelManager;
import com.myares.olympus.wheel.WheelOpenEvent;
import com.myares.olympus.wheel.WheelSpinEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public class OlympusUiPlugin extends HabboPlugin implements EventListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(OlympusUiPlugin.class);

    public static final int REQUEST_FRIEND_ROOMS = 4910;
    public static final int FRIEND_ROOMS = 4910;

    /* Nitro's private-chat extras: no emulator implements them, the plugin relays them between friends. */
    public static final int MARK_CONSOLE_READ = 4085;
    public static final int CONSOLE_READ_RECEIPT = 4086;
    public static final int CONSOLE_TYPING = 4087;
    public static final int FRIEND_TYPING = 4088;

    /* Nitro's AvailableCommandsEvent: no emulator sends it, so the chat popover only knew client-side commands. */
    public static final int AVAILABLE_COMMANDS = 4050;

    /* Chat bar "+" menu: a Klipy GIF or a recorded voice message spoken as a marker line. */
    public static final int SEND_CHAT_GIF = 4090;
    public static final int SAVE_VOICE_MESSAGE = 4091;

    private static final int REQUEST_INIT_FRIENDS = 2781;
    private static final int SEARCH_USER = 1210;
    private static final int USER_WEAR_BADGE = 644;
    private static final int SAVE_WARDROBE = 800;
    private static final int RENDER_ROOM_THUMBNAIL = 1982;
    private static final int RENDER_ROOM_PICTURE = 3226;
    private static final int DELETE_INVENTORY_ITEMS = 10018;
    private static final int REQUEST_ROOM_SETTINGS = 3129;
    private static final int REQUEST_ROOM_BANNED_USERS = 2267;

    /* Room.talk runs right after UserTalkEvent on the same thread; by then it has
       flagged commands, which must not become mentions. */
    private static final long MENTION_DELAY_MS = 200;

    private WebSocketServer webSocketServer;
    private UiHttpServer uiHttpServer;

    @Override
    public void onEnable() {
        Emulator.getPluginManager().registerEvents(this, this);

        // A plugin (re)loaded at runtime never sees EmulatorLoadedEvent.
        if (Emulator.isReady && !Emulator.isShuttingDown) {
            install();
        }
    }

    @Override
    public void onDisable() {
        stopUiServer();
        stopWebSocket();
    }

    @Override
    public boolean hasPermission(Habbo habbo, String key) {
        return false;
    }

    /* fireEvent invokes handlers on the plugin instance: the Builders Tool hooks are declared here. */
    @EventHandler
    public void onFurnitureMoved(FurnitureMovedEvent event) {
        BuildersToolMoveEvent.onFurnitureMoved(event);
        FootprintHook.onFurnitureMoved(event);
    }

    /* A furni may occupy tiles that are not a rectangle: see FootprintHook. */
    @EventHandler
    public void onFurniturePlaced(FurniturePlacedEvent event) {
        FootprintHook.onFurniturePlaced(event);
    }

    @EventHandler
    public void onRoomLoaded(RoomLoadedEvent event) {
        FootprintHook.onRoomLoaded(event.room);
    }

    @EventHandler
    public void onFurnitureBuildheight(FurnitureBuildheightEvent event) {
        BuildersToolMoveEvent.onFurnitureBuildheight(event);
    }

    /* Fires before the floor items are sent; the renderer parks the styles until the objects exist. */
    @EventHandler
    public void onHabboAddedToRoom(HabboAddedToRoomEvent event) {
        FurniStyleManager.sendRoomStyles(event.habbo, event.room);
        RoomSurfaceStyleManager.sendRoomStyle(event.habbo, event.room);
        RoomAmbientManager.sendRoomAmbient(event.habbo, event.room);
        event.habbo.getClient().sendResponse(new WiredEnvironmentComposer());
        NickIcons.onHabboAddedToRoom(event.habbo, event.room);
        BattlePassManager.get().onRoomEntered(event.habbo, event.room.getId());
    }

    /* A session signed in ahead of the visit is not online: it must not show up in a room either. */
    @EventHandler
    public void onUserEnterRoom(UserEnterRoomEvent event) {
        if (StandbyLogin.isPending(event.habbo)) {
            event.setCancelled(true);
        }
    }

    /* Fires before the room drops the leaver: the queue admits the next visitor once the slot is really free. */
    @EventHandler
    public void onUserExitRoom(UserExitRoomEvent event) {
        if (event.habbo != null) {
            RoomQueue.onSlotFreed(event.habbo.getHabboInfo().getCurrentRoom());
        }
    }

    /* Bulk pick-ups bypass the per-item cancel: clear the walk tiles first, then sweep any leftover. */
    @EventHandler
    public void onUserExecuteCommand(UserExecuteCommandEvent event) {
        if (!(event.command instanceof PickallCommand) && !(event.command instanceof EjectAllCommand)) return;

        Room room = event.habbo.getHabboInfo().getCurrentRoom();
        if (room != null) WalkTileManager.removeAll(room);
    }

    @EventHandler
    public void onUserCommand(UserCommandEvent event) {
        WalkTileManager.purgeInventory(event.habbo);
    }

    /* Wired Creator Tools: the only load figure Arcturus exposes is the stack count, enforced as a cap. */
    @EventHandler
    public void onWiredStackTriggered(WiredStackTriggeredEvent event) {
        if (!WiredMonitor.onStackTriggered(event)) event.setCancelled(true);
    }

    @EventHandler
    public void onUserRightsGiven(UserRightsGivenEvent event) {
        if (event.habbo != null) WiredAccess.publish(event.habbo.getHabboInfo().getCurrentRoom());
    }

    @EventHandler
    public void onUserRightsTaken(UserRightsTakenEvent event) {
        if (event.habbo != null) WiredAccess.publish(event.habbo.getHabboInfo().getCurrentRoom());
    }

    @EventHandler
    public void onRoomUnloaded(RoomUnloadedEvent event) {
        WiredAccess.forget(event.room);
        WiredMonitor.forget(event.room);
    }

    @EventHandler
    public void onFurniturePickedUp(FurniturePickedUpEvent event) {
        FurniStyleManager.delete(event.furniture.getId());

        if (WalkTileManager.isWalkTile(event.furniture)) {
            event.setCancelled(true);
            Room room = event.furniture.getRoomId() == 0 ? null
                    : Emulator.getGameEnvironment().getRoomManager().getRoom(event.furniture.getRoomId());
            if (room != null) WalkTileManager.remove(room, event.furniture);
        }
    }

    /* Plugins are enabled before the GameServer exists, so the packet table
       can only be touched once the emulator reports itself loaded. */
    @EventHandler
    public void onEmulatorLoaded(EmulatorLoadedEvent event) {
        install();
    }

    @EventHandler
    public void onStartShutdown(EmulatorStartShutdownEvent event) {
        DisconnectReasons.sendToEveryone(DisconnectReasonComposer.HOTEL_CLOSED);
        stopUiServer();
        stopWebSocket();
    }

    /* ModToolManager.ban fires this before disposing the client, so the reason still gets through. */
    @EventHandler
    public void onUserBanned(SupportUserBannedEvent event) {
        DisconnectReasons.send(event.target, DisconnectReasonComposer.JUST_BANNED);
    }

    /* Per-recipient view of a shared packet: the word filter mask, and the clone-kick alert as disconnect reason. */
    @EventHandler
    public void onOutgoingPacket(OutgoingPacketEvent event) {
        if (event.habbo == null || event.getComposer() == null) return;

        if (ChatMasking.isChatPacket(event.getComposer())) {
            ServerMessage masked = ChatMasking.maskFor(event.habbo, event.getComposer(), event.getOriginalMessage());
            if (masked != null) event.setCustomMessage(masked);
            return;
        }

        if (DisconnectReasons.isConcurrentLoginAlert(event.getComposer())) {
            DisconnectReasons.send(event.habbo, DisconnectReasonComposer.CONCURRENT_LOGIN);
        }
    }

    @EventHandler
    public void onConfigUpdated(EmulatorConfigUpdatedEvent event) {
        if (webSocketServer != null) {
            webSocketServer.reloadConfig(Emulator.getConfig());
        }
        if (uiHttpServer != null) {
            uiHttpServer.reloadConfig(Emulator.getConfig());
        }
    }

    @EventHandler
    public void onUserTalk(UserTalkEvent event) {
        if (event.isCancelled() || event.chatType == RoomChatType.WHISPER) return;

        Habbo habbo = event.habbo;
        RoomChatMessage message = event.chatMessage;

        if (habbo == null || message == null || message.getMessage() == null) return;

        boolean mentions = message.getMessage().indexOf('@') >= 0;

        Emulator.getThreading().run(() -> {
            if (message.isCommand) return;

            BattlePassManager.get().trackTask(habbo, BattlePassTask.CHAT, 1);

            if (mentions) MentionManager.get().process(habbo, habbo.getHabboInfo().getCurrentRoom(), message.getMessage());
        }, MENTION_DELAY_MS);
    }

    /* The dance packet fires this for "stop dancing" too, after the unit already holds the new dance. */
    @EventHandler
    public void onUserIdle(UserIdleEvent event) {
        if (event.isCancelled() || event.habbo == null || event.reason != UserIdleEvent.IdleReason.DANCE) return;
        if (event.habbo.getRoomUnit() == null || event.habbo.getRoomUnit().getDanceType() == DanceType.NONE) return;

        BattlePassManager.get().trackTask(event.habbo, BattlePassTask.DANCE, 1);
    }

    @EventHandler
    public void onUserRespected(UserRespectedEvent event) {
        if (event.isCancelled() || event.from == null) return;

        BattlePassManager.get().trackTask(event.from, BattlePassTask.RESPECT, 1);
    }

    @EventHandler
    public void onCatalogItemPurchased(UserCatalogItemPurchasedEvent event) {
        if (event.isCancelled() || event.habbo == null) return;

        BattlePassManager.get().trackTask(event.habbo, BattlePassTask.PURCHASE, 1);
    }

    /* The emulator fires this for who accepts, and only while the other user is online. */
    @EventHandler
    public void onUserAcceptFriendRequest(UserAcceptFriendRequestEvent event) {
        if (event.isCancelled()) return;

        BattlePassManager.get().trackTask(event.habbo, BattlePassTask.ADD_FRIEND, 1);
    }

    /* Fired once both sides confirmed. A trade with nothing in it would finish the task for free. */
    @EventHandler
    public void onTradeConfirm(TradeConfirmEvent event) {
        if (event.userOne.getItems().isEmpty() && event.userTwo.getItems().isEmpty()) return;

        BattlePassManager.get().trackTask(event.userOne.getHabbo(), BattlePassTask.TRADE, 1);
        BattlePassManager.get().trackTask(event.userTwo.getHabbo(), BattlePassTask.TRADE, 1);
    }

    @EventHandler
    public void onUserPurchasePicture(UserPurchasePictureEvent event) {
        if (event.isCancelled()) return;

        BattlePassManager.get().trackTask(event.habbo, BattlePassTask.PHOTO, 1);
    }

    @EventHandler
    public void onUserVoteRoom(UserVoteRoomEvent event) {
        if (event.isCancelled()) return;

        BattlePassManager.get().trackTask(event.habbo, BattlePassTask.VOTE_ROOM, 1);
    }

    @EventHandler
    public void onUserAchievementLeveled(UserAchievementLeveledEvent event) {
        if (event.isCancelled()) return;

        BattlePassManager.get().trackTask(event.habbo, BattlePassTask.ACHIEVEMENT, 1);
    }

    @EventHandler
    public void onUserLogin(UserLoginEvent event) {
        if (event.habbo != null && !event.isCancelled()) {
            BattlePassManager.get().onLogin(event.habbo);
            sendAvailableCommands(event.habbo);
            Credits.challenge(event.habbo);
            EventsSchedule.sendUpcoming(event.habbo);
            FurniDelivery.onLogin(event.habbo);
        }
    }

    @EventHandler
    public void onUserRankChanged(UserRankChangedEvent event) {
        if (event.habbo != null) {
            sendAvailableCommands(event.habbo);
        }
    }

    private static void sendAvailableCommands(Habbo habbo) {
        if (habbo.getClient() != null) {
            habbo.getClient().sendResponse(new AvailableCommandsComposer(habbo));
        }
    }

    @EventHandler
    public void onUserDisconnect(UserDisconnectEvent event) {
        if (event.habbo != null) {
            Credits.forget(event.habbo.getHabboInfo().getId());
            MentionManager.get().forgetPreferences(event.habbo.getHabboInfo().getId());
            UserWordFilter.forget(event.habbo.getHabboInfo().getId());
            WheelManager.get().forget(event.habbo.getHabboInfo().getId());
            BattlePassManager.get().onDisconnect(event.habbo);
            RoomQueue.leave(event.habbo, false);
            SnowWarManager.getInstance().onDisconnect(event.habbo);
            RoomQueue.onSlotFreed(event.habbo.getHabboInfo().getCurrentRoom());
        }
    }

    @EventHandler
    public void onUserGetIp(UserGetIPAddressEvent event) {
        String ip = event.habbo.getClient().getChannel().attr(WebSocketServer.CLIENT_IP).get();
        if (ip != null && !ip.isEmpty()) {
            event.setUpdatedIp(ip);
        }
    }

    /* the camera checkout's "publish" lands in camera_web; the same photo becomes a gram post */
    @EventHandler
    public void onUserPublishPicture(UserPublishPictureEvent event) {
        if (event.isCancelled()) return;

        Gram.publishCameraPhoto(event.habbo, event.URL, event.roomId);
    }

    private void install() {
        DatabaseCheck.run();
        BattlePassManager.get().trackOnlineUsers();
        installPacketHandlers();
        Emulator.getRconServer().addRCONMessage(FurniDelivery.RCON_KEY, GiveFurni.class);
        Emulator.getRconServer().addRCONMessage(UserPreferences.RCON_KEY, UserPreferencesCommand.class);
        FootprintHook.installInLoadedRooms();
        startWebSocket();
        startUiServer();
    }

    private void installPacketHandlers() {
        PacketManager packets = Emulator.getGameServer().getPacketManager();

        try {
            PacketOverrides.replaceHandler(packets, REQUEST_FRIEND_ROOMS, RequestFriendRoomsEvent.class);
            PacketOverrides.replaceHandler(packets, REQUEST_INIT_FRIENDS, RequestInitFriendsWithLookEvent.class);
            PacketOverrides.replaceHandler(packets, SEARCH_USER, SearchUserWithLookEvent.class);
            PacketOverrides.replaceHandler(packets, USER_WEAR_BADGE, UserWearBadgeSlotsEvent.class);
            PacketOverrides.replaceHandler(packets, SAVE_WARDROBE, SaveWardrobeUnlimitedEvent.class);
            PacketOverrides.replaceHandler(packets, RENDER_ROOM_THUMBNAIL, SaveRoomThumbnailEvent.class);
            PacketOverrides.replaceHandler(packets, RENDER_ROOM_PICTURE, SaveRoomPictureEvent.class);
            PacketOverrides.replaceHandler(packets, DELETE_INVENTORY_ITEMS, RequestInventoryItemsDeleteEvent.class);
            PacketOverrides.replaceHandler(packets, REQUEST_ROOM_SETTINGS, RequestRoomSettingsOwnerEvent.class);
            PacketOverrides.replaceHandler(packets, REQUEST_ROOM_BANNED_USERS, RoomRequestBannedUsersOwnerEvent.class);
            PacketOverrides.replaceHandler(packets, MentionManager.REQUEST_MENTIONS, RequestMentionsEvent.class);
            PacketOverrides.replaceHandler(packets, MentionManager.MARK_MENTIONS_READ, MarkMentionsReadEvent.class);
            PacketOverrides.replaceHandler(packets, MentionManager.DELETE_MENTION, DeleteMentionEvent.class);
            PacketOverrides.replaceHandler(packets, MARK_CONSOLE_READ, MarkConsoleReadEvent.class);
            PacketOverrides.replaceHandler(packets, CONSOLE_TYPING, ConsoleTypingEvent.class);
            PacketOverrides.replaceHandler(packets, BattlePassManager.REQUEST_BATTLE_PASS, RequestBattlePassEvent.class);
            PacketOverrides.replaceHandler(packets, BattlePassManager.CLAIM_BATTLE_PASS_TIER, ClaimBattlePassTierEvent.class);
            PacketOverrides.replaceHandler(packets, BattlePassManager.REQUEST_BATTLE_PASS_ADMIN, RequestBattlePassAdminEvent.class);
            PacketOverrides.replaceHandler(packets, BattlePassManager.SAVE_BATTLE_PASS_SEASON, SaveBattlePassSeasonEvent.class);
            PacketOverrides.replaceHandler(packets, BattlePassManager.SAVE_BATTLE_PASS_TIERS, SaveBattlePassTiersEvent.class);
            PacketOverrides.replaceHandler(packets, BattlePassManager.SAVE_BATTLE_PASS_TASKS, SaveBattlePassTasksEvent.class);
            PacketOverrides.replaceHandler(packets, TrackedRoomUserActionEvent.HEADER, TrackedRoomUserActionEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.GET_FEED, GetGramFeedEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.LIKE, GramLikeEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.GET_COMMENTS, GetGramCommentsEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.COMMENT, GramCommentEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.DELETE_COMMENT, GramDeleteCommentEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.GET_PHOTOS, GetGramPhotosEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.PUBLISH_PHOTO, GramPublishPhotoEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.PUBLISH_TEXT, GramPublishTextEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.GET_PROFILE, GetGramProfileEvent.class);
            PacketOverrides.replaceHandler(packets, Gram.FOLLOW, GramFollowEvent.class);
            PacketOverrides.replaceHandler(packets, OlympusMessenger.REQUEST_CONVERSATIONS, RequestMessengerConversationsEvent.class);
            PacketOverrides.replaceHandler(packets, OlympusMessenger.REQUEST_HISTORY, RequestMessengerHistoryEvent.class);
            PacketOverrides.replaceHandler(packets, OlympusMessenger.SEND_MESSAGE, SendMessengerMessageEvent.class);
            PacketOverrides.replaceHandler(packets, OlympusMessenger.MARK_READ, MarkMessengerReadEvent.class);
            PacketOverrides.replaceHandler(packets, OlympusMessenger.DELETE_MESSAGE, DeleteMessengerMessageEvent.class);
            PacketOverrides.replaceHandler(packets, OlympusMessenger.CLEAR_CONVERSATION, ClearMessengerConversationEvent.class);
            PacketOverrides.replaceHandler(packets, SEND_CHAT_GIF, SendChatGifEvent.class);
            PacketOverrides.replaceHandler(packets, SAVE_VOICE_MESSAGE, SaveVoiceMessageEvent.class);
            PacketOverrides.replaceHandler(packets, BuildersToolMoveEvent.HEADER, BuildersToolMoveEvent.class);
            PacketOverrides.replaceHandler(packets, FloorPlanSaveEvent.HEADER, FloorPlanSaveEvent.class);
            PacketOverrides.replaceHandler(packets, FurniStyleManager.BUILDERS_TOOL_STYLE, BuildersToolStyleEvent.class);
            PacketOverrides.replaceHandler(packets, FurniStyleManager.BUILDERS_TOOL_ROOM_STYLE, BuildersToolRoomStyleEvent.class);
            PacketOverrides.replaceHandler(packets, RoomSurfaceStyleManager.SET_ROOM_SURFACE_STYLE, SetRoomSurfaceStyleEvent.class);
            PacketOverrides.replaceHandler(packets, RoomAmbientManager.SET_ROOM_AMBIENT, SetRoomAmbientEvent.class);
            PacketOverrides.replaceHandler(packets, WalkTileManager.BUILDERS_TOOL_WALK_TILE, BuildersToolWalkTileEvent.class);
            PacketOverrides.replaceHandler(packets, WalkTileManager.BUILDERS_TOOL_ROOM_WALK_TILE, BuildersToolRoomWalkTileEvent.class);
            PacketOverrides.replaceHandler(packets, RareValuesCatalog.REQUEST_RARE_VALUES, RequestRareValuesEvent.class);
            PacketOverrides.replaceHandler(packets, EmuStats.REQUEST, EmuStatsRequestEvent.class);
            PacketOverrides.replaceHandler(packets, PluginUi.REQUEST, PluginUiRequestEvent.class);
            PacketOverrides.replaceHandler(packets, PluginUi.SEND, PluginUiSendEvent.class);
            PacketOverrides.replaceHandler(packets, WiredAccess.WIRED_ROOM_SETTINGS_REQUEST, WiredRoomSettingsRequestEvent.class);
            PacketOverrides.replaceHandler(packets, WiredAccess.WIRED_ROOM_SETTINGS_SAVE, WiredRoomSettingsSaveEvent.class);
            PacketOverrides.replaceHandler(packets, WiredMonitor.WIRED_MONITOR_REQUEST, WiredMonitorRequestEvent.class);
            PacketOverrides.replaceHandler(packets, WiredUserVariablesRequestEvent.WIRED_USER_VARIABLES_REQUEST, WiredUserVariablesRequestEvent.class);
            PacketOverrides.replaceHandler(packets, WiredUserInspectMoveEvent.WIRED_USER_INSPECT_MOVE, WiredUserInspectMoveEvent.class);
            PacketOverrides.replaceHandler(packets, WiredFurniRuntimeStateRequestEvent.WIRED_FURNI_RUNTIME_STATE_REQUEST, WiredFurniRuntimeStateRequestEvent.class);
            PacketOverrides.replaceHandler(packets, DiscordLinks.DISCORD_LINK_REQUEST, DiscordLinkRequestEvent.class);
            PacketOverrides.replaceHandler(packets, DiscordLinks.DISCORD_UNLINK, DiscordUnlinkEvent.class);
            PacketOverrides.replaceHandler(packets, DiscordLinks.DISCORD_STATUS_REQUEST, DiscordStatusRequestEvent.class);
            PacketOverrides.replaceHandler(packets, RequestUserProfileEvent.HEADER, RequestUserProfileEvent.class);
            PacketOverrides.replaceHandler(packets, EventsSchedule.REQUEST, RequestEventsScheduleEvent.class);
            PacketOverrides.replaceHandler(packets, EventsSchedule.SAVE, SaveScheduledEventEvent.class);
            PacketOverrides.replaceHandler(packets, EventsSchedule.DELETE, DeleteScheduledEventEvent.class);
            PacketOverrides.replaceHandler(packets, EventsSchedule.ASK, AskForEventEvent.class);
            PacketOverrides.replaceHandler(packets, EventsSchedule.REQUEST_UPCOMING, RequestUpcomingEventsEvent.class);
            PacketOverrides.replaceHandler(packets, RequestMeMenuSettingsEvent.HEADER, RequestMeMenuSettingsEvent.class);
            PacketOverrides.replaceHandler(packets, SaveGamePrivacySettingsEvent.HEADER, SaveGamePrivacySettingsEvent.class);
            PacketOverrides.replaceHandler(packets, UserBlocks.GET_BLOCKED_USERS, GetBlockedUsersEvent.class);
            PacketOverrides.replaceHandler(packets, UserBlocks.BLOCK_USER, BlockUserEvent.class);
            PacketOverrides.replaceHandler(packets, UserBlocks.UNBLOCK_USER, UnblockUserEvent.class);
            PacketOverrides.replaceHandler(packets, SaveChatPreferencesEvent.HEADER, SaveChatPreferencesEvent.class);
            PacketOverrides.replaceHandler(packets, SaveOnlineIndicatorPreferenceEvent.HEADER, SaveOnlineIndicatorPreferenceEvent.class);
            PacketOverrides.replaceHandler(packets, SaveWiredMenuSettingsEvent.HEADER, SaveWiredMenuSettingsEvent.class);
            PacketOverrides.replaceHandler(packets, WheelManager.WHEEL_OPEN, WheelOpenEvent.class);
            PacketOverrides.replaceHandler(packets, WheelManager.WHEEL_SPIN, WheelSpinEvent.class);
            PacketOverrides.replaceHandler(packets, WheelManager.WHEEL_BUY_SPIN, WheelBuySpinEvent.class);
            PacketOverrides.replaceHandler(packets, WheelManager.WHEEL_ADMIN_GET_PRIZES, WheelAdminGetPrizesEvent.class);
            PacketOverrides.replaceHandler(packets, WheelManager.WHEEL_ADMIN_SAVE_PRIZES, WheelAdminSavePrizesEvent.class);
            PacketOverrides.replaceHandler(packets, UserWordFilter.GET_CUSTOM_FILTER, GetCustomFilterEvent.class);
            PacketOverrides.replaceHandler(packets, UserWordFilter.ADD_CUSTOM_FILTER_WORD, AddCustomFilterWordEvent.class);
            PacketOverrides.replaceHandler(packets, UserWordFilter.REMOVE_CUSTOM_FILTER_WORD, RemoveCustomFilterWordEvent.class);
            PacketOverrides.replaceHandler(packets, MarketplaceBatch.CANCEL_ALL_OFFERS, CancelAllOffersEvent.class);
            PacketOverrides.replaceHandler(packets, MarketplaceBatch.CLEAR_OWN_HISTORY, ClearOwnHistoryEvent.class);
            PacketOverrides.replaceHandler(packets, MarketplaceBatch.SELL_MULTIPLE_ITEMS, SellMultipleItemsEvent.class);
            PacketOverrides.replaceHandler(packets, RoomPaintReset.ROOM_REMOVE_BACKGROUND, RoomRemoveBackgroundEvent.class);
            PacketOverrides.replaceHandler(packets, RoomPaintReset.ROOM_REMOVE_PAINT, RoomRemovePaintEvent.class);
            PacketOverrides.replaceHandler(packets, HotLooks.GET_HOT_LOOKS, GetHotLooksEvent.class);
            PacketOverrides.replaceHandler(packets, RoomQueue.REQUEST_ROOM_LOAD, RequestRoomLoadQueueEvent.class);
            PacketOverrides.replaceHandler(packets, RoomQueue.CHANGE_QUEUE, ChangeQueueEvent.class);
            PacketOverrides.replaceHandler(packets, OfficialRooms.GET_OFFICIAL_ROOMS, RequestOfficialRoomsEvent.class);
            PacketOverrides.replaceHandler(packets, ClubExtendConfirmEvent.HABBO_CLUB_EXTEND_CONFIRM, ClubExtendConfirmEvent.class);
            PacketOverrides.replaceHandler(packets, BadgeInfo.GET_BADGE_INFO, GetBadgeInfoEvent.class);
            PacketOverrides.replaceHandler(packets, BadgeLeaderboard.GET_BADGE_LEADERBOARD, RequestBadgeLeaderboardEvent.class);
            PacketOverrides.replaceHandler(packets, BadgeAdmin.REQUEST_PAGE, RequestBadgeAdminPageEvent.class);
            PacketOverrides.replaceHandler(packets, BadgeAdmin.SET_RARITY, SetBadgeRarityEvent.class);
            PacketOverrides.replaceHandler(packets, BadgeAdmin.UPLOAD, UploadBadgeEvent.class);
            PacketOverrides.replaceHandler(packets, HotelViewLanding.LANDING_REQUEST, HotelViewLandingRequestEvent.class);
            PacketOverrides.replaceHandler(packets, HotelViewLanding.LANDING_SAVE, HotelViewLandingSaveEvent.class);
            PacketOverrides.replaceHandler(packets, HotelViewLanding.LANDING_SAVE_SCENE, HotelViewLandingSaveSceneEvent.class);
            PacketOverrides.replaceHandler(packets, HotelViewLanding.LANDING_VOTE, HotelViewLandingVoteEvent.class);
            PacketOverrides.replaceHandler(packets, HotelViewLanding.LANDING_RESET_VOTES, HotelViewLandingResetVotesEvent.class);
            PacketOverrides.replaceHandler(packets, ReceptionImages.REQUEST_LIST, RequestReceptionImagesEvent.class);
            PacketOverrides.replaceHandler(packets, ReceptionImages.UPLOAD, UploadReceptionImageEvent.class);
            PacketOverrides.replaceHandler(packets, NickIcons.REQUEST_PREFIXES, RequestPrefixesEvent.class);
            PacketOverrides.replaceHandler(packets, NickIcons.REQUEST_NICK_ICONS, RequestNickIconsEvent.class);
            PacketOverrides.replaceHandler(packets, NickIcons.PURCHASE_NICK_ICON, PurchaseNickIconEvent.class);
            PacketOverrides.replaceHandler(packets, NickIcons.SET_ACTIVE_NICK_ICON, SetActiveNickIconEvent.class);
            PacketOverrides.replaceHandler(packets, NickIcons.SET_DISPLAY_ORDER, SetDisplayOrderEvent.class);
            PacketOverrides.replaceHandler(packets, Prefixes.SET_ACTIVE_PREFIX, SetActivePrefixEvent.class);
            PacketOverrides.replaceHandler(packets, Prefixes.DELETE_PREFIX, DeletePrefixEvent.class);
            PacketOverrides.replaceHandler(packets, Prefixes.PURCHASE_PREFIX, PurchasePrefixEvent.class);
            PacketOverrides.replaceHandler(packets, Prefixes.PURCHASE_CATALOG_PREFIX, PurchaseCatalogPrefixEvent.class);
            PacketOverrides.replaceHandler(packets, UseHabbiconEvent.HEADER, UseHabbiconEvent.class);
            PacketOverrides.replaceHandler(packets, InfostandDecoration.SAVE_DECORATION, SaveInfostandDecorationEvent.class);
            PacketOverrides.replaceHandler(packets, CustomBadges.REQUEST_LIST, CustomBadgesRequestEvent.class);
            PacketOverrides.replaceHandler(packets, CustomBadges.SAVE, CustomBadgeSaveEvent.class);
            PacketOverrides.replaceHandler(packets, CustomBadges.DELETE, CustomBadgeDeleteEvent.class);
            PacketOverrides.replaceHandler(packets, CustomBadges.REQUEST_TEXTS, CustomBadgeTextsRequestEvent.class);
            PacketOverrides.replaceHandler(packets, Credits.RESPONSE, CreditsResponseEvent.class);
            PacketOverrides.replaceHandler(packets, StandbyLogin.PREPARE_LOGIN, PrepareLoginEvent.class);
            PacketOverrides.replaceHandler(packets, StandbyLogin.SECURE_LOGIN, StandbySecureLoginEvent.class);
            PacketOverrides.replaceHandler(packets, StandbyLogin.LOGIN_COUNT, StandbyUsernameEvent.class);
            for (Map.Entry<Integer, Class<? extends MessageHandler>> handler : SnowWarPackets.handlers().entrySet()) {
                PacketOverrides.replaceHandler(packets, handler.getKey(), handler.getValue());
            }
            CommandHandler.addCommand(new SnowWarSaveCommand());
            LOGGER.info("Olympus UI -> SnowStorm: {} packet handlers registered.", SnowWarPackets.handlers().size());
        } catch (Exception e) {
            LOGGER.error("Olympus UI -> could not install packet handlers", e);
        }
    }

    private void startWebSocket() {
        stopWebSocket();

        GameServer gameServer = Emulator.getGameServer();
        WebSocketServer server = new WebSocketServer();
        if (server.start(Emulator.getConfig(), gameServer.getBossGroup(), gameServer.getWorkerGroup())) {
            webSocketServer = server;
        }
    }

    private void stopWebSocket() {
        if (webSocketServer != null) {
            webSocketServer.stop();
            webSocketServer = null;
        }
    }

    private void startUiServer() {
        stopUiServer();

        GameServer gameServer = Emulator.getGameServer();
        UiHttpServer server = new UiHttpServer();
        server.onWhitelistChanged(() -> {
            if (webSocketServer != null) {
                webSocketServer.reloadConfig(Emulator.getConfig());
            }
        });
        if (server.start(Emulator.getConfig(), gameServer.getBossGroup(), gameServer.getWorkerGroup())) {
            uiHttpServer = server;
        }
    }

    private void stopUiServer() {
        if (uiHttpServer != null) {
            uiHttpServer.stop();
            uiHttpServer = null;
        }
    }
}
