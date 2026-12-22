package com.aws.carddemo.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;

/** The database of the tests, set back to the initial load. */
public final class TestDatabase {

    private TestDatabase() {
    }

    public static DataSource dataSource() {
        return Settings.fromEnvironment().dataSource();
    }

    public static void reset(DataSource dataSource) throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.execute("DROP SCHEMA public CASCADE");
            s.execute("CREATE SCHEMA public");
        }
        Database.prepare(dataSource);
    }
}
