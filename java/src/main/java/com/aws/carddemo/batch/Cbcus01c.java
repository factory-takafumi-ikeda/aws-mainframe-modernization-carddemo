package com.aws.carddemo.batch;

/** CBCUS01C: prints the customer file, every record twice (JCL READCUST, DD CUSTFILE). */
public final class Cbcus01c implements BatchProgram {

    @Override
    public String programId() {
        return "CBCUS01C";
    }

    @Override
    public int run(BatchEnvironment env, String parm) {
        env.display("START OF EXECUTION OF PROGRAM CBCUS01C");
        for (String record : env.readSequential(DataSet.CUSTDATA)) {
            env.display(record); // 1000-CUSTFILE-GET-NEXT displays the record before the main loop does
            env.display(record);
        }
        env.display("END OF EXECUTION OF PROGRAM CBCUS01C");
        return 0;
    }
}
