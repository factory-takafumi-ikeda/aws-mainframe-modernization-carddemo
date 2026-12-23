package com.aws.carddemo.cics;

import com.aws.carddemo.online.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** TRANSACTION and PROGRAM definitions of app/csd/CARDDEMO.CSD for the base application. */
public final class Programs {

    private static final Map<String, Supplier<OnlineProgram>> PROGRAMS = new LinkedHashMap<>();
    private static final Map<String, String> TRANSACTIONS = new LinkedHashMap<>();

    static {
        define("CC00", "COSGN00C", Cosgn00c::new);
        define("CM00", "COMEN01C", Comen01c::new);
        define("CA00", "COADM01C", Coadm01c::new);
        define("CAVW", "COACTVWC", Coactvwc::new);
        define("CAUP", "COACTUPC", Coactupc::new);
        define("CCLI", "COCRDLIC", Cocrdlic::new);
        define("CCDL", "COCRDSLC", Cocrdslc::new);
        define("CCUP", "COCRDUPC", Cocrdupc::new);
        define("CT00", "COTRN00C", Cotrn00c::new);
        define("CT01", "COTRN01C", Cotrn01c::new);
        define("CT02", "COTRN02C", Cotrn02c::new);
        define("CB00", "COBIL00C", Cobil00c::new);
        define("CR00", "CORPT00C", Corpt00c::new);
        define("CU00", "COUSR00C", Cousr00c::new);
        define("CU01", "COUSR01C", Cousr01c::new);
        define("CU02", "COUSR02C", Cousr02c::new);
        define("CU03", "COUSR03C", Cousr03c::new);
    }

    private Programs() {
    }

    private static void define(String transid, String program, Supplier<OnlineProgram> factory) {
        PROGRAMS.put(program, factory);
        TRANSACTIONS.put(transid, program);
    }

    static boolean exists(String program) {
        return PROGRAMS.containsKey(program);
    }

    /** A new run unit of the program: WORKING-STORAGE is fresh in every task. */
    static OnlineProgram load(String program) {
        return PROGRAMS.get(program).get();
    }

    public static String programOf(String transid) {
        return TRANSACTIONS.get(transid);
    }

    public static String transactionOf(String program) {
        return TRANSACTIONS.entrySet().stream().filter(e -> e.getValue().equals(program)).map(Map.Entry::getKey).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown program " + program));
    }
}
