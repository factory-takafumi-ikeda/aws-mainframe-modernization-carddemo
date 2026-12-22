package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchSupport.readInto;

import com.aws.carddemo.cobol.CobolDecimal;
import com.aws.carddemo.cobol.Ebcdic;
import com.aws.carddemo.cobol.EditedPicture;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvtra03y;
import com.aws.carddemo.copybook.Cvtra04y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.util.List;

/**
 * CBTRN03C: daily transaction report (JCL TRANREPT, STEP10R).
 *
 * <p>DD names: TRANFILE (transactions sorted by card), CARDXREF, TRANTYPE, TRANCATG, DATEPARM
 * (input), TRANREPT (output).
 *
 * <p>Two results of the original are kept because the report totals depend on them:
 * <ul>
 *   <li>At end of file the amount of the last transaction is added once more to the page and
 *       account totals. The last account total is never printed.
 *   <li>The main loop is a single sentence, so NEXT SENTENCE for a transaction outside the dates
 *       ends the program, without the page and grand totals.
 * </ul>
 */
public final class Cbtrn03c implements BatchProgram {

    static final int WS_PAGE_SIZE = 20;
    static final Pic WS_TOTAL = Pic.of("S9(09)V99");
    private static final EditedPicture TRAN_REPORT_AMT = EditedPicture.of("-ZZZ,ZZZ,ZZZ.ZZ");
    private static final EditedPicture REPT_TOTAL = EditedPicture.of("+ZZZ,ZZZ,ZZZ.ZZ");
    private static final int LRECL = 133;

    private static final String TRANSACTION_HEADER_1 = Text.move("Transaction ID", 17) + Text.move("Account ID", 12)
            + Text.move("Transaction Type", 19) + Text.move("Tran Category", 35) + Text.move("Tran Source", 14) + " "
            + Text.move("        Amount", 16);
    private static final String TRANSACTION_HEADER_2 = "-".repeat(LRECL);

    // WORKING-STORAGE SECTION
    private final Rec tranRecord = Rec.workingStorage(Cvtra05y.LAYOUT);
    private final Rec cardXrefRecord = Rec.workingStorage(Cvact03y.LAYOUT);
    private final Rec tranTypeRecord = Rec.workingStorage(Cvtra03y.LAYOUT);
    private final Rec tranCatRecord = Rec.workingStorage(Cvtra04y.LAYOUT);
    private String wsStartDate;
    private String wsEndDate;
    private boolean wsFirstTime = true;
    private long wsLineCounter;
    private CobolDecimal wsPageTotal = CobolDecimal.zero(WS_TOTAL);
    private CobolDecimal wsAccountTotal = CobolDecimal.zero(WS_TOTAL);
    private CobolDecimal wsGrandTotal = CobolDecimal.zero(WS_TOTAL);
    private String wsCurrCardNum = " ".repeat(16);

    private BatchEnvironment env;
    private IndexedFile xrefFile;
    private IndexedFile trantypeFile;
    private IndexedFile trancatgFile;
    private List<String> reportFile;

    @Override
    public String programId() {
        return "CBTRN03C";
    }

    @Override
    public int run(BatchEnvironment environment, String parm) {
        env = environment;
        env.display("START OF EXECUTION OF PROGRAM CBTRN03C");
        List<String> transactFile = env.readSequential(DataSet.TRANSACT_DALY); // 0000-TRANFILE-OPEN
        reportFile = env.openSequentialOutput(DataSet.TRANREPT); // 0100-REPTFILE-OPEN
        xrefFile = env.openInput(DataSet.CARDXREF); // 0200-CARDXREF-OPEN
        trantypeFile = env.openInput(DataSet.TRANTYPE); // 0300-TRANTYPE-OPEN
        trancatgFile = env.openInput(DataSet.TRANCATG); // 0400-TRANCATG-OPEN
        List<String> dateParms = dateParm(parm); // 0500-DATEPARM-OPEN
        if (!dateParms.isEmpty()) { // 0550-DATEPARM-READ
            wsStartDate = dateParms.getFirst().substring(0, 10);
            wsEndDate = dateParms.getFirst().substring(11, 21);
            env.display("Reporting from " + wsStartDate + " to " + wsEndDate);
            report(transactFile);
        }
        env.display("END OF EXECUTION OF PROGRAM CBTRN03C");
        return 0;
    }

    /** The job submitted by CORPT00C has the dates in its JCL (DATEPARM DD *) instead of the DATEPARM data set. */
    private List<String> dateParm(String parm) {
        return parm == null && env.exists(DataSet.DATEPARM)
                ? env.readSequential(DataSet.DATEPARM) : List.of(JobSteps.tranreptDates(parm));
    }

    private void report(List<String> transactFile) {
        for (String record : transactFile) { // 1000-TRANFILE-GET-NEXT
            tranRecord.raw(record);
            if (!inDateRange()) {
                return;
            }
            env.display(record);
            String cardNum = tranRecord.text(Cvtra05y.TRAN_CARD_NUM);
            if (!wsCurrCardNum.equals(cardNum)) {
                if (!wsFirstTime) {
                    writeAccountTotals();
                }
                wsCurrCardNum = cardNum;
                readInto(env, xrefFile, cardNum, cardXrefRecord, "INVALID CARD NUMBER : "); // 1500-A-LOOKUP-XREF
            }
            String type = tranRecord.text(Cvtra05y.TRAN_TYPE_CD);
            readInto(env, trantypeFile, type, tranTypeRecord, "INVALID TRANSACTION TYPE : "); // 1500-B-LOOKUP-TRANTYPE
            readInto(env, trancatgFile, type + tranRecord.text(Cvtra05y.TRAN_CAT_CD), tranCatRecord,
                    "INVALID TRAN CATG KEY : "); // 1500-C-LOOKUP-TRANCATG
            writeTransactionReport();
        }
        // End of file: TRAN-RECORD still holds the last transaction.
        if (inDateRange()) {
            env.display("TRAN-AMT " + tranRecord.text(Cvtra05y.TRAN_AMT));
            env.display("WS-PAGE-TOTAL" + Zoned.encode(wsPageTotal.value(), WS_TOTAL));
            addTranAmt();
            writePageTotals();
            write(total("Grand Total", 11, wsGrandTotal)); // 1110-WRITE-GRAND-TOTALS
        }
    }

    private boolean inDateRange() {
        String procDate = tranRecord.text(Cvtra05y.TRAN_PROC_TS).substring(0, 10);
        return Ebcdic.compare(procDate, wsStartDate) >= 0 && Ebcdic.compare(procDate, wsEndDate) <= 0;
    }

    private void addTranAmt() {
        wsPageTotal = wsPageTotal.add(tranRecord.num(Cvtra05y.TRAN_AMT));
        wsAccountTotal = wsAccountTotal.add(tranRecord.num(Cvtra05y.TRAN_AMT));
    }

    /** 1100-WRITE-TRANSACTION-REPORT. */
    private void writeTransactionReport() {
        if (wsFirstTime) {
            wsFirstTime = false;
            writeHeaders();
        }
        if (wsLineCounter % WS_PAGE_SIZE == 0) {
            writePageTotals();
            writeHeaders();
        }
        addTranAmt();
        writeDetail();
    }

    /** 1110-WRITE-PAGE-TOTALS. */
    private void writePageTotals() {
        write(total("Page Total", 11, wsPageTotal));
        wsGrandTotal = wsGrandTotal.add(wsPageTotal);
        wsPageTotal = CobolDecimal.zero(WS_TOTAL);
        write(TRANSACTION_HEADER_2);
        wsLineCounter += 2;
    }

    /** 1120-WRITE-ACCOUNT-TOTALS. */
    private void writeAccountTotals() {
        write(total("Account Total", 13, wsAccountTotal));
        wsAccountTotal = CobolDecimal.zero(WS_TOTAL);
        write(TRANSACTION_HEADER_2);
        wsLineCounter += 2;
    }

    private static String total(String label, int labelLength, CobolDecimal amount) {
        return Text.move(label, labelLength) + ".".repeat(97 - labelLength) + REPT_TOTAL.format(amount.value());
    }

    /** 1120-WRITE-HEADERS. */
    private void writeHeaders() {
        write(Text.move("DALYREPT", 38) + Text.move("Daily Transaction Report", 41) + "Date Range: " + wsStartDate + " to " + wsEndDate);
        write("");
        write(TRANSACTION_HEADER_1);
        write(TRANSACTION_HEADER_2);
        wsLineCounter += 4;
    }

    /** 1120-WRITE-DETAIL. */
    private void writeDetail() {
        write(tranRecord.text(Cvtra05y.TRAN_ID)
                + " " + cardXrefRecord.text(Cvact03y.XREF_ACCT_ID)
                + " " + tranRecord.text(Cvtra05y.TRAN_TYPE_CD)
                + "-" + tranTypeRecord.text(Cvtra03y.TRAN_TYPE_DESC).substring(0, 15)
                + " " + tranRecord.text(Cvtra05y.TRAN_CAT_CD)
                + "-" + tranCatRecord.text(Cvtra04y.TRAN_CAT_TYPE_DESC).substring(0, 29)
                + " " + tranRecord.text(Cvtra05y.TRAN_SOURCE)
                + "    " + TRAN_REPORT_AMT.format(tranRecord.num(Cvtra05y.TRAN_AMT)));
        wsLineCounter++;
    }

    /** 1111-WRITE-REPORT-REC. */
    private void write(String line) {
        reportFile.add(Text.move(line, LRECL));
    }
}
