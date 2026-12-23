package com.aws.carddemo.batch;

/** CBACT03C: prints the card cross reference file, every record twice (JCL READXREF, DD XREFFILE). */
public final class Cbact03c implements BatchProgram {

    @Override
    public String programId() {
        return "CBACT03C";
    }

    @Override
    public int run(BatchEnvironment env, String parm) {
        env.display("START OF EXECUTION OF PROGRAM CBACT03C");
        for (String record : env.readSequential(DataSet.CARDXREF)) {
            env.display(record); // 1000-XREFFILE-GET-NEXT displays the record before the main loop does
            env.display(record);
        }
        env.display("END OF EXECUTION OF PROGRAM CBACT03C");
        return 0;
    }
}
