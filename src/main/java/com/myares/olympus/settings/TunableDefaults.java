package com.myares.olympus.settings;

import com.eu.habbo.Emulator;
import com.eu.habbo.core.ConfigurationManager;
import com.myares.olympus.hotelview.HotelClock;
import com.myares.olympus.navigator.OfficialRooms;
import com.myares.olympus.profile.UserProfileLevel;

/**
 * The tunables and texts the plugin reads with a default in code and no migration of their own.
 * They are seeded so a hotel finds them in {@code emulator_settings} and {@code emulator_texts},
 * and because the emulator logs "key not found" at every read of a key the table does not have.
 */
public final class TunableDefaults {
    static final String[][] DEFAULTS = {
            {HotelClock.TIME_ZONE_KEY, HotelClock.DEFAULT_TIME_ZONE},
            {HotelClock.NTP_SERVER_KEY, HotelClock.DEFAULT_NTP_SERVER},
            {UserProfileLevel.SETTING, UserProfileLevel.DEFAULT_THRESHOLDS},
            {"olympus.navigator.official.max", String.valueOf(OfficialRooms.DEFAULT_MAX)},
            {"olympus.badge_leaderboard.cache_seconds", "300"},
            {"olympus.badge_leaderboard.entries_per_board", "100"},
            {"olympus.badge_leaderboard.rarity.mythical_max_owners", "2"},
            {"olympus.badge_leaderboard.rarity.legendary_max_owners", "3"},
            {"olympus.badge_leaderboard.rarity.epic_max_owners", "10"},
            {"olympus.badge_leaderboard.rarity.rare_max_owners", "50"},
            {"olympus.wired.cap_per_second", "500"},
            {"olympus.wordfilter.max", "50"},
            {"olympus.marketplace.multi_offer.max", "250"},
            {"mentions.enabled", "1"},
            {"mentions.cooldown.ms", "3000"},
            {"mentions.room.cooldown.ms", "15000"},
            {"mentions.request.cooldown.ms", "2000"},
            {"mentions.markread.cooldown.ms", "500"},
            {"mentions.markall.cooldown.ms", "5000"},
            {"mentions.delete.cooldown.ms", "500"},
            {"mentions.max.targets", "50"},
            {"mentions.store.limit", "50"},
            {"mentions.room.aliases", "room,stanza"},
            {"mentions.friends.aliases", "friends,amici"},
            {"mentions.everyone.aliases", "all,everyone,tutti"},
            {"voice.send.delay", "5"},
    };

    static final String[][] TEXTS = {
            {"olympus.voice.wait", "Aspetta qualche secondo prima di inviare un altro vocale."},
            {"olympus.voice.error", "Impossibile inviare il vocale."},
            {"olympus.floorplan.uneven_rows", "La riga %row% ha una lunghezza diversa dalla riga 1."},
    };

    private TunableDefaults() {
    }

    public static void register() {
        ConfigurationManager config = Emulator.getConfig();

        for (String[] setting : DEFAULTS) {
            SettingDefaults.register(config, setting[0], setting[1]);
        }

        for (String[] text : TEXTS) {
            Emulator.getTexts().register(text[0], text[1]);
        }
    }
}
