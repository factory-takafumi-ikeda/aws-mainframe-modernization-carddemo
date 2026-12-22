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
