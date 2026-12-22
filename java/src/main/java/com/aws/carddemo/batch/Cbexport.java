package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.CobolDecimal;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact02y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.copybook.Cvexport;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;
import java.math.BigDecimal;
import java.util.List;

/**
 * CBEXPORT: writes customers, accounts, cross references, transactions and cards to one file of
 * 500-byte records with binary and packed items (JCL CBEXPORT).
 */
public final class Cbexport implements BatchProgram {

    static final Pic COUNTER = Pic.of("9(09)");

    private BatchEnvironment env;
    private List<String> exportOutput;
    private String wsFormattedTimestamp;
    private CobolDecimal wsSequenceCounter = CobolDecimal.zero(COUNTER);

    @Override
    public String programId() {
        return "CBEXPORT";
    }

    /** 0000-MAIN-PROCESSING. */
    @Override
    public int run(BatchEnvironment environment, String parm) {
        env = environment;
        env.display("CBEXPORT: Starting Customer Data Export");
        String now = env.clock().currentDate(); // 1050-GENERATE-TIMESTAMP
        String date = now.substring(0, 4) + "-" + now.substring(4, 6) + "-" + now.substring(6, 8);
        String time = now.substring(8, 10) + ":" + now.substring(10, 12) + ":" + now.substring(12, 14);
        wsFormattedTimestamp = date + " " + time + ".00";
        List<String> customers = env.readSequential(DataSet.CUSTDATA); // 1100-OPEN-FILES
        List<String> accounts = env.readSequential(DataSet.ACCTDATA);
        List<String> xrefs = env.readSequential(DataSet.CARDXREF);
        List<String> transactions = env.readSequential(DataSet.TRANSACT);
        List<String> cards = env.readSequential(DataSet.CARDDATA);
        exportOutput = env.openSequentialOutput(DataSet.EXPORT_DATA);
        env.display("CBEXPORT: Export Date: " + date);
        env.display("CBEXPORT: Export Time: " + time);

        // 2000-EXPORT-CUSTOMERS to 5500-EXPORT-CARDS
        export("C", "customer", "Customers", customers, Cvcus01y.LAYOUT, Cvexport.Customer.LAYOUT);
        export("A", "account", "Accounts", accounts, Cvact01y.LAYOUT, Cvexport.Account.LAYOUT);
        export("X", "cross-reference", "Cross-references", xrefs, Cvact03y.LAYOUT, Cvexport.CardXref.LAYOUT);
        export("T", "transaction", "Transactions", transactions, Cvtra05y.LAYOUT, Cvexport.Transaction.LAYOUT);
        export("D", "card", "Cards", cards, Cvact02y.LAYOUT, Cvexport.Card.LAYOUT);

        // 6000-FINALIZE
        env.display("CBEXPORT: Export completed");
        env.display("CBEXPORT: Customers Exported: " + count(customers.size()));
        env.display("CBEXPORT: Accounts Exported: " + count(accounts.size()));
        env.display("CBEXPORT: XRefs Exported: " + count(xrefs.size()));
        env.display("CBEXPORT: Transactions Exported: " + count(transactions.size()));
        env.display("CBEXPORT: Cards Exported: " + count(cards.size()));
        env.display("CBEXPORT: Total Records Exported: " + count(exportOutput.size()));
        return 0;
    }

    private void export(String type, String singular, String plural, List<String> input, Layout from, Layout to) {
        env.display("CBEXPORT: Processing " + singular + " records");
        for (String record : input) {
            exportOutput.add(createExportRecord(type, Rec.of(from, record), to));
        }
        env.display("CBEXPORT: " + plural + " exported: " + count(input.size()));
    }

    /** 2200-, 3200-, 4200-, 5200- and 5700-CREATE-...: every item moves to the EXP- item of the same name. */
    private String createExportRecord(String type, Rec from, Layout layout) {
        Rec to = Rec.workingStorage(Cvexport.EXPORT_RECORD);
        to.text(Cvexport.EXPORT_REC_TYPE, type);
        to.text(Cvexport.EXPORT_TIMESTAMP, wsFormattedTimestamp);
        wsSequenceCounter = wsSequenceCounter.add(BigDecimal.ONE);
        to.num(Cvexport.EXPORT_SEQUENCE_NUM, wsSequenceCounter);
        to.text(Cvexport.EXPORT_BRANCH_ID, "0001");
        to.text(Cvexport.EXPORT_REGION_CODE, "NORTH");
        for (Field f : from.layout().fields()) {
            to.move(from, f, layout.field("EXP-" + f.name()));
        }
        return to.raw();
    }

    static String count(int records) {
        return Zoned.encode(BigDecimal.valueOf(records), COUNTER);
    }
}
