package com.myares.olympus.ui;

import java.sql.SQLException;
import java.util.Map;

/** The emulator settings the setup reads and writes. */
interface SetupSettings {
    String value(String key);

    /** Persists the values and makes the running servers pick them up. */
    void store(Map<String, String> values) throws SQLException;
}
