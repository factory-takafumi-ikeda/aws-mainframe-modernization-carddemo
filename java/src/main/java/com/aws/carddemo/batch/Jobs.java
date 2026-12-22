package com.aws.carddemo.batch;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * JCL jobs and the programs their steps run. A job runs its steps in JCL order; SORT and
 * IDCAMS steps are implemented as Java steps with the same effect on the data sets.
 */
public final class Jobs {

    private interface Step {
        int run(BatchEnvironment env, String parm);
    }

    private static final Map<String, List<Supplier<Step>>> JOBS = new LinkedHashMap<>();

    static {
        JOBS.put("POSTTRAN", List.of(() -> new Cbtrn02c()::run));
        JOBS.put("INTCALC", List.of(() -> new Cbact04c()::run));
        JOBS.put("TRANBKP", List.of(() -> JobSteps::tranbkp));
        JOBS.put("COMBTRAN", List.of(() -> JobSteps::combtran));
        JOBS.put("CREASTMT", List.of(() -> JobSteps::creastmtSort, () -> new Cbstm03a()::run));
        JOBS.put("TRANREPT", List.of(() -> JobSteps::tranreptSort, () -> new Cbtrn03c()::run));
        JOBS.put("PRTCATBL", List.of(() -> JobSteps::prtcatbl));
        JOBS.put("READACCT", List.of(() -> new Cbact01c()::run));
        JOBS.put("READCARD", List.of(() -> new Cbact02c()::run));
        JOBS.put("READXREF", List.of(() -> new Cbact03c()::run));
        JOBS.put("READCUST", List.of(() -> new Cbcus01c()::run));
        JOBS.put("CBTRN01C", List.of(() -> new Cbtrn01c()::run));
        JOBS.put("CBEXPORT", List.of(() -> new Cbexport()::run));
        JOBS.put("CBIMPORT", List.of(() -> new Cbimport()::run));
        JOBS.put("WAITSTEP", List.of(() -> new Cobswait()::run));
    }

    private Jobs() {
    }

    static boolean exists(String job) {
        return JOBS.containsKey(job);
    }

    static String names() {
        return String.join(", ", JOBS.keySet());
    }

    /** Runs the steps of a job and returns the highest step return code. */
    public static int run(String job, BatchEnvironment env, String parm) {
        int rc = 0;
        for (Supplier<Step> s : JOBS.get(job)) {
            rc = Math.max(rc, s.get().run(env, parm));
        }
        return rc;
    }
}
