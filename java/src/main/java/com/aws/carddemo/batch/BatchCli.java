package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.db.Database;
import com.aws.carddemo.db.JobRunner;
import com.aws.carddemo.db.Settings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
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
 * </pre>
 *
 * Jobs run in the order given and share data sets, like the JCL run in sequence. After each
 * job, the data sets it wrote are in {@code --out}, with {@code SYSOUT-<JOB>.txt} (DISPLAY
 * output) and {@code RESULT-<JOB>.txt} ({@code RC=nnnn} or {@code ABEND=code}).
 * The process exit code is the highest return code, or 16 after an abend.
 *
 * <p>With {@code --db} the files in {@code --in} replace the data sets of the same name in the
 * database before the first job, and {@code --out} gets a copy of what the jobs write.
 */
public final class BatchCli {

    private final List<String> jobs = new ArrayList<>();
    private final Map<String, String> parms = new HashMap<>();
    private boolean database;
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
            if (cli.outDir != null) {
                Files.createDirectories(cli.outDir);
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
        return !jobs.isEmpty() && (database || in != null && outDir != null);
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
            if (run.abended()) {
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
            if (run.abended()) {
                break;
            }
        }
        return maxRc;
    }

    /** A store that also writes every data set to {@code copy}. */
    private record CopyingStore(RecordStore store, RecordStore copy) implements RecordStore {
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
            copy.write(ds, records);
        }

        @Override
        public void delete(DataSet ds) {
            store.delete(ds);
            copy.delete(ds);
        }
    }

    private void report(String job, JobRun run, PrintStream out, PrintStream err) throws IOException {
        if (run.abended()) {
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
        p.println("jobs: " + Jobs.names());
        p.println("--db uses " + Settings.VARIABLES);
    }
}
