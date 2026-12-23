package com.aws.carddemo.db;

import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * File control over the PostgreSQL tables for one task. Each write is committed at once, because
 * the files are not recoverable (see {@link FileControl#rollback}); the connection must therefore be in
 * auto-commit mode. A row lock would end with that commit, so a record read for update is held
 * with an advisory lock of the session.
 */
public final class JdbcFileControl extends FileControl implements AutoCloseable {

    private final Connection connection;
    private boolean updating;

    public JdbcFileControl(Connection connection) {
        this.connection = connection;
    }

    @Override
    protected Read fetch(CicsFile file, String ridfld) {
        if (!file.alternate()) {
            List<String> found = query(file, "WHERE vsam_key = ?", Tables.key(ridfld));
            return found.isEmpty() ? Read.of(Resp.NOTFND) : new Read(Resp.NORMAL, found.getFirst());
        }
        String alternateKey = "substring(record FROM %d FOR %d)".formatted(
                file.dataSet().altOffset() + 1, file.dataSet().altLength());
        List<String> found = query(file, "WHERE " + alternateKey + " = ? ORDER BY vsam_key LIMIT 2", Tables.bytes(ridfld));
        if (found.isEmpty()) {
            return Read.of(Resp.NOTFND);
        }
        return new Read(found.size() > 1 ? Resp.DUPKEY : Resp.NORMAL, found.getFirst());
    }

    @Override
    protected Read fetchLocked(CicsFile file, String ridfld) {
        beginUpdate();
        try (PreparedStatement s = connection.prepareStatement("SELECT pg_advisory_lock(hashtextextended(? || encode(?, 'hex'), 0))")) {
            s.setString(1, table(file));
            s.setBytes(2, Tables.key(ridfld));
            s.execute();
        } catch (SQLException e) {
            throw ioError(e);
        }
        return fetch(file, ridfld);
    }

    @Override
    protected Resp insert(CicsFile file, String record) {
        beginUpdate();
        return update("INSERT INTO " + table(file) + " (record) VALUES (?) ON CONFLICT DO NOTHING", Tables.bytes(record)) == 1
                ? Resp.NORMAL : Resp.DUPREC;
    }

    @Override
    protected Resp replace(CicsFile file, String record) {
        return update("UPDATE " + table(file) + " SET record = ? WHERE vsam_key = ?", Tables.bytes(record),
                Tables.key(keyOf(file, record))) == 1 ? Resp.NORMAL : Resp.NOTFND;
    }

    @Override
    protected Resp remove(CicsFile file, String key) {
        return update("DELETE FROM " + table(file) + " WHERE vsam_key = ?", Tables.key(key)) == 1 ? Resp.NORMAL : Resp.NOTFND;
    }

    @Override
    protected String atOrAfter(CicsFile file, String key, boolean exclusive) {
        return first(query(file, "WHERE vsam_key " + (exclusive ? ">" : ">=") + " ? ORDER BY vsam_key LIMIT 1", Tables.key(key)));
    }

    @Override
    protected String before(CicsFile file, String key) {
        return first(key == null
                ? query(file, "ORDER BY vsam_key DESC LIMIT 1")
                : query(file, "WHERE vsam_key < ? ORDER BY vsam_key DESC LIMIT 1", Tables.key(key)));
    }

    @Override
    protected void release() {
        if (!updating) {
            return;
        }
        updating = false;
        call("SELECT pg_advisory_unlock_all()");
    }

    /** Gives up the records still held and closes the connection. */
    @Override
    public void close() throws SQLException {
        try (connection) {
            syncpoint();
        }
    }

    /** Waits for a running batch job, and keeps the next one waiting until this task ends. */
    private void beginUpdate() {
        if (!updating) {
            updating = true;
            call("SELECT pg_advisory_lock_shared(" + Tables.FILES_LOCK + ")");
        }
    }

    private void call(String sql) {
        try (Statement s = connection.createStatement()) {
            s.execute(sql);
        } catch (SQLException e) {
            throw ioError(e);
        }
    }

    private static String table(CicsFile file) {
        return Tables.NAMES.get(file.dataSet());
    }

    private static String first(List<String> records) {
        return records.isEmpty() ? null : records.getFirst();
    }

    private List<String> query(CicsFile file, String condition, byte[]... parameters) {
        try (PreparedStatement s = connection.prepareStatement("SELECT record FROM " + table(file) + " " + condition)) {
            for (int i = 0; i < parameters.length; i++) {
                s.setBytes(i + 1, parameters[i]);
            }
            List<String> records = new ArrayList<>();
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    records.add(Tables.record(rs.getBytes(1)));
                }
            }
            return records;
        } catch (SQLException e) {
            throw ioError(e);
        }
    }

    private int update(String sql, byte[]... parameters) {
        try (PreparedStatement s = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                s.setBytes(i + 1, parameters[i]);
            }
            return s.executeUpdate();
        } catch (SQLException e) {
            throw ioError(e);
        }
    }

    private static IoError ioError(SQLException e) {
        return new IoError(e.getMessage(), e);
    }
}
