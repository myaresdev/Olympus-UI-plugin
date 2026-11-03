package com.myares.olympus.ui;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.GameEnvironment;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * The account behind the {@code sso} ticket the CMS put in the client URL. The CMS has already
 * logged that person in; the setup only re-asks the password and checks the rank.
 * <p>
 * Arcturus blanks {@code users.auth_ticket} as soon as the ticket logs someone in, so a client
 * that is already inside the hotel (Settings -> Reconfigure) is recognised by the ticket it
 * logged in with, which stays on its {@code HabboInfo} for the whole session. A ticket that is
 * neither pending in the database nor held by an online user identifies nobody.
 */
final class SetupAccounts {
    static final class Account {
        final int id;
        final String username;
        final int rank;
        final String passwordHash;

        Account(int id, String username, int rank, String passwordHash) {
            this.id = id;
            this.username = username;
            this.rank = rank;
            this.passwordHash = passwordHash;
        }
    }

    private SetupAccounts() {
    }

    static Account findBySsoTicket(String ssoTicket) throws SQLException {
        if (ssoTicket == null || ssoTicket.trim().isEmpty()) {
            return null;
        }
        String ticket = ssoTicket.trim();
        Account pending = load("SELECT id, username, rank, password FROM users WHERE auth_ticket = ? LIMIT 1", statement -> statement.setString(1, ticket));
        if (pending != null) {
            return pending;
        }
        Habbo online = findOnlineByTicket(ticket);
        if (online == null) {
            return null;
        }
        int userId = online.getHabboInfo().getId();
        return load("SELECT id, username, rank, password FROM users WHERE id = ? LIMIT 1", statement -> statement.setInt(1, userId));
    }

    private static Habbo findOnlineByTicket(String ticket) {
        GameEnvironment environment = Emulator.getGameEnvironment();
        HabboManager habbos = environment == null ? null : environment.getHabboManager();
        if (habbos == null) {
            return null;
        }
        for (Habbo habbo : habbos.getOnlineHabbos().values()) {
            if (habbo.getHabboInfo() != null && ticket.equals(habbo.getHabboInfo().getSso())) {
                return habbo;
            }
        }
        return null;
    }

    private interface Binder {
        void bind(PreparedStatement statement) throws SQLException;
    }

    private static Account load(String sql, Binder binder) throws SQLException {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) {
                    return null;
                }
                return new Account(set.getInt("id"), set.getString("username"), set.getInt("rank"), set.getString("password"));
            }
        }
    }
}
