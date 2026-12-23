package com.aws.carddemo.online;

import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cobol.EditedPicture;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
import java.math.BigDecimal;

/** COTRN00C (transaction CT00, map COTRN00): lists the transactions of TRANSACT. */
public final class Cotrn00c extends ListSupport {

    static final EditedPicture WS_TRAN_AMT = EditedPicture.of("+99999999.99");

    private final Rec tranRecord = Rec.workingStorage(Cvtra05y.LAYOUT);

    public Cotrn00c() {
        super("COTRN00C", "CT00", "COTRN00", new Cocom01y.Paging("CDEMO-CT00-TRNID", 16), CicsFile.TRANSACT, "TRNIDIN", "TRNID",
                "Unable to lookup transaction...");
    }

    @Override
    String previousProgram() {
        return "COMEN01C";
    }

    @Override
    String programFor(String selection) {
        return selection.equalsIgnoreCase("S") ? "COTRN01C" : null;
    }

    @Override
    String invalidSelectionMessage() {
        return "Invalid selection. Valid value is S";
    }

    @Override
    String checkSearchKey(String value) {
        return Text.isNumeric(value) ? null : "Tran ID must be Numeric ...";
    }

    @Override
    void record(String data) {
        tranRecord.raw(data);
    }

    /** POPULATE-TRAN-DATA. */
    @Override
    void populate(int row) {
        String ts = tranRecord.text(Cvtra05y.TRAN_ORIG_TS);
        map.set("TDATE" + two(row), ts.substring(5, 7) + "/" + ts.substring(8, 10) + "/" + ts.substring(2, 4));
        map.set("TDESC" + two(row), tranRecord.text(Cvtra05y.TRAN_DESC));
        map.set("TAMT0" + two(row), editedAmount(tranRecord));
    }

    /**
     * TRAN-AMT moved to an edited item. The record that the initial load puts into TRANSACT has
     * X'00' there. Showing it as zero, instead of a data exception, is an assumption about the
     * instructions the compiler generates and was not checked on z/OS.
     */
    static String editedAmount(Rec transaction) {
        return WS_TRAN_AMT.format(Text.isLowValues(transaction.text(Cvtra05y.TRAN_AMT))
                ? BigDecimal.ZERO : transaction.num(Cvtra05y.TRAN_AMT));
    }

    /** INITIALIZE-TRAN-DATA. */
    @Override
    void clear(int row) {
        map.spaces("TDATE" + two(row), "TDESC" + two(row), "TAMT0" + two(row));
    }
}
