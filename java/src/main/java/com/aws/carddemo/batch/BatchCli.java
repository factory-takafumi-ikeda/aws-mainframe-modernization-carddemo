package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.cobol.CobolClock;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * File-to-file batch runner:
 *
 * <pre>
 * carddemo-batch JOB [JOB ...] --in DIR --out DIR [--current-date YYYYMMDDHHMMSSss] [--parm JOB=VALUE]
 * </pre>
 *
 * Jobs run in the order given and share data sets, like the JCL run in sequence. After each
 * job, the data sets it wrote are in {@code --out}, with {@code SYSOUT-<JOB>.txt} (DISPLAY
 * output) and {@code RESULT-<JOB>.txt} ({@code RC=nnnn} or {@code ABEND=code}).
 * The process exit code is the highest return code, or 16 after an abend.
 */
public final class BatchCli {

    private BatchCli() {
    }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        List<String> jobs = new ArrayList<>();
        Path in = null;
        Path outDir = null;
        String currentDate = null;
        java.util.Map<String, String> parms = new java.util.HashMap<>();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--in" -> in = Path.of(args[++i]);
                case "--out" -> outDir = Path.of(args[++i]);
                case "--current-date" -> currentDate = args[++i];
                case "--parm" -> {
                    String[] kv = args[++i].split("=", 2);
                    parms.put(kv[0].toUpperCase(), kv[1]);
                }
                case "-h", "--help" -> {
                    usage(out);
                    return 0;
                }
                default -> jobs.add(args[i].toUpperCase());
            }
        }
        if (jobs.isEmpty() || in == null || outDir == null) {
            usage(err);
            return 8;
        }
        for (String job : jobs) {
            if (!Jobs.exists(job)) {
                err.println("Unknown job: " + job + ". Known jobs: " + Jobs.names());
                return 8;
            }
        }
        CobolClock clock = currentDate == null ? CobolClock.system() : CobolClock.fixed(currentDate);
        int maxRc = 0;
        ByteArrayOutputStream sysoutBytes = new ByteArrayOutputStream();
        PrintStream sysout = new PrintStream(sysoutBytes, true, StandardCharsets.ISO_8859_1);
        BatchEnvironment env = new BatchEnvironment(in, outDir, clock, sysout);
        try {
            Files.createDirectories(outDir);
            for (String job : jobs) {
                sysoutBytes.reset();
                String result;
                int rc;
                try {
                    rc = Jobs.run(job, env, parms.get(job));
                    result = String.format("RC=%04d", rc);
                } catch (AbendException e) {
                    rc = 16;
                    result = "ABEND=" + e.abendCode();
                    err.println(job + " " + result + ": " + e.getMessage());
                }
                env.flush();
                Files.writeString(outDir.resolve("SYSOUT-" + job + ".txt"), sysoutBytes.toString(StandardCharsets.ISO_8859_1), StandardCharsets.ISO_8859_1);
                Files.writeString(outDir.resolve("RESULT-" + job + ".txt"), result + "\n");
                out.println(job + " " + result);
                maxRc = Math.max(maxRc, rc);
                if (rc >= 16) {
                    break;
                }
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            err.println("I/O error: " + e.getMessage());
            return 12;
        }
        return maxRc;
    }

    private static void usage(PrintStream p) {
        p.println("usage: carddemo-batch JOB [JOB ...] --in DIR --out DIR [--current-date YYYYMMDDHHMMSSss] [--parm JOB=VALUE]");
        p.println("jobs: " + Jobs.names());
    }
}
