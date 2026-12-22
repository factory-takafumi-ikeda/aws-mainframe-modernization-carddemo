package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.cobol.CobolClock;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * The outcome of one job: {@code result} is {@code RC=nnnn}, {@code ABEND=code} or {@code JCL ERROR},
 * {@code reason} says why it did not end normally, and {@code sysout} is the DISPLAY output.
 */
public record JobRun(int returnCode, String result, String reason, String sysout) {

    /** Return code reported for an abend or a JCL error. */
    public static final int FAILED = 16;

    public boolean failed() {
        return reason != null;
    }

    /**
     * Runs a job against {@code store} and writes back what it changed. After an abend the
     * updates made so far stay in the VSAM files, and the new data sets of the abended step are deleted.
     */
    public static JobRun run(String job, RecordStore store, CobolClock clock, String parm) {
        ByteArrayOutputStream sysout = new ByteArrayOutputStream();
        BatchEnvironment env = new BatchEnvironment(store, clock, new PrintStream(sysout, true, StandardCharsets.ISO_8859_1));
        return run(job, env, parm, sysout);
    }

    static JobRun run(String job, BatchEnvironment env, String parm, ByteArrayOutputStream sysout) {
        int rc = FAILED;
        String result;
        String reason = null;
        try {
            rc = Jobs.run(job, env, parm);
            result = String.format("RC=%04d", rc);
        } catch (AbendException e) {
            result = "ABEND=" + e.abendCode();
            reason = e.getMessage();
        } catch (JclErrorException e) {
            result = "JCL ERROR";
            reason = e.getMessage();
            env.display(job + " JCL ERROR " + reason);
        }
        env.flush();
        return new JobRun(rc, result, reason, sysout.toString(StandardCharsets.ISO_8859_1));
    }
}
