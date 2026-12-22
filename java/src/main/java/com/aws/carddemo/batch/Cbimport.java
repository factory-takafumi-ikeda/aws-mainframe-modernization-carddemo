package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.Cbexport.count;

import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Text;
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
import java.util.List;

/**
 * CBIMPORT: splits the file written by CBEXPORT into one file per record type (JCL CBIMPORT).
 *
 * <p>The JCL has no DD statement for CARDOUT; the card file is written all the same, as the
 * program intends.
 */
public final class Cbimport implements BatchProgram {

    private static final Pic ERR_SEQUENCE = Pic.of("9(07)");

    @Override
    public String programId() {
        return "CBIMPORT";
    }

    /** 0000-MAIN-PROCESSING. */
    @Override
    public int run(BatchEnvironment env, String parm) {
        env.display("CBIMPORT: Starting Customer Data Import");
        String now = env.clock().currentDate();
        List<String> exportInput = env.readSequential(DataSet.EXPORT_DATA); // 1100-OPEN-FILES
        List<String> customers = env.openSequentialOutput(DataSet.CUSTDATA_IMPORT);
        List<String> accounts = env.openSequentialOutput(DataSet.ACCTDATA_IMPORT);
        List<String> xrefs = env.openSequentialOutput(DataSet.CARDXREF_IMPORT);
        List<String> transactions = env.openSequentialOutput(DataSet.TRANSACT_IMPORT);
        List<String> cards = env.openSequentialOutput(DataSet.CARDDATA_IMPORT);
        List<String> errors = env.openSequentialOutput(DataSet.IMPORT_ERRORS);
        env.display("CBIMPORT: Import Date: " + now.substring(0, 4) + "-" + now.substring(4, 6) + "-" + now.substring(6, 8));
        env.display("CBIMPORT: Import Time: " + now.substring(8, 10) + ":" + now.substring(10, 12) + ":" + now.substring(12, 14));

        for (String record : exportInput) { // 2200-PROCESS-RECORD-BY-TYPE
            switch (record.charAt(0)) {
                case 'C' -> customers.add(restore(record, Cvexport.Customer.LAYOUT, Cvcus01y.LAYOUT));
                case 'A' -> accounts.add(restore(record, Cvexport.Account.LAYOUT, Cvact01y.LAYOUT));
                case 'X' -> xrefs.add(restore(record, Cvexport.CardXref.LAYOUT, Cvact03y.LAYOUT));
                case 'T' -> transactions.add(restore(record, Cvexport.Transaction.LAYOUT, Cvtra05y.LAYOUT));
                case 'D' -> cards.add(restore(record, Cvexport.Card.LAYOUT, Cvact02y.LAYOUT));
                default -> errors.add(unknownRecord(env, record));
            }
        }
        env.display("CBIMPORT: Import validation completed"); // 3000-VALIDATE-IMPORT
        env.display("CBIMPORT: No validation errors detected");

        // 4000-FINALIZE
        env.display("CBIMPORT: Import completed");
        env.display("CBIMPORT: Total Records Read: " + count(exportInput.size()));
        env.display("CBIMPORT: Customers Imported: " + count(customers.size()));
        env.display("CBIMPORT: Accounts Imported: " + count(accounts.size()));
        env.display("CBIMPORT: XRefs Imported: " + count(xrefs.size()));
        env.display("CBIMPORT: Transactions Imported: " + count(transactions.size()));
        env.display("CBIMPORT: Cards Imported: " + count(cards.size()));
        env.display("CBIMPORT: Errors Written: " + count(errors.size()));
        env.display("CBIMPORT: Unknown Record Types: " + count(errors.size()));
        return 0;
    }

    /** 2300- to 2650-PROCESS-...-RECORD: every item moves from the EXP- item of the same name. */
    private static String restore(String record, Layout from, Layout layout) {
        Rec export = Rec.of(from, record);
        Rec to = Rec.workingStorage(layout);
        for (Field f : layout.fields()) {
            to.move(export, from.field("EXP-" + f.name()), f);
        }
        return to.raw();
    }

    /** 2700-PROCESS-UNKNOWN-RECORD: WS-ERROR-RECORD. */
    private static String unknownRecord(BatchEnvironment env, String record) {
        Rec export = Rec.of(Cvexport.EXPORT_RECORD, record);
        return Text.move(Text.move(env.clock().currentDate(), 26)
                + "|" + export.text(Cvexport.EXPORT_REC_TYPE)
                + "|" + Zoned.encode(export.num(Cvexport.EXPORT_SEQUENCE_NUM), ERR_SEQUENCE)
                + "|" + "Unknown record type encountered", 132);
    }
}
