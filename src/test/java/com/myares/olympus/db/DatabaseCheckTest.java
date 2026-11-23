package com.myares.olympus.db;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DatabaseCheckTest {
    private static final class MemoryProbe implements DatabaseCheck.Probe {
        final Set<String> tables = new HashSet<>();
        final Set<String> columns = new HashSet<>();

        @Override
        public boolean tableExists(String table) {
            return tables.contains(table);
        }

        @Override
        public boolean columnExists(String table, String column) {
            return columns.contains(table + "." + column);
        }
    }

    @Test
    public void aFailingMigrationDoesNotStopTheOthers() {
        MemoryProbe probe = new MemoryProbe();
        List<String> ran = new ArrayList<>();
        List<DatabaseCheck.Feature> features = Arrays.asList(
                new DatabaseCheck.Feature("broken", () -> {
                    ran.add("broken");
                    throw new IllegalStateException("boom");
                }).tables("olympus_broken"),
                new DatabaseCheck.Feature("fine", () -> {
                    ran.add("fine");
                    probe.tables.add("olympus_fine");
                }).tables("olympus_fine"));

        DatabaseCheck.Report report = DatabaseCheck.run(features, probe);

        assertEquals(Arrays.asList("broken", "fine"), ran);
        assertEquals(Arrays.asList("broken"), report.failed);
        assertEquals(Arrays.asList("broken: table olympus_broken"), report.missing);
        assertFalse(report.ok());
    }

    @Test
    public void reportsEveryMissingTableAndColumnByFeature() {
        MemoryProbe probe = new MemoryProbe();
        probe.tables.add("users_settings");
        probe.columns.add("users_settings.hide_profile");
        List<DatabaseCheck.Feature> features = Arrays.asList(
                new DatabaseCheck.Feature("profile", () -> { })
                        .columns("users_settings", "hide_profile", "chat_mode"),
                new DatabaseCheck.Feature("wheel", () -> { })
                        .tables("wheel_prizes", "wheel_user_state")
                        .column("permissions", "acc_wheeladmin"));

        DatabaseCheck.Report report = DatabaseCheck.run(features, probe);

        assertTrue(report.failed.isEmpty());
        assertEquals(Arrays.asList(
                "profile: column users_settings.chat_mode",
                "wheel: table wheel_prizes",
                "wheel: table wheel_user_state",
                "wheel: column permissions.acc_wheeladmin"), report.missing);
    }

    @Test
    public void aCompleteSchemaIsOk() {
        MemoryProbe probe = new MemoryProbe();
        probe.tables.add("olympus_hot_looks");
        probe.columns.add("permissions.acc_housekeeping");
        List<DatabaseCheck.Feature> features = Arrays.asList(
                new DatabaseCheck.Feature("hot looks", () -> { }).tables("olympus_hot_looks"),
                new DatabaseCheck.Feature("housekeeping", () -> { }).column("permissions", "acc_housekeeping"));

        DatabaseCheck.Report report = DatabaseCheck.run(features, probe);

        assertTrue(report.ok());
        assertEquals(2, report.features);
    }

    @Test
    public void everyPluginFeatureIsRegisteredOnce() {
        List<DatabaseCheck.Feature> features = DatabaseCheck.features();
        Set<String> names = new HashSet<>();

        for (DatabaseCheck.Feature feature : features) assertTrue(feature.name(), names.add(feature.name()));

        assertEquals(27, features.size());
    }
}
