package com.aws.carddemo.batch;

/** CBACT02C: prints the card file (JCL READCARD, DD CARDFILE). */
public final class Cbact02c implements BatchProgram {

    @Override
    public String programId() {
        return "CBACT02C";
    }

    @Override
    public int run(BatchEnvironment env, String parm) {
        env.display("START OF EXECUTION OF PROGRAM CBACT02C");
        for (String record : env.readSequential(DataSet.CARDDATA)) {
            env.display(record);
        }
        env.display("END OF EXECUTION OF PROGRAM CBACT02C");
        return 0;
    }
}
