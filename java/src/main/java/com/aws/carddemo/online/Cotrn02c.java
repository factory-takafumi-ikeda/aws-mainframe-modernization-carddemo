package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.cics.Browse;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cics.Task;
import com.aws.carddemo.cobol.EditedPicture;
import com.aws.carddemo.cobol.Numval;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
import java.math.BigDecimal;

/**
 * COTRN02C (transaction CT02, map COTRN02): adds a transaction.
 *
 * <p>SEND-TRNADD-SCREEN returns to CICS, so the first error ends the task: {@link #reject}.
 */
public final class Cotrn02c extends OnlineSupport {

    static final Cocom01y.Paging CT02 = new Cocom01y.Paging("CDEMO-CT02-TRNID", 16);
    static final Pic WS_TRAN_AMT_N = Pic.of("S9(9)V99");
    static final EditedPicture WS_TRAN_AMT_E = EditedPicture.of("+99999999.99");
    static final Pic WS_TRAN_ID_N = Pic.of("9(16)");
    private static final String WS_DATE_FORMAT = "YYYY-MM-DD";

    /** The data fields in the order of the "can NOT be empty" checks. */
    private static final String[][] REQUIRED = {
        {"TTYPCD", "Type CD"}, {"TCATCD", "Category CD"}, {"TRNSRC", "Source"}, {"TDESC", "Description"}, {"TRNAMT", "Amount"},
        {"TORIGDT", "Orig Date"}, {"TPROCDT", "Proc Date"}, {"MID", "Merchant ID"}, {"MNAME", "Merchant Name"},
        {"MCITY", "Merchant City"}, {"MZIP", "Merchant Zip"}};

    private final Rec cardXrefRecord = Rec.workingStorage(Cvact03y.LAYOUT);
    private final Rec tranRecord = Rec.workingStorage(Cvtra05y.LAYOUT);

    public Cotrn02c() {
        super("COTRN02C", "CT02", "COTRN02", CT02.layout);
    }

    @Override
    void procedureDivision() {
        if (noCommarea()) {
            throw returnTo("COSGN00C");
        }
        loadCommarea();
        if (!reenter()) {
            setReenter();
            map.lowValues();
            map.cursor("ACTIDIN");
            String selected = commarea.text(CT02.selected);
            if (!Text.isBlank(selected)) {
                map.set("CARDNIN", selected);
                processEnterKey();
            }
            throw sendTrnaddScreen();
        }
        receiveMap();
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> throw returnToCaller("COMEN01C");
            case PF4 -> {
                initializeAllFields();
                throw sendTrnaddScreen();
            }
            case PF5 -> copyLastTranData();
            default -> throw reject(null, CCDA_MSG_INVALID_KEY);
        }
    }

    /** SEND-TRNADD-SCREEN: sends the map and returns to CICS. */
    private Task.Exit sendTrnaddScreen() {
        sendMap();
        return returnToCics();
    }

    private Task.Exit reject(String field, String message) {
        error(field, message);
        return sendTrnaddScreen();
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        validateInputKeyFields();
        validateInputDataFields();
        switch (map.get("CONFIRM")) {
            case "Y", "y" -> addTransaction();
            case "N", "n", " ", "\0" -> throw reject("CONFIRM", "Confirm to add this transaction...");
            default -> throw reject("CONFIRM", "Invalid value. Valid values are (Y/N)...");
        }
    }

    /** VALIDATE-INPUT-KEY-FIELDS. */
    private void validateInputKeyFields() {
        if (!map.isBlank("ACTIDIN")) {
            if (!Text.isNumeric(map.get("ACTIDIN"))) {
                throw reject("ACTIDIN", "Account ID must be Numeric...");
            }
            readXref(CicsFile.CXACAIX, map.get("ACTIDIN"), "ACTIDIN", "Account ID NOT found...",
                    "Unable to lookup Acct in XREF AIX file...");
            map.set("CARDNIN", cardXrefRecord.text(Cvact03y.XREF_CARD_NUM));
        } else if (!map.isBlank("CARDNIN")) {
            if (!Text.isNumeric(map.get("CARDNIN"))) {
                throw reject("CARDNIN", "Card Number must be Numeric...");
            }
            readXref(CicsFile.CCXREF, map.get("CARDNIN"), "CARDNIN", "Card Number NOT found...",
                    "Unable to lookup Card # in XREF file...");
            map.set("ACTIDIN", cardXrefRecord.text(Cvact03y.XREF_ACCT_ID));
        } else {
            throw reject("ACTIDIN", "Account or Card Number must be entered...");
        }
    }

    /** READ-CXACAIX-FILE and READ-CCXREF-FILE. An account with several cards gives DUPKEY, which is WHEN OTHER. */
    private void readXref(CicsFile file, String key, String field, String notFound, String other) {
        FileControl.Read read = task.files().read(file, key);
        switch (read.resp()) {
            case NORMAL -> cardXrefRecord.raw(read.record());
            case NOTFND -> throw reject(field, notFound);
            default -> throw reject(field, other);
        }
    }

    /** VALIDATE-INPUT-DATA-FIELDS. */
    private void validateInputDataFields() {
        for (String[] f : REQUIRED) {
            if (map.isBlank(f[0])) {
                throw reject(f[0], f[1] + " can NOT be empty...");
            }
        }
        if (!Text.isNumeric(map.get("TTYPCD"))) {
            throw reject("TTYPCD", "Type CD must be Numeric...");
        }
        if (!Text.isNumeric(map.get("TCATCD"))) {
            throw reject("TCATCD", "Category CD must be Numeric...");
        }
        String amount = map.get("TRNAMT");
        if (amount.charAt(0) != '-' && amount.charAt(0) != '+' || !Text.isNumeric(amount.substring(1, 9)) || amount.charAt(9) != '.'
                || !Text.isNumeric(amount.substring(10, 12))) {
            throw reject("TRNAMT", "Amount should be in format -99999999.99");
        }
        requireDateFormat("TORIGDT", "Orig Date");
        requireDateFormat("TPROCDT", "Proc Date");
        map.set("TRNAMT", WS_TRAN_AMT_E.format(enteredAmount()));
        requireValidDate("TORIGDT", "Orig Date");
        requireValidDate("TPROCDT", "Proc Date");
        if (!Text.isNumeric(map.get("MID"))) {
            throw reject("MID", "Merchant ID must be Numeric...");
        }
    }

    /** COMPUTE WS-TRAN-AMT-N = FUNCTION NUMVAL-C(TRNAMTI). */
    private BigDecimal enteredAmount() {
        return WS_TRAN_AMT_N.store(Numval.numvalC(map.get("TRNAMT")));
    }

    private void requireDateFormat(String field, String name) {
        String d = map.get(field);
        if (!Text.isNumeric(d.substring(0, 4)) || d.charAt(4) != '-' || !Text.isNumeric(d.substring(5, 7)) || d.charAt(7) != '-'
                || !Text.isNumeric(d.substring(8, 10))) {
            throw reject(field, name + " should be in format YYYY-MM-DD");
        }
    }

    private void requireValidDate(String field, String name) {
        if (!Csutldtc.call(map.get(field), WS_DATE_FORMAT).acceptable()) {
            throw reject(field, name + " - Not a valid date...");
        }
    }

    /** ADD-TRANSACTION. */
    private void addTransaction() {
        readLastTransaction();
        BigDecimal wsTranIdN = WS_TRAN_ID_N.store(Zoned.lowOrderDigits(tranRecord.text(Cvtra05y.TRAN_ID)).add(BigDecimal.ONE));
        tranRecord.initialize();
        tranRecord.text(Cvtra05y.TRAN_ID, Zoned.encode(wsTranIdN, WS_TRAN_ID_N));
        tranRecord.text(Cvtra05y.TRAN_TYPE_CD, map.get("TTYPCD"));
        tranRecord.text(Cvtra05y.TRAN_CAT_CD, map.get("TCATCD"));
        tranRecord.text(Cvtra05y.TRAN_SOURCE, map.get("TRNSRC"));
        tranRecord.text(Cvtra05y.TRAN_DESC, map.get("TDESC"));
        tranRecord.num(Cvtra05y.TRAN_AMT, enteredAmount());
        tranRecord.text(Cvtra05y.TRAN_CARD_NUM, map.get("CARDNIN"));
        tranRecord.text(Cvtra05y.TRAN_MERCHANT_ID, map.get("MID"));
        tranRecord.text(Cvtra05y.TRAN_MERCHANT_NAME, map.get("MNAME"));
        tranRecord.text(Cvtra05y.TRAN_MERCHANT_CITY, map.get("MCITY"));
        tranRecord.text(Cvtra05y.TRAN_MERCHANT_ZIP, map.get("MZIP"));
        tranRecord.text(Cvtra05y.TRAN_ORIG_TS, map.get("TORIGDT"));
        tranRecord.text(Cvtra05y.TRAN_PROC_TS, map.get("TPROCDT"));
        writeTransactFile();
    }

    /** COPY-LAST-TRAN-DATA. */
    private void copyLastTranData() {
        validateInputKeyFields();
        readLastTransaction();
        map.set("TTYPCD", tranRecord.text(Cvtra05y.TRAN_TYPE_CD));
        map.set("TCATCD", tranRecord.text(Cvtra05y.TRAN_CAT_CD));
        map.set("TRNSRC", tranRecord.text(Cvtra05y.TRAN_SOURCE));
        map.set("TRNAMT", WS_TRAN_AMT_E.format(tranRecord.num(Cvtra05y.TRAN_AMT)));
        map.set("TDESC", tranRecord.text(Cvtra05y.TRAN_DESC));
        map.set("TORIGDT", tranRecord.text(Cvtra05y.TRAN_ORIG_TS));
        map.set("TPROCDT", tranRecord.text(Cvtra05y.TRAN_PROC_TS));
        map.set("MID", tranRecord.text(Cvtra05y.TRAN_MERCHANT_ID));
        map.set("MNAME", tranRecord.text(Cvtra05y.TRAN_MERCHANT_NAME));
        map.set("MCITY", tranRecord.text(Cvtra05y.TRAN_MERCHANT_CITY));
        map.set("MZIP", tranRecord.text(Cvtra05y.TRAN_MERCHANT_ZIP));
        processEnterKey();
    }

    /** STARTBR with HIGH-VALUES, READPREV and ENDBR of TRANSACT. */
    private void readLastTransaction() {
        Browse browse = task.files().startBrowse(CicsFile.TRANSACT, "\u00ff".repeat(16));
        FileControl.Read read = browse.readPrev();
        if (read.resp() == Resp.NORMAL) {
            tranRecord.raw(read.record());
        } else if (read.resp() == Resp.ENDFILE) {
            tranRecord.text(Cvtra05y.TRAN_ID, "0".repeat(16));
        } else {
            throw reject("ACTIDIN", "Unable to lookup Transaction...");
        }
    }

    /** WRITE-TRANSACT-FILE. */
    private void writeTransactFile() {
        switch (task.files().write(CicsFile.TRANSACT, tranRecord.raw())) {
            case NORMAL -> {
                initializeAllFields();
                map.color("ERRMSG", Color.GREEN);
                wsMessage = "Transaction added successfully. " + " Your Tran ID is "
                        + Text.upTo(tranRecord.text(Cvtra05y.TRAN_ID), " ") + ".";
                throw sendTrnaddScreen();
            }
            case DUPKEY, DUPREC -> throw reject("ACTIDIN", "Tran ID already exist...");
            default -> throw reject("ACTIDIN", "Unable to Add Transaction...");
        }
    }

    /** INITIALIZE-ALL-FIELDS. */
    private void initializeAllFields() {
        map.cursor("ACTIDIN");
        map.spaces("ACTIDIN", "CARDNIN", "CONFIRM");
        for (String[] f : REQUIRED) {
            map.spaces(f[0]);
        }
        wsMessage = "";
    }
}
