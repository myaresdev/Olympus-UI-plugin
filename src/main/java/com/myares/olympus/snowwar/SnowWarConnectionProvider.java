/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

import java.sql.Connection;
import java.sql.SQLException;

/** Opens a SnowWar persistence connection without coupling repositories to the emulator facade. */
@FunctionalInterface
interface SnowWarConnectionProvider {

    Connection openConnection() throws SQLException;
}
