package com.aws.carddemo.batch;

/** COBSWAIT: waits for the hundredths of a second given in SYSIN (JCL WAITSTEP). */
public final class Cobswait implements BatchProgram {

    /** SYSIN of the WAITSTEP job. */
    static final String DEFAULT_SYSIN = "00003600";

    @Override
    public String programId() {
        return "COBSWAIT";
    }

    @Override
    public int run(BatchEnvironment env, String parm) {
        try {
            Thread.sleep(Long.parseLong((parm == null ? DEFAULT_SYSIN : parm).strip()) * 10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return 0;
    }
}
