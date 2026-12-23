package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.db.Database;
import com.aws.carddemo.db.JdbcRecordStore;
import com.aws.carddemo.db.JobRunner;
import com.aws.carddemo.db.Settings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

/**
 * Batch runner, from files to files or on the database of the web application:
 *
 * <pre>
 * carddemo-batch JOB [JOB ...] --in DIR --out DIR [--current-date YYYYMMDDHHMMSSss] [--parm JOB=VALUE]
 * carddemo-batch JOB [JOB ...] --db [--in DIR] [--out DIR] [--current-date ...] [--parm ...]
 * carddemo-batch --generations (--db | --in DIR) [--out DIR]
 * </pre>
 *
 * Jobs run in the order given and share data sets, like the JCL run in sequence. After each
 * job, the data sets it wrote are in {@code --out}, with {@code SYSOUT-<JOB>.txt} (DISPLAY
 * output) and {@code RESULT-<JOB>.txt} ({@code RC=nnnn}, {@code ABEND=code} or
 * {@code JCL ERROR}). An abend or a JCL error ends the run. The process exit code is then 16, else
 * the highest return code.
 *
 * <p>With {@code --db} the files in {@code --in} replace the data sets of the same name in the
 * database before the first job, and {@code --out} gets a copy of what the jobs write.
 * A file of a generation data group becomes a new generation.
 *
 * <p>When {@code --in} cannot be read, or has nothing to load into the database, no job runs and the exit
 * code is 12. For a wrong command line it is 8.
 *
 * <p>{@code --generations} lists the generations of every generation data group and, with {@code --out},
 * copies them.
 */
public final class BatchCli {

    private static final DateTimeFormatter WRITTEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final List<String> jobs = new ArrayList<>();
    private final Map<String, String> parms = new HashMap<>();
    private boolean database;
    private boolean generations;
    private Path in;
    private Path outDir;
    private CobolClock clock = CobolClock.system();

    private BatchCli() {
    }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (List.of(args).contains("--help") || List.of(args).contains("-h")) {
            usage(out);
            return 0;
        }
        BatchCli cli = new BatchCli();
        if (!cli.parse(args)) {
            usage(err);
            return 8;
        }
        for (String job : cli.jobs) {
            if (!Jobs.exists(job)) {
                err.println("Unknown job: " + job + ". Known jobs: " + Jobs.names());
                return 8;
            }
        }
        try {
            if (cli.in != null) {
                cli.checkInput(err);
            }
            if (cli.outDir != null) {
                Files.createDirectories(cli.outDir);
            }
            if (cli.generations) {
                return cli.listGenerations(out);
            }
            return cli.database ? cli.runOnDatabase(out, err) : cli.runOnFiles(out, err);
        } catch (IOException | UncheckedIOException e) {
            err.println("I/O error: " + e.getMessage());
            return 12;
        } catch (SQLException e) {
            err.println("Database error: " + e.getMessage());
            return 12;
        }
    }

    private boolean parse(String[] args) {
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--db")) {
                database = true;
                continue;
            }
            if (args[i].equals("--generations")) {
                generations = true;
                continue;
            }
            if (!args[i].startsWith("--")) {
                jobs.add(args[i].toUpperCase());
                continue;
            }
            if (i + 1 == args.length) {
                return false;
            }
            String value = args[++i];
            switch (args[i - 1]) {
                case "--in" -> in = Path.of(value);
                case "--out" -> outDir = Path.of(value);
                case "--current-date" -> clock = CobolClock.fixed(value);
                case "--parm" -> {
                    String[] kv = value.split("=", 2);
                    if (kv.length < 2) {
                        return false;
                    }
                    parms.put(kv[0].toUpperCase(), kv[1]);
                }
                default -> {
                    return false;
                }
            }
        }
        if (generations) {
            return jobs.isEmpty() && database == (in == null);
        }
        return !jobs.isEmpty() && (database || in != null && outDir != null);
    }

    private void checkInput(PrintStream err) throws IOException {
        InputDirectory input = InputDirectory.open(in);
        if (generations) {
            return;
        }
        List<String> ignored = input.check(database);
        if (!ignored.isEmpty()) {
            err.println("Warning: --in " + in + ": ignored, not the name of a data set"
                    + (database ? " to load" : "") + ": " + InputDirectory.shown(ignored));
        }
    }

    private int runOnFiles(PrintStream out, PrintStream err) throws IOException {
        ByteArrayOutputStream sysout = new ByteArrayOutputStream();
        BatchEnvironment env = new BatchEnvironment(in, outDir, clock, new PrintStream(sysout, true, StandardCharsets.ISO_8859_1));
        int maxRc = 0;
        for (String job : jobs) {
            sysout.reset();
            JobRun run = JobRun.run(job, env, parms.get(job), sysout);
            report(job, run, out, err);
            maxRc = Math.max(maxRc, run.returnCode());
            if (run.failed()) {
                break;
            }
        }
        return maxRc;
    }

    private int runOnDatabase(PrintStream out, PrintStream err) throws IOException, SQLException {
        DataSource dataSource = Settings.fromEnvironment().dataSource();
        Database.prepare(dataSource);
        if (in != null) {
            Database.load(dataSource, new RecordFiles(in, in));
        }
        JobRunner runner = new JobRunner(dataSource, clock);
        int maxRc = 0;
        for (String job : jobs) {
            JobRun run = runner.run(job, parms.get(job), store -> outDir == null ? store : new CopyingStore(store, new RecordFiles(outDir, outDir)));
            report(job, run, out, err);
            maxRc = Math.max(maxRc, run.returnCode());
            if (run.failed()) {
                break;
            }
        }
        return maxRc;
    }

    /** A store that also writes every data set to {@code copy}, a generation data group with all its generations. */
    private record CopyingStore(RecordStore store, RecordFiles copy) implements RecordStore {
        @Override
        public boolean exists(DataSet ds) {
            return store.exists(ds);
        }

        @Override
        public List<String> read(DataSet ds) {
            return store.read(ds);
        }

        @Override
        public void write(DataSet ds, List<String> records) {
            store.write(ds, records);
            if (ds.generation()) {
                copy.copyGenerations(ds, store);
            } else {
                copy.write(ds, records);
            }
        }

        @Override
        public void delete(DataSet ds) {
            store.delete(ds);
            copy.delete(ds);
        }

        @Override
        public List<Generation> generations(DataSet ds) {
            return store.generations(ds);
        }

        @Override
        public List<String> read(DataSet ds, Generation generation) {
            return store.read(ds, generation);
        }
    }

    private int listGenerations(PrintStream out) throws IOException, SQLException {
        if (!database) {
            listGenerations(new RecordFiles(in, in), out);
            return 0;
        }
        DataSource dataSource = Settings.fromEnvironment().dataSource();
        Database.prepare(dataSource);
        try (Connection connection = dataSource.getConnection()) {
            // One snapshot, so that a job that ends meanwhile cannot take a listed generation away.
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            listGenerations(new JdbcRecordStore(connection), out);
            connection.commit();
        }
        return 0;
    }

    /**
     * Lists the generations and copies them to {@code --out}. The copies all have their number in the name,
     * so that copies from an earlier day stay.
     */
    private void listGenerations(RecordStore store, PrintStream out) throws IOException {
        for (DataSet ds : DataSet.values()) {
            if (outDir != null && ds.generation() && Files.exists(outDir.resolve(ds.fileName()))) {
                throw new IOException(outDir + " has generations of its own: " + ds.fileName());
            }
        }
        for (DataSet ds : DataSet.values()) {
            List<Generation> generations = store.generations(ds);
            for (Generation g : ds.generation() ? generations : List.<Generation>of()) {
                List<String> records = store.read(ds, g);
                int relative = generations.indexOf(g) - generations.size() + 1;
                out.printf("%-34s %3d  %s %7d records%n", g.absoluteName(), relative,
                        WRITTEN.format(g.written().atZone(ZoneId.systemDefault())), records.size());
                if (outDir != null) {
                    RecordFiles.write(outDir.resolve(g.absoluteName()), records);
                }
            }
        }
    }
    private void report(String job, JobRun run, PrintStream out, PrintStream err) throws IOException {
        if (run.failed()) {
            err.println(job + " " + run.result() + ": " + run.reason());
        }
        if (outDir != null) {
            Files.writeString(outDir.resolve("SYSOUT-" + job + ".txt"), run.sysout(), StandardCharsets.ISO_8859_1);
            Files.writeString(outDir.resolve("RESULT-" + job + ".txt"), run.result() + "\n");
        }
        out.println(job + " " + run.result());
    }

    private static void usage(PrintStream p) {
        p.println("usage: carddemo-batch JOB [JOB ...] --in DIR --out DIR [--current-date YYYYMMDDHHMMSSss] [--parm JOB=VALUE]");
        p.println("       carddemo-batch JOB [JOB ...] --db [--in DIR] [--out DIR] [--current-date ...] [--parm ...]");
        p.println("       carddemo-batch --generations (--db | --in DIR) [--out DIR]");
        p.println("jobs: " + Jobs.names());
        p.println("--db uses " + Settings.VARIABLES);
    }
}
