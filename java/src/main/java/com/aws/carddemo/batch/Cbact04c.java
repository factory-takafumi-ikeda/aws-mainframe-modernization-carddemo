package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchSupport.ioError;

import com.aws.carddemo.cobol.Arith;
import com.aws.carddemo.cobol.CobolDecimal;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvtra01y;
import com.aws.carddemo.copybook.Cvtra02y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * CBACT04C: interest calculator (JCL INTCALC, STEP15, PARM='2022071800').
 *
 * <p>DD names: TCATBALF (input, sequential by key), XREFFILE (input, read by the alternate key
 * XREF-ACCT-ID), DISCGRP (input), ACCTFILE (I-O), TRANSACT (SYSTRAN(+1), sequential output).
 *
 * <p>The main loop is kept in the COBOL shape. Its ELSE branch, which would update the last
 * account, can never run because the loop ends as soon as end of file is reached, so the last
 * account's interest is never added and its cycle amounts are not reset. That is the behaviour
 * of the original program and is kept.
 */
public final class Cbact04c implements BatchProgram {

    static final Pic WS_MONTHLY_INT = Pic.of("S9(09)V99");
    static final Pic WS_TOTAL_INT = Pic.of("S9(09)V99");
    static final Pic WS_RECORD_COUNT = Pic.of("9(09)");
    static final Pic WS_TRANID_SUFFIX = Pic.of("9(06)");
    /** Default PARM of the INTCALC job. */
    public static final String DEFAULT_PARM = "2022071800";

    @Override
    public String programId() {
        return "CBACT04C";
    }

    @Override
    public int run(BatchEnvironment env, String parm) {
        return new Run(env, parm == null ? DEFAULT_PARM : parm).procedureDivision();
    }

    private static final class Run {
        private final BatchEnvironment env;
        /** LINKAGE PARM-DATE PIC X(10). */
        private final String parmDate;

        // WORKING-STORAGE SECTION
        private final Rec tranCatBalRecord = Rec.workingStorage(Cvtra01y.LAYOUT);
        private final Rec cardXrefRecord = Rec.workingStorage(Cvact03y.LAYOUT);
        private final Rec disGroupRecord = Rec.workingStorage(Cvtra02y.LAYOUT);
        private final Rec accountRecord = Rec.workingStorage(Cvact01y.LAYOUT);
        private final Rec tranRecord = Rec.workingStorage(Cvtra05y.LAYOUT);
        private String wsLastAcctNum = " ".repeat(11);
        private CobolDecimal wsMonthlyInt = CobolDecimal.zero(WS_MONTHLY_INT);
        private CobolDecimal wsTotalInt = CobolDecimal.zero(WS_TOTAL_INT);
        private boolean wsFirstTime = true;
        private CobolDecimal wsRecordCount = CobolDecimal.zero(WS_RECORD_COUNT);
        private CobolDecimal wsTranidSuffix = CobolDecimal.zero(WS_TRANID_SUFFIX);
        private boolean endOfFile;

        // Files
        private List<String> tcatbalFile;
        private int tcatbalNext;
        private IndexedFile xrefFile;
        private IndexedFile discgrpFile;
        private IndexedFile accountFile;
        private List<String> transactFile;

        Run(BatchEnvironment env, String parm) {
            this.env = env;
            this.parmDate = parm.length() >= 10 ? parm.substring(0, 10) : parm + " ".repeat(10 - parm.length());
        }

        int procedureDivision() {
            env.display("START OF EXECUTION OF PROGRAM CBACT04C");
            tcatbalFile = new ArrayList<>(env.openInput(DataSet.TCATBAL).records().values()); // 0000-TCATBALF-OPEN
            xrefFile = env.openInput(DataSet.CARDXREF); // 0100-XREFFILE-OPEN
            discgrpFile = env.openInput(DataSet.DISCGRP); // 0200-DISCGRP-OPEN
            accountFile = env.openIo(DataSet.ACCTDATA); // 0300-ACCTFILE-OPEN
            transactFile = env.openSequentialOutput(DataSet.SYSTRAN); // 0400-TRANFILE-OPEN

            while (!endOfFile) {
                if (!endOfFile) {
                    tcatbalGetNext();
                    if (!endOfFile) {
                        wsRecordCount = wsRecordCount.add(BigDecimal.ONE);
                        env.display(tranCatBalRecord.raw());
                        if (!tranCatBalRecord.text(Cvtra01y.TRANCAT_ACCT_ID).equals(wsLastAcctNum)) {
                            if (!wsFirstTime) {
                                updateAccount();
                            } else {
                                wsFirstTime = false;
                            }
                            wsTotalInt = wsTotalInt.set(BigDecimal.ZERO);
                            wsLastAcctNum = tranCatBalRecord.text(Cvtra01y.TRANCAT_ACCT_ID);
                            getAcctData(tranCatBalRecord.text(Cvtra01y.TRANCAT_ACCT_ID));
                            getXrefData(tranCatBalRecord.text(Cvtra01y.TRANCAT_ACCT_ID));
                        }
                        String key = accountRecord.text(Cvact01y.ACCT_GROUP_ID)
                                + tranCatBalRecord.text(Cvtra01y.TRANCAT_TYPE_CD)
                                + tranCatBalRecord.text(Cvtra01y.TRANCAT_CD);
                        getInterestRate(key);
                        if (disGroupRecord.num(Cvtra02y.DIS_INT_RATE).signum() != 0) {
                            computeInterest();
                            computeFees();
                        }
                    }
                } else {
                    updateAccount(); // unreachable, as in the COBOL program
                }
            }

            env.display("END OF EXECUTION OF PROGRAM CBACT04C");
            return 0;
        }

        /** 1000-TCATBALF-GET-NEXT. */
        private void tcatbalGetNext() {
            if (tcatbalNext < tcatbalFile.size()) {
                tranCatBalRecord.raw(tcatbalFile.get(tcatbalNext++));
            } else {
                endOfFile = true;
            }
        }

        /** 1050-UPDATE-ACCOUNT. */
        private void updateAccount() {
            accountRecord.num(Cvact01y.ACCT_CURR_BAL, accountRecord.dec(Cvact01y.ACCT_CURR_BAL).add(wsTotalInt));
            accountRecord.num(Cvact01y.ACCT_CURR_CYC_CREDIT, 0);
            accountRecord.num(Cvact01y.ACCT_CURR_CYC_DEBIT, 0);
            if (!accountFile.rewrite(accountRecord.raw())) {
                throw ioError(env, "ERROR RE-WRITING ACCOUNT FILE", "23");
            }
        }

        /** 1100-GET-ACCT-DATA. */
        private void getAcctData(String acctId) {
            Optional<String> r = accountFile.read(acctId);
            if (r.isEmpty()) {
                env.display("ACCOUNT NOT FOUND: " + acctId);
                throw ioError(env, "ERROR READING ACCOUNT FILE", "23");
            }
            accountRecord.raw(r.get());
        }

        /**
         * 1110-GET-XREF-DATA (READ ... KEY IS FD-XREF-ACCT-ID). When more records have the same
         * alternate key the READ succeeds with file status 02, but the program accepts only 00.
         */
        private void getXrefData(String acctId) {
            List<String> r = xrefFile.readAllByAlternate(acctId);
            if (r.isEmpty()) {
                env.display("ACCOUNT NOT FOUND: " + acctId);
                throw ioError(env, "ERROR READING XREF FILE", "23");
            }
            cardXrefRecord.raw(r.getFirst());
            if (r.size() > 1) {
                throw ioError(env, "ERROR READING XREF FILE", "02");
            }
        }

        /** 1200-GET-INTEREST-RATE, falling back to 1200-A-GET-DEFAULT-INT-RATE. */
        private void getInterestRate(String key) {
            Optional<String> r = discgrpFile.read(key);
            if (r.isPresent()) {
                disGroupRecord.raw(r.get());
                return;
            }
            env.display("DISCLOSURE GROUP RECORD MISSING");
            env.display("TRY WITH DEFAULT GROUP CODE");
            String defaultKey = "DEFAULT   " + key.substring(10);
            Optional<String> d = discgrpFile.read(defaultKey);
            if (d.isEmpty()) {
                throw ioError(env, "ERROR READING DEFAULT DISCLOSURE GROUP", "23");
            }
            disGroupRecord.raw(d.get());
        }

        /** 1300-COMPUTE-INTEREST. */
        private void computeInterest() {
            // COMPUTE WS-MONTHLY-INT = ( TRAN-CAT-BAL * DIS-INT-RATE) / 1200
            // The product has 4 decimal places; the quotient keeps 4 and is then truncated to
            // the 2 of WS-MONTHLY-INT (no ROUNDED), so cents are cut, not rounded.
            BigDecimal product = tranCatBalRecord.num(Cvtra01y.TRAN_CAT_BAL).multiply(disGroupRecord.num(Cvtra02y.DIS_INT_RATE));
            wsMonthlyInt = wsMonthlyInt.set(Arith.divide(product, BigDecimal.valueOf(1200), 4));
            wsTotalInt = wsTotalInt.add(wsMonthlyInt);
            writeTx();
        }

        /** 1300-B-WRITE-TX. */
        private void writeTx() {
            wsTranidSuffix = wsTranidSuffix.add(BigDecimal.ONE);
            // STRING PARM-DATE, WS-TRANID-SUFFIX DELIMITED BY SIZE INTO TRAN-ID
            tranRecord.overlay(Cvtra05y.TRAN_ID, parmDate + Zoned.encode(wsTranidSuffix.value(), WS_TRANID_SUFFIX));
            tranRecord.text(Cvtra05y.TRAN_TYPE_CD, "01");
            tranRecord.num(Cvtra05y.TRAN_CAT_CD, 5);
            tranRecord.text(Cvtra05y.TRAN_SOURCE, "System");
            // STRING 'Int. for a/c ', ACCT-ID DELIMITED BY SIZE INTO TRAN-DESC: the rest of TRAN-DESC is not cleared.
            tranRecord.overlay(Cvtra05y.TRAN_DESC, "Int. for a/c " + accountRecord.text(Cvact01y.ACCT_ID));
            tranRecord.num(Cvtra05y.TRAN_AMT, wsMonthlyInt);
            tranRecord.num(Cvtra05y.TRAN_MERCHANT_ID, 0);
            tranRecord.text(Cvtra05y.TRAN_MERCHANT_NAME, "");
            tranRecord.text(Cvtra05y.TRAN_MERCHANT_CITY, "");
            tranRecord.text(Cvtra05y.TRAN_MERCHANT_ZIP, "");
            tranRecord.text(Cvtra05y.TRAN_CARD_NUM, cardXrefRecord.text(Cvact03y.XREF_CARD_NUM));
            String ts = env.clock().db2Timestamp();
            tranRecord.text(Cvtra05y.TRAN_ORIG_TS, ts);
            tranRecord.text(Cvtra05y.TRAN_PROC_TS, ts);
            transactFile.add(tranRecord.raw());
        }

        /** 1400-COMPUTE-FEES: "To be implemented" in the original; does nothing. */
        private void computeFees() {
        }
    }
}
