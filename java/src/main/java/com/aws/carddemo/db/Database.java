package com.aws.carddemo.db;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.batch.InitialData;
import com.aws.carddemo.batch.RecordStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;

/** Creates the tables and, once, loads the initial data. */
public final class Database {

    /** Arbitrary number of the advisory lock that lets only one process set up the database. */
    private static final long SETUP_LOCK = 0x43415244L;

    private Database() {
    }

    public static void prepare(DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement s = connection.createStatement()) {
            connection.setAutoCommit(false);
            s.execute("SELECT pg_advisory_xact_lock(" + SETUP_LOCK + ")");
            s.execute("SET LOCAL client_min_messages = warning");
            s.execute(schema());
            boolean loaded;
            try (ResultSet rs = s.executeQuery("SELECT EXISTS (SELECT FROM initial_load)")) {
                rs.next();
                loaded = rs.getBoolean(1);
            }
            if (!loaded) {
                JdbcRecordStore store = new JdbcRecordStore(connection);
                for (DataSet ds : InitialData.DATA_SETS) {
                    store.write(ds, InitialData.records(ds));
                }
                s.execute("INSERT INTO initial_load DEFAULT VALUES");
            }
            connection.commit();
        }
    }

    /** Replaces the data sets that {@code files} has. */
    public static void load(DataSource dataSource, RecordStore files) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            JdbcRecordStore store = new JdbcRecordStore(connection);
            store.lockFiles();
            for (DataSet ds : DataSet.values()) {
                if (files.exists(ds)) {
                    store.write(ds, files.read(ds));
                }
            }
            connection.commit();
        }
    }

    private static String schema() {
        try (InputStream in = Database.class.getResourceAsStream("/db/schema.sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
