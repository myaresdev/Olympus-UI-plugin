package com.myares.olympus.db;

import com.eu.habbo.Emulator;
import com.myares.olympus.badges.BadgeAdmin;
import com.myares.olympus.battlepass.BattlePassManager;
import com.myares.olympus.battlepass.BattlePassMigration;
import com.myares.olympus.custombadges.CustomBadges;
import com.myares.olympus.discord.DiscordLinks;
import com.myares.olympus.events.EventsSchedule;
import com.myares.olympus.gram.Gram;
import com.myares.olympus.messenger.OlympusMessenger;
import com.myares.olympus.hotelview.HotelViewLanding;
import com.myares.olympus.hotlooks.HotLooks;
import com.myares.olympus.infostand.InfostandDecoration;
import com.myares.olympus.inventory.FurniDelivery;
import com.myares.olympus.look.LookColumnMigration;
import com.myares.olympus.mentions.MentionManager;
import com.myares.olympus.mentions.MentionPermissionMigration;
import com.myares.olympus.mentions.MentionSchemaMigration;
import com.myares.olympus.nickicons.NickIcons;
import com.myares.olympus.nickicons.Prefixes;
import com.myares.olympus.permissions.HandItemPermissionMigration;
import com.myares.olympus.permissions.HousekeepingPermissionMigration;
import com.myares.olympus.permissions.RankGatePermissionMigration;
import com.myares.olympus.profile.ProfilePrefs;
import com.myares.olympus.profile.UserBlocks;
import com.myares.olympus.rooms.style.FurniStyleMigration;
import com.myares.olympus.rooms.ambient.RoomAmbientMigration;
import com.myares.olympus.rooms.surface.RoomSurfaceStyleMigration;
import com.myares.olympus.rooms.walktile.WalkTileMigration;
import com.myares.olympus.settings.TunableDefaults;
import com.myares.olympus.snowwar.SnowWarMigration;
import com.myares.olympus.wheel.WheelManager;
import com.myares.olympus.wheel.WheelMigration;
import com.myares.olympus.wired.WiredAccess;
import com.myares.olympus.wordfilter.UserWordFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Boot-time database check: every feature declares the migration that creates what it
 * needs and the tables/columns that must exist afterwards. Migrations run one by one, so a
 * failure in one feature never skips the others, and the verification pass tells the
 * operator exactly which objects are still missing instead of letting a packet fail later.
 */
public final class DatabaseCheck {
    private static final Logger LOGGER = LoggerFactory.getLogger(DatabaseCheck.class);

    private static final String PERMISSIONS_TABLE = "permissions";

    private DatabaseCheck() {
    }

    /** Looks up schema objects; the production probe reads information_schema. */
    public interface Probe {
        boolean tableExists(String table) throws SQLException;

        boolean columnExists(String table, String column) throws SQLException;
    }

    public static final class Feature {
        final String name;
        final Runnable migrate;
        final List<String> tables = new ArrayList<>();
        final List<String[]> columns = new ArrayList<>();

        public Feature(String name, Runnable migrate) {
            this.name = name;
            this.migrate = migrate;
        }

        public Feature tables(String... names) {
            tables.addAll(Arrays.asList(names));
            return this;
        }

        public Feature column(String table, String column) {
            columns.add(new String[] {table, column});
            return this;
        }

        public Feature columns(String table, String... names) {
            for (String column : names) column(table, column);
            return this;
        }

        public String name() {
            return name;
        }
    }

    public static final class Report {
        public final int features;
        public final List<String> failed;
        public final List<String> missing;

        Report(int features, List<String> failed, List<String> missing) {
            this.features = features;
            this.failed = Collections.unmodifiableList(failed);
            this.missing = Collections.unmodifiableList(missing);
        }

        public boolean ok() {
            return failed.isEmpty() && missing.isEmpty();
        }
    }

    /** Everything the plugin stores in the database, in the order the migrations expect. */
    public static List<Feature> features() {
        List<Feature> list = new ArrayList<>();

        list.add(new Feature("look columns", LookColumnMigration::run));
        list.add(new Feature("housekeeping permission", HousekeepingPermissionMigration::run)
                .column(PERMISSIONS_TABLE, HousekeepingPermissionMigration.COLUMN));
        list.add(new Feature("hand item command", HandItemPermissionMigration::run)
                .column(PERMISSIONS_TABLE, HandItemPermissionMigration.COLUMN));
        list.add(new Feature("rank gate permissions", RankGatePermissionMigration::run)
                .columns(PERMISSIONS_TABLE, RankGatePermissionMigration.COLUMNS));
        list.add(new Feature("mentions", MentionSchemaMigration::run)
                .tables(MentionSchemaMigration.TABLE)
                .columns(MentionSchemaMigration.SETTINGS_TABLE, MentionSchemaMigration.SETTINGS_COLUMNS));
        list.add(new Feature("mention permissions", MentionPermissionMigration::run)
                .columns(PERMISSIONS_TABLE, MentionManager.PERMISSION_EVERYONE, MentionManager.PERMISSION_FRIENDS));
        list.add(new Feature("battle pass", BattlePassMigration::run)
                .tables(BattlePassMigration.TABLES)
                .column(BattlePassMigration.SEASONS_TABLE, BattlePassMigration.SEASON_DESCRIPTION_COLUMN)
                .column(BattlePassMigration.TIERS_TABLE, BattlePassMigration.TIER_PREMIUM_COLUMN)
                .column(PERMISSIONS_TABLE, BattlePassManager.PERMISSION_MANAGE));
        list.add(new Feature("gram", Gram::migrate).tables(Gram.TABLES));
        list.add(new Feature("messenger history", OlympusMessenger::migrate)
                .tables(OlympusMessenger.TABLES)
                .column(OlympusMessenger.MESSAGES_TABLE, OlympusMessenger.DELETED_AT)
                .column(OlympusMessenger.MEMBERS_TABLE, OlympusMessenger.CLEARED_BEFORE_ID));
        list.add(new Feature("furni style", FurniStyleMigration::run).tables(FurniStyleMigration.TABLE));
        list.add(new Feature("room surface style", RoomSurfaceStyleMigration::run)
                .tables(RoomSurfaceStyleMigration.TABLE)
                .column(RoomSurfaceStyleMigration.TABLE, RoomSurfaceStyleMigration.BACKGROUND_COLOR));
        list.add(new Feature("room ambient", RoomAmbientMigration::run).tables(RoomAmbientMigration.TABLE));
        list.add(new Feature("walk tile base item", WalkTileMigration::run));
        list.add(new Feature("wired access", WiredAccess::migrate).tables(WiredAccess.TABLE));
        list.add(new Feature("discord links", DiscordLinks::migrate).tables(DiscordLinks.TABLE));
        list.add(new Feature("profile preferences", ProfilePrefs::migrate)
                .columns(ProfilePrefs.TABLE, ProfilePrefs.HIDE_PROFILE, ProfilePrefs.CHAT_MODE, ProfilePrefs.CHAT_BUBBLE_WIDTH,
                        ProfilePrefs.CHAT_SCROLL_SPEED, ProfilePrefs.ONLINE_INDICATOR, ProfilePrefs.WIRED_WHISPER_DISABLED));
        list.add(new Feature("user blocks", UserBlocks::migrate).tables(UserBlocks.TABLE));
        list.add(new Feature("user word filter", UserWordFilter::migrate).tables(UserWordFilter.TABLE));
        list.add(new Feature("fortune wheel", WheelMigration::run)
                .tables(WheelMigration.TABLES)
                .column(PERMISSIONS_TABLE, WheelManager.PERMISSION_ADMIN));
        list.add(new Feature("hot looks", HotLooks::migrate).tables(HotLooks.TABLE));
        list.add(new Feature("hotel view landing", HotelViewLanding::migrate)
                .tables(HotelViewLanding.SETTINGS_TABLE, HotelViewLanding.SLOTS_TABLE, HotelViewLanding.VOTES_TABLE,
                        HotelViewLanding.GOAL_REWARDS_TABLE));
        list.add(new Feature("nick icons", NickIcons::migrate)
                .tables(NickIcons.CATALOG_TABLE, NickIcons.OWNED_TABLE, NickIcons.ORDER_TABLE));
        list.add(new Feature("prefixes", Prefixes::migrate).tables(Prefixes.CATALOG_TABLE, Prefixes.OWNED_TABLE));
        list.add(new Feature("infostand decoration", InfostandDecoration::migrate).tables(InfostandDecoration.TABLE));
        list.add(new Feature("events calendar", EventsSchedule::migrate)
                .tables(EventsSchedule.TABLE, EventsSchedule.REQUESTS_TABLE)
                .column(PERMISSIONS_TABLE, EventsSchedule.PERMISSION));
        list.add(new Feature("custom badges", CustomBadges::migrate).tables(CustomBadges.TABLE));
        list.add(new Feature("badge manager", BadgeAdmin::migrate)
                .tables(BadgeAdmin.TABLE)
                .column(PERMISSIONS_TABLE, BadgeAdmin.PERMISSION));
        list.add(new Feature("snowstorm", SnowWarMigration::run)
                .tables(SnowWarMigration.TABLES)
                .columns(PERMISSIONS_TABLE, SnowWarMigration.PERMISSIONS));
        list.add(new Feature("furni delivery", FurniDelivery::migrate).tables(FurniDelivery.TABLE));
        list.add(new Feature("tunable settings", TunableDefaults::register));

        return list;
    }

    public static Report run() {
        Report report = run(features(), connectionProbe());

        if (report.ok()) {
            LOGGER.info("Olympus UI -> database check: {} features ready.", report.features);
        } else {
            if (!report.failed.isEmpty()) {
                LOGGER.error("Olympus UI -> database check: migrations failed for {}", report.failed);
            }
            if (!report.missing.isEmpty()) {
                LOGGER.error("Olympus UI -> database check: still missing {} (grant CREATE/ALTER to the emulator user and restart)",
                        report.missing);
            }
        }

        return report;
    }

    static Report run(List<Feature> features, Probe probe) {
        List<String> failed = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (Feature feature : features) {
            try {
                feature.migrate.run();
            } catch (Exception e) {
                failed.add(feature.name);
                LOGGER.error("Olympus UI -> database check: {} migration failed", feature.name, e);
            }
        }

        for (Feature feature : features) {
            try {
                for (String table : feature.tables) {
                    if (!probe.tableExists(table)) missing.add(feature.name + ": table " + table);
                }
                for (String[] column : feature.columns) {
                    if (!probe.columnExists(column[0], column[1])) {
                        missing.add(feature.name + ": column " + column[0] + "." + column[1]);
                    }
                }
            } catch (Exception e) {
                failed.add(feature.name);
                LOGGER.error("Olympus UI -> database check: could not verify {}", feature.name, e);
            }
        }

        return new Report(features.size(), failed, missing);
    }

    private static Probe connectionProbe() {
        return new Probe() {
            @Override
            public boolean tableExists(String table) throws SQLException {
                try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
                    return SchemaSupport.tableExists(connection, table);
                }
            }

            @Override
            public boolean columnExists(String table, String column) throws SQLException {
                try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
                    return SchemaSupport.columnExists(connection, table, column);
                }
            }
        };
    }
}
