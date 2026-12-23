package com.aws.carddemo.batch;

import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.record.Usage;
import java.math.BigDecimal;
import java.util.List;

/**
 * CBACT01C: prints the account file and copies it in three record formats (JCL READACCT, DD
 * ACCTFILE, OUTFILE, ARRYFILE, VBRCFILE).
 *
 * <p>OUT-ACCT-CURR-CYC-DEBIT is set only when the account's debit is zero, and then to 2525.00;
 * otherwise it keeps the value of the previous record. The variable-length VBRCFILE is written
 * as one line per record, 12 and 39 characters in turn.
 */
public final class Cbact01c implements BatchProgram {

    private static final int OCCURS = 5;

    private static final Layout.Builder O = Layout.builder("OUT-ACCT-REC");
    private static final Field OUT_ACCT_ID = O.num("OUT-ACCT-ID", "9(11)");
    private static final Field OUT_ACCT_ACTIVE_STATUS = O.x("OUT-ACCT-ACTIVE-STATUS", 1);
    private static final Field OUT_ACCT_CURR_BAL = O.num("OUT-ACCT-CURR-BAL", "S9(10)V99");
    private static final Field OUT_ACCT_CREDIT_LIMIT = O.num("OUT-ACCT-CREDIT-LIMIT", "S9(10)V99");
    private static final Field OUT_ACCT_CASH_CREDIT_LIMIT = O.num("OUT-ACCT-CASH-CREDIT-LIMIT", "S9(10)V99");
    private static final Field OUT_ACCT_OPEN_DATE = O.x("OUT-ACCT-OPEN-DATE", 10);
    private static final Field OUT_ACCT_EXPIRAION_DATE = O.x("OUT-ACCT-EXPIRAION-DATE", 10);
    private static final Field OUT_ACCT_REISSUE_DATE = O.x("OUT-ACCT-REISSUE-DATE", 10);
    private static final Field OUT_ACCT_CURR_CYC_CREDIT = O.num("OUT-ACCT-CURR-CYC-CREDIT", "S9(10)V99");
    private static final Field OUT_ACCT_CURR_CYC_DEBIT = O.num("OUT-ACCT-CURR-CYC-DEBIT", "S9(10)V99", Usage.COMP_3);
    private static final Field OUT_ACCT_GROUP_ID = O.x("OUT-ACCT-GROUP-ID", 10);
    private static final Layout OUT_ACCT_REC = O.build(107);

    private static final Field ARR_ACCT_ID;
    private static final Field[] ARR_ACCT_CURR_BAL = new Field[OCCURS + 1];
    private static final Field[] ARR_ACCT_CURR_CYC_DEBIT = new Field[OCCURS + 1];
    private static final Layout ARR_ARRAY_REC;

    static {
        Layout.Builder a = Layout.builder("ARR-ARRAY-REC");
        ARR_ACCT_ID = a.num("ARR-ACCT-ID", "9(11)");
        for (int i = 1; i <= OCCURS; i++) {
            ARR_ACCT_CURR_BAL[i] = a.num("ARR-ACCT-CURR-BAL-" + i, "S9(10)V99");
            ARR_ACCT_CURR_CYC_DEBIT[i] = a.num("ARR-ACCT-CURR-CYC-DEBIT-" + i, "S9(10)V99", Usage.COMP_3);
        }
        a.filler(4);
        ARR_ARRAY_REC = a.build(110);
    }

    private final Rec accountRecord = Rec.workingStorage(Cvact01y.LAYOUT);
    private final Rec outAcctRec = Rec.workingStorage(OUT_ACCT_REC);
    private final Rec arrArrayRec = Rec.workingStorage(ARR_ARRAY_REC);

    @Override
    public String programId() {
        return "CBACT01C";
    }

    @Override
    public int run(BatchEnvironment env, String parm) {
        env.display("START OF EXECUTION OF PROGRAM CBACT01C");
        List<String> acctfile = env.readSequential(DataSet.ACCTDATA);
        List<String> outFile = env.openSequentialOutput(DataSet.ACCTDATA_PSCOMP);
        List<String> arryFile = env.openSequentialOutput(DataSet.ACCTDATA_ARRYPS);
        List<String> vbrcFile = env.openSequentialOutput(DataSet.ACCTDATA_VBPS);
        for (String record : acctfile) { // 1000-ACCTFILE-GET-NEXT
            accountRecord.raw(record);
            displayAcctRecord(env);
            populAcctRecord();
            outFile.add(outAcctRec.raw());
            populArrayRecord();
            arryFile.add(arrArrayRec.raw());
            populVbrcRecord(env, vbrcFile);
            env.display(record);
        }
        env.display("END OF EXECUTION OF PROGRAM CBACT01C");
        return 0;
    }

    /** 1100-DISPLAY-ACCT-RECORD. */
    private void displayAcctRecord(BatchEnvironment env) {
        for (Field f : Cvact01y.LAYOUT.fields()) {
            if (f != Cvact01y.ACCT_ADDR_ZIP) {
                env.display(String.format("%-24s:%s", f.name(), accountRecord.text(f)));
            }
        }
        env.display("-".repeat(49));
    }

    /** 1300-POPUL-ACCT-RECORD. */
    private void populAcctRecord() {
        outAcctRec.num(OUT_ACCT_ID, accountRecord.num(Cvact01y.ACCT_ID));
        outAcctRec.text(OUT_ACCT_ACTIVE_STATUS, accountRecord.text(Cvact01y.ACCT_ACTIVE_STATUS));
        outAcctRec.num(OUT_ACCT_CURR_BAL, accountRecord.num(Cvact01y.ACCT_CURR_BAL));
        outAcctRec.num(OUT_ACCT_CREDIT_LIMIT, accountRecord.num(Cvact01y.ACCT_CREDIT_LIMIT));
        outAcctRec.num(OUT_ACCT_CASH_CREDIT_LIMIT, accountRecord.num(Cvact01y.ACCT_CASH_CREDIT_LIMIT));
        outAcctRec.text(OUT_ACCT_OPEN_DATE, accountRecord.text(Cvact01y.ACCT_OPEN_DATE));
        outAcctRec.text(OUT_ACCT_EXPIRAION_DATE, accountRecord.text(Cvact01y.ACCT_EXPIRAION_DATE));
        outAcctRec.text(OUT_ACCT_REISSUE_DATE, cobdatft(accountRecord.text(Cvact01y.ACCT_REISSUE_DATE)));
        outAcctRec.num(OUT_ACCT_CURR_CYC_CREDIT, accountRecord.num(Cvact01y.ACCT_CURR_CYC_CREDIT));
        if (accountRecord.num(Cvact01y.ACCT_CURR_CYC_DEBIT).signum() == 0) {
            outAcctRec.num(OUT_ACCT_CURR_CYC_DEBIT, new BigDecimal("2525.00"));
        }
        outAcctRec.text(OUT_ACCT_GROUP_ID, accountRecord.text(Cvact01y.ACCT_GROUP_ID));
    }

    /** CALL 'COBDATFT' with input type 2 and output type 2: YYYY-MM-DD to YYYYMMDD. */
    private static String cobdatft(String date) {
        return date.substring(0, 4) + date.substring(5, 7) + date.substring(8, 10);
    }

    /** 1400-POPUL-ARRAY-RECORD. */
    private void populArrayRecord() {
        arrArrayRec.initialize();
        arrArrayRec.num(ARR_ACCT_ID, accountRecord.num(Cvact01y.ACCT_ID));
        BigDecimal balance = accountRecord.num(Cvact01y.ACCT_CURR_BAL);
        arrArrayRec.num(ARR_ACCT_CURR_BAL[1], balance);
        arrArrayRec.num(ARR_ACCT_CURR_CYC_DEBIT[1], new BigDecimal("1005.00"));
        arrArrayRec.num(ARR_ACCT_CURR_BAL[2], balance);
        arrArrayRec.num(ARR_ACCT_CURR_CYC_DEBIT[2], new BigDecimal("1525.00"));
        arrArrayRec.num(ARR_ACCT_CURR_BAL[3], new BigDecimal("-1025.00"));
        arrArrayRec.num(ARR_ACCT_CURR_CYC_DEBIT[3], new BigDecimal("-2500.00"));
    }

    /** 1500-POPUL-VBRC-RECORD, 1550-WRITE-VB1-RECORD and 1575-WRITE-VB2-RECORD. */
    private void populVbrcRecord(BatchEnvironment env, List<String> vbrcFile) {
        String id = accountRecord.text(Cvact01y.ACCT_ID);
        String vbrcRec1 = id + accountRecord.text(Cvact01y.ACCT_ACTIVE_STATUS);
        String vbrcRec2 = id + accountRecord.text(Cvact01y.ACCT_CURR_BAL) + accountRecord.text(Cvact01y.ACCT_CREDIT_LIMIT)
                + accountRecord.text(Cvact01y.ACCT_REISSUE_DATE).substring(0, 4);
        env.display("VBRC-REC1:" + vbrcRec1);
        env.display("VBRC-REC2:" + vbrcRec2);
        vbrcFile.add(vbrcRec1);
        vbrcFile.add(vbrcRec2);
    }
}
