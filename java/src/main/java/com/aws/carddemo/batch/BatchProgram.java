package com.aws.carddemo.batch;

/** A batch COBOL program migrated one to one. */
public interface BatchProgram {

    /** The COBOL PROGRAM-ID, for example {@code CBTRN02C}. */
    String programId();

    /**
     * Runs the program. Returns RETURN-CODE; an abnormal end throws
     * {@link com.aws.carddemo.cobol.AbendException}.
     *
     * @param parm the EXEC PARM= value, or null
     */
    int run(BatchEnvironment env, String parm);
}
