package com.aws.carddemo.db;

import com.aws.carddemo.batch.JobRun;
import com.aws.carddemo.batch.RecordStore;
import com.aws.carddemo.cobol.CobolClock;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.function.UnaryOperator;
import javax.sql.DataSource;

/** Runs batch jobs on the database and records them in {@code batch_job}. */
public final class JobRunner {

    private record Submitted(long number, String job, String parm) {
    }

    private final DataSource dataSource;
    private final CobolClock clock;

    public JobRunner(DataSource dataSource, CobolClock clock) {
        this.dataSource = dataSource;
        this.clock = clock;
    }

    /** Queues a job for {@link #runNextSubmitted} and returns its number. */
    public long submit(String job, String parm) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            return insert(connection, "INSERT INTO batch_job (job_name, parm) VALUES (?, ?)", job, parm);
        }
    }

    /** Runs the oldest submitted job, if any. */
    public boolean runNextSubmitted() throws SQLException {
        Submitted next = null;
        try (Connection connection = dataSource.getConnection();
                PreparedStatement s = connection.prepareStatement("""
                        UPDATE batch_job SET started_at = now() WHERE job_number = (
                            SELECT job_number FROM batch_job WHERE started_at IS NULL
                            ORDER BY job_number LIMIT 1 FOR UPDATE SKIP LOCKED)
                        RETURNING job_number, job_name, parm""");
                ResultSet rs = s.executeQuery()) {
            if (rs.next()) {
                next = new Submitted(rs.getLong(1), rs.getString(2), rs.getString(3));
            }
        }
        if (next == null) {
            return false;
        }
        run(next, UnaryOperator.identity());
        return true;
    }

    /** Runs a job now. {@code view} may wrap the store, for example to copy what the job writes. */
    public JobRun run(String job, String parm, UnaryOperator<RecordStore> view) throws SQLException {
        long number;
        try (Connection connection = dataSource.getConnection()) {
            number = insert(connection, "INSERT INTO batch_job (job_name, parm, started_at) VALUES (?, ?, now())", job, parm);
        }
        return run(new Submitted(number, job, parm), view);
    }

    private JobRun run(Submitted job, UnaryOperator<RecordStore> view) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                JdbcRecordStore store = new JdbcRecordStore(connection);
                store.lockFiles();
                JobRun run = JobRun.run(job.job(), view.apply(store), clock, job.parm());
                finish(connection, job.number(), run.result(), run.sysout());
                connection.commit();
                return run;
            } catch (UncheckedIOException e) {
                connection.rollback();
                finish(connection, job.number(), "FAILED", e.getMessage());
                connection.commit();
                throw e;
            } catch (RuntimeException e) {
                connection.rollback();
                finish(connection, job.number(), "FAILED", e.toString());
                connection.commit();
                throw e;
            }
        }
    }

    private static long insert(Connection connection, String sql, String job, String parm) throws SQLException {
        try (PreparedStatement s = connection.prepareStatement(sql + " RETURNING job_number")) {
            s.setString(1, job);
            s.setString(2, parm);
            try (ResultSet rs = s.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void finish(Connection connection, long number, String result, String sysout) throws SQLException {
        try (PreparedStatement s = connection.prepareStatement(
                "UPDATE batch_job SET ended_at = clock_timestamp(), result = ?, sysout = ? WHERE job_number = ?")) {
            s.setString(1, result);
            s.setString(2, sysout.replace('\0', ' '));
            s.setLong(3, number);
            s.executeUpdate();
        }
    }
}
