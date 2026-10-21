package com.myares.olympus.ui;

import com.eu.habbo.Emulator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * The account behind the {@code sso} ticket the CMS put in the client URL. The CMS has already
 * logged that person in; the setup only re-asks the password and checks the rank.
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
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, username, rank, password FROM users WHERE auth_ticket = ? LIMIT 1")) {
            statement.setString(1, ssoTicket.trim());
            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) {
                    return null;
                }
                return new Account(set.getInt("id"), set.getString("username"), set.getInt("rank"), set.getString("password"));
            }
        }
    }
}
