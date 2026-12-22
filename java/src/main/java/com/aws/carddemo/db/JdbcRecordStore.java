package com.aws.carddemo.db;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.batch.Generation;
import com.aws.carddemo.batch.RecordStore;
import com.aws.carddemo.cobol.Ebcdic;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Data sets of the batch jobs in PostgreSQL: the VSAM files in their tables, everything else in
 * {@code batch_record}. Works in the transaction of the connection.
 */
public final class JdbcRecordStore implements RecordStore {

    private final Connection connection;

    public JdbcRecordStore(Connection connection) {
        this.connection = connection;
    }

    /** Keeps online updates and other jobs out until the transaction ends; the files can still be read. */
    public void lockFiles() {
        try (Statement s = connection.createStatement()) {
            s.execute("SET LOCAL lock_timeout = 0");
            s.execute("SELECT pg_advisory_xact_lock(" + Tables.FILES_LOCK + ")");
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    @Override
    public boolean exists(DataSet ds) {
        return Tables.NAMES.containsKey(ds)
                || !query("SELECT convert_to(file_name, 'LATIN1') FROM batch_data_set WHERE file_name = ?", ds.fileName()).isEmpty();
    }

    @Override
    public List<String> read(DataSet ds) {
        if (Tables.NAMES.containsKey(ds)) {
            return query("SELECT record FROM " + Tables.NAMES.get(ds) + " ORDER BY vsam_key", null);
        }
        if (!exists(ds)) {
            throw new UncheckedIOException(new IOException("Input data set not found: " + ds.fileName()));
        }
        return records(ds.fileName());
    }

    @Override
    public void write(DataSet ds, List<String> records) {
        if (Tables.NAMES.containsKey(ds)) {
            writeTable(ds, records);
            return;
        }
        if (ds.generation()) {
            Generation.roll(ds, generations(ds), this::delete, this::rename);
        } else {
            delete(ds);
        }
        try {
            try (PreparedStatement s = connection.prepareStatement(
                    "INSERT INTO batch_data_set (file_name) VALUES (?)")) {
                s.setString(1, ds.fileName());
                s.executeUpdate();
            }            try (PreparedStatement s = connection.prepareStatement("INSERT INTO batch_record VALUES (?, ?, ?)")) {
                int number = 0;
                for (String record : records) {
                    s.setString(1, ds.fileName());
                    s.setInt(2, ++number);
                    s.setBytes(3, Tables.bytes(record));
                    s.addBatch();
                }
                s.executeBatch();
            }
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    @Override
    public void delete(DataSet ds) {
        delete(ds.fileName());
    }

    private void delete(String name) {
        update("DELETE FROM batch_data_set WHERE file_name = ?", name);
    }

    private void rename(String from, String to) {
        update("INSERT INTO batch_data_set SELECT ?, written_at FROM batch_data_set WHERE file_name = ?", to, from);
        update("UPDATE batch_record SET file_name = ? WHERE file_name = ?", to, from);
        delete(from);
    }

    private void update(String sql, String... parameters) {
        try (PreparedStatement s = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                s.setString(i + 1, parameters[i]);
            }
            s.executeUpdate();
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    @Override
    public List<Generation> generations(DataSet ds) {
        Map<String, Instant> stored = new HashMap<>();
        try (Statement s = connection.createStatement();
                ResultSet rs = s.executeQuery("SELECT file_name, written_at FROM batch_data_set")) {
            while (rs.next()) {
                stored.put(rs.getString(1), rs.getTimestamp(2).toInstant());
            }
        } catch (SQLException e) {
            throw failure(e);
        }
        return Generation.of(ds, stored);
    }

    @Override
    public List<String> read(DataSet ds, Generation generation) {
        return records(generation.storedName());
    }

    private List<String> records(String name) {
        return query("SELECT record FROM batch_record WHERE file_name = ? ORDER BY record_number", name);
    }
    /** Applies the difference between the table and {@code records}. */
    private void writeTable(DataSet ds, List<String> records) {
        Map<String, String> old = new TreeMap<>(Ebcdic.ORDER);
        for (String record : read(ds)) {
            old.put(key(ds, record), record);
        }
        List<String> added = new ArrayList<>();
        List<String> changed = new ArrayList<>();
        for (String record : records) {
            String before = old.remove(key(ds, record));
            if (before == null) {
                added.add(record);
            } else if (!before.equals(record)) {
                changed.add(record);
            }
        }
        String table = Tables.NAMES.get(ds);
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM " + table + " WHERE vsam_key = ?");
                PreparedStatement update = connection.prepareStatement("UPDATE " + table + " SET record = ? WHERE vsam_key = ?");
                PreparedStatement insert = connection.prepareStatement("INSERT INTO " + table + " (record) VALUES (?)")) {
            for (String key : old.keySet()) {
                delete.setBytes(1, Tables.key(key));
                delete.addBatch();
            }
            delete.executeBatch();
            for (String record : changed) {
                update.setBytes(1, Tables.bytes(record));
                update.setBytes(2, Tables.key(key(ds, record)));
                update.addBatch();
            }
            update.executeBatch();
            for (String record : added) {
                insert.setBytes(1, Tables.bytes(record));
                insert.addBatch();
            }
            insert.executeBatch();
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    private static String key(DataSet ds, String record) {
        return record.substring(ds.keyOffset(), ds.keyOffset() + ds.keyLength());
    }

    private List<String> query(String sql, String parameter) {
        try (PreparedStatement s = connection.prepareStatement(sql)) {
            if (parameter != null) {
                s.setString(1, parameter);
            }
            List<String> records = new ArrayList<>();
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    records.add(Tables.record(rs.getBytes(1)));
                }
            }
            return records;
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    private static UncheckedIOException failure(SQLException e) {
        return new UncheckedIOException(new IOException(e.getMessage(), e));
    }
}
