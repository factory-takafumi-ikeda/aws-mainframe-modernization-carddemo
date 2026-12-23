package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchSupport.repro;
import static com.aws.carddemo.batch.BatchSupport.zd;

import com.aws.carddemo.cobol.Ebcdic;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cvtra01y;
import com.aws.carddemo.record.Rec;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The SORT and IDCAMS steps of the jobs, each with the same effect on the data sets as the JCL. */
final class JobSteps {

    private static final String DEFAULT_DATES = "2022-01-01 2022-07-06";

    private static final Pic CENTS = Pic.of("9(11)");

    private JobSteps() {
    }

    /** REPROC: unloads a KSDS to a sequential data set. */
    static void unload(BatchEnvironment env, DataSet from, DataSet to) {
        List<String> records = env.readSequential(from);
        env.openSequentialOutput(to).addAll(records);
    }

    /** TRANBKP: unloads the transaction master and defines it again, empty. */
    static int tranbkp(BatchEnvironment env, String parm) {
        unload(env, DataSet.TRANSACT, DataSet.TRANSACT_BKUP);
        env.define(DataSet.TRANSACT);
        return 0;
    }

    /**
     * COMBTRAN: sorts the backup and the interest transactions together and loads them into the
     * transaction master. Both inputs are relative generation (0). Without one of them the job
     * ends with a JCL error, before SORT can create the combined data set.
     */
    static int combtran(BatchEnvironment env, String parm) {
        for (DataSet ds : List.of(DataSet.TRANSACT_BKUP, DataSet.SYSTRAN)) {
            if (!env.exists(ds)) {
                throw new JclErrorException("STEP05R SORTIN: no generation (0) of " + ds.fileName());
            }
        }
        List<String> sorted = new ArrayList<>(env.readSequential(DataSet.TRANSACT_BKUP));
        sorted.addAll(env.readSequential(DataSet.SYSTRAN));
        sorted.sort(Comparator.comparing(r -> r.substring(0, 16), Ebcdic.ORDER)); // SORT FIELDS=(TRAN-ID,A)
        env.openSequentialOutput(DataSet.TRANSACT_COMBINED).addAll(sorted);
        return repro(env, sorted, env.openIo(DataSet.TRANSACT));
    }

    /**
     * PARM-START-DATE and PARM-END-DATE of TRANREPT, in the layout of a DATEPARM record: those in
     * {@code parm} ({@code YYYY-MM-DD,YYYY-MM-DD}, as CORPT00C puts them into the JCL), else the
     * values in TRANREPT.jcl.
     */
    static String tranreptDates(String parm) {
        if (parm == null) {
            return DEFAULT_DATES;
        }
        if (!parm.matches(".{10},.{10}")) {
            throw new IllegalArgumentException("TRANREPT needs YYYY-MM-DD,YYYY-MM-DD: " + parm);
        }
        return parm.replace(',', ' ');
    }

    /**
     * TRANREPT, STEP05R: unloads the transaction master and selects the transactions processed
     * between two dates, sorted by card number. Without a {@code parm} the dates are those in
     * the JCL, whatever the DATEPARM data set says.
     */
    static int tranreptSort(BatchEnvironment env, String parm) {
        String dates = tranreptDates(parm);
        String start = dates.substring(0, 10);
        String end = dates.substring(11, 21);
        unload(env, DataSet.TRANSACT, DataSet.TRANSACT_BKUP);
        List<String> selected = new ArrayList<>();
        for (String record : env.readSequential(DataSet.TRANSACT_BKUP)) {
            String procDate = record.substring(304, 314);
            if (Ebcdic.compare(procDate, start) >= 0 && Ebcdic.compare(procDate, end) <= 0) {
                selected.add(record);
            }
        }
        selected.sort(zd(263, 16)); // SORT FIELDS=(TRAN-CARD-NUM,A)
        env.openSequentialOutput(DataSet.TRANSACT_DALY).addAll(selected);
        return 0;
    }

    /**
     * PRTCATBL: unloads the category balances and prints them sorted by account, type and
     * category. EDIT=(TTTTTTTTT.TT) has no sign, so a negative balance is printed without one.
     * The 41-byte output record is cut to the LRECL of 40.
     */
    static int prtcatbl(BatchEnvironment env, String parm) {
        unload(env, DataSet.TCATBAL, DataSet.TCATBALF_BKUP);
        List<String> sorted = new ArrayList<>(env.readSequential(DataSet.TCATBALF_BKUP));
        sorted.sort(zd(1, 11).thenComparing(r -> r.substring(11, 13), Ebcdic.ORDER).thenComparing(zd(14, 4)));
        List<String> report = env.openSequentialOutput(DataSet.TCATBALF_REPT);
        for (String record : sorted) {
            Rec r = Rec.of(Cvtra01y.LAYOUT, record);
            BigDecimal balance = r.num(Cvtra01y.TRAN_CAT_BAL);
            String digits = Zoned.encode(balance.abs().movePointRight(2), CENTS);
            report.add(Text.move(r.text(Cvtra01y.TRANCAT_ACCT_ID) + " " + r.text(Cvtra01y.TRANCAT_TYPE_CD) + " "
                    + r.text(Cvtra01y.TRANCAT_CD) + " " + digits.substring(0, 9) + "." + digits.substring(9), 40));
        }
        return 0;
    }

    /**
     * CREASTMT, STEP010 and STEP020: copies the transactions with the card number in front,
     * sorted by card number and transaction ID. OUTREC keeps 328 bytes, so the end of
     * TRAN-PROC-TS is lost.
     */
    static int creastmtSort(BatchEnvironment env, String parm) {
        List<String> sorted = new ArrayList<>(env.readSequential(DataSet.TRANSACT));
        sorted.sort(Comparator.comparing((String r) -> r.substring(262, 278), Ebcdic.ORDER)
                .thenComparing(r -> r.substring(0, 16), Ebcdic.ORDER));
        return repro(env, sorted.stream()
                .map(r -> r.substring(262, 278) + r.substring(0, 262) + r.substring(278, 328))
                .toList(), env.define(DataSet.TRXFL));
    }
}
