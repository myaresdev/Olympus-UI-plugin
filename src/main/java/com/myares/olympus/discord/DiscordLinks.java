package com.myares.olympus.discord;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Discord account linking through OAuth2 (scope {@code identify}). The browser only ever sees the
 * authorization code: the client posts it here and the emulator exchanges it against Discord with the
 * secret kept in {@code emulator_settings}. Nothing is stored beyond id, handle and avatar hash.
 */
public final class DiscordLinks {
    private static final Logger LOGGER = LoggerFactory.getLogger(DiscordLinks.class);

    /* 53xx / 103xx: Olympus-only block, clear of every header upstream Olympus-UI uses (5111 and 10083+ are taken there). */
    public static final int DISCORD_LINK_REQUEST = 10300;
    public static final int DISCORD_UNLINK = 10301;
    public static final int DISCORD_STATUS_REQUEST = 10302;
    public static final int DISCORD_LINK_STATUS = 5300;

    public static final String TABLE = "olympus_discord_links";
    static final String CLIENT_ID_SETTING = "olympus.discord.client_id";
    static final String CLIENT_SECRET_SETTING = "olympus.discord.client_secret";
    static final String REDIRECT_URI_SETTING = "olympus.discord.redirect_uri";

    private static final String TOKEN_URL = "https://discord.com/api/oauth2/token";
    private static final String ME_URL = "https://discord.com/api/users/@me";
    private static final int HTTP_TIMEOUT_MS = 10_000;

    public static final String ERROR_NOT_CONFIGURED = "not_configured";
    public static final String ERROR_EXCHANGE_FAILED = "exchange_failed";
    public static final String ERROR_ALREADY_LINKED = "already_linked";
    public static final String ERROR_STORAGE = "storage";

    public static final class Link {
        public final String discordId;
        public final String username;
        public final String avatar;
        public final int linkedAt;

        Link(String discordId, String username, String avatar, int linkedAt) {
            this.discordId = discordId;
            this.username = username;
            this.avatar = avatar;
            this.linkedAt = linkedAt;
        }
    }

    private DiscordLinks() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                        + "`user_id` INT(11) NOT NULL, "
                        + "`discord_id` VARCHAR(32) NOT NULL, "
                        + "`username` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "`avatar` VARCHAR(64) NOT NULL DEFAULT '', "
                        + "`linked_at` INT(11) NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (`user_id`), "
                        + "UNIQUE KEY `discord_id` (`discord_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create " + TABLE, e);
        }
    }

    public static boolean isConfigured() {
        return !setting(CLIENT_ID_SETTING).isEmpty() && !setting(CLIENT_SECRET_SETTING).isEmpty() && !setting(REDIRECT_URI_SETTING).isEmpty();
    }

    public static Link load(int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT discord_id, username, avatar, linked_at FROM `" + TABLE + "` WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return null;

                return new Link(set.getString("discord_id"), set.getString("username"), set.getString("avatar"), set.getInt("linked_at"));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load discord link for user " + userId, e);
            return null;
        }
    }

    public static void send(Habbo habbo) {
        send(habbo, "");
    }

    public static void send(Habbo habbo, String error) {
        if (habbo == null || habbo.getClient() == null) return;

        Link link = load(habbo.getHabboInfo().getId());
        habbo.getClient().sendResponse(new DiscordLinkStatusComposer(link, isConfigured(), error));
    }

    /* Exchanges the code and saves the link off the packet thread; the status packet is the only reply. */
    public static void link(Habbo habbo, String code) {
        if (habbo == null) return;

        if (!isConfigured()) {
            send(habbo, ERROR_NOT_CONFIGURED);
            return;
        }

        int userId = habbo.getHabboInfo().getId();
        Emulator.getThreading().run(() -> {
            Link link;
            try {
                link = exchange(code);
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Olympus UI -> discord code exchange failed for user {}: {}", userId, e.getMessage());
                send(habbo, ERROR_EXCHANGE_FAILED);
                return;
            }

            send(habbo, save(userId, link));
        });
    }

    public static void unlink(Habbo habbo) {
        if (habbo == null) return;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + TABLE + "` WHERE user_id = ?")) {
            statement.setInt(1, habbo.getHabboInfo().getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not unlink discord for user " + habbo.getHabboInfo().getId(), e);
        }

        send(habbo);
    }

    /* Returns the error code to report, empty on success. A Discord account binds to one hotel user only. */
    static String save(int userId, Link link) {
        int owner = ownerOf(link.discordId);
        if (owner > 0 && owner != userId) {
            LOGGER.info("Olympus UI -> discord {} already linked to user {}, refused for user {}", link.discordId, owner, userId);
            return ERROR_ALREADY_LINKED;
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `" + TABLE + "` (user_id, discord_id, username, avatar, linked_at) VALUES (?, ?, ?, ?, ?) "
                             + "ON DUPLICATE KEY UPDATE discord_id = VALUES(discord_id), username = VALUES(username), avatar = VALUES(avatar), linked_at = VALUES(linked_at)")) {
            statement.setInt(1, userId);
            statement.setString(2, link.discordId);
            statement.setString(3, link.username);
            statement.setString(4, link.avatar);
            statement.setInt(5, link.linkedAt);
            statement.executeUpdate();
            return "";
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save discord link for user " + userId, e);
            return ERROR_STORAGE;
        }
    }

    private static int ownerOf(String discordId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT user_id FROM `" + TABLE + "` WHERE discord_id = ?")) {
            statement.setString(1, discordId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt("user_id") : 0;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not look up discord owner " + discordId, e);
            return 0;
        }
    }

    static Link exchange(String code) throws IOException {
        if (code == null || code.trim().isEmpty()) throw new IOException("empty code");

        String form = "client_id=" + encode(setting(CLIENT_ID_SETTING))
                + "&client_secret=" + encode(setting(CLIENT_SECRET_SETTING))
                + "&grant_type=authorization_code"
                + "&code=" + encode(code.trim())
                + "&redirect_uri=" + encode(setting(REDIRECT_URI_SETTING));

        JsonObject token = request("POST", TOKEN_URL, null, form);
        String accessToken = string(token, "access_token");
        if (accessToken.isEmpty()) throw new IOException("token response without access_token");

        JsonObject me = request("GET", ME_URL, accessToken, null);
        String id = string(me, "id");
        if (id.isEmpty()) throw new IOException("identity response without id");

        return new Link(id, string(me, "username"), string(me, "avatar"), Emulator.getIntUnixTimestamp());
    }

    private static JsonObject request(String method, String url, String bearer, String form) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(HTTP_TIMEOUT_MS);
        connection.setReadTimeout(HTTP_TIMEOUT_MS);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "OlympusUI (Arcturus plugin)");
        if (bearer != null) connection.setRequestProperty("Authorization", "Bearer " + bearer);

        if (form != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(form.getBytes(StandardCharsets.UTF_8));
            }
        }

        int status = connection.getResponseCode();
        InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
        String body = stream == null ? "" : read(stream);
        if (status >= 400) throw new IOException("HTTP " + status + " from " + url + ": " + body);

        JsonElement parsed = new JsonParser().parse(body);
        if (!parsed.isJsonObject()) throw new IOException("unexpected body from " + url);

        return parsed.getAsJsonObject();
    }

    private static String read(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int n;
            while ((n = in.read(chunk)) > 0) buffer.write(chunk, 0, n);
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    private static String encode(String value) throws IOException {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
    }

    private static String setting(String key) {
        String value = Emulator.getConfig().getValue(key, "");
        return value == null ? "" : value.trim();
    }
}
