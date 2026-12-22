package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.cics.Browse;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.cobol.EditedPicture;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
import java.math.BigDecimal;

/**
 * COBIL00C (transaction CB00, map COBIL00): pays the balance of an account in full.
 *
 * <p>SEND-BILLPAY-SCREEN does not return to CICS, so the paragraphs after an error message
 * still run as written: when the card cross reference is missing or the transaction cannot be
 * written, the account balance is reduced all the same.
 */
public final class Cobil00c extends OnlineSupport {

    /** CDEMO-CB00-INFO. */
    static final Cocom01y.Paging CB00 = new Cocom01y.Paging("CDEMO-CB00-TRNID", 16);
    static final EditedPicture WS_CURR_BAL = EditedPicture.of("+9999999999.99");
    static final Pic WS_TRAN_ID_NUM = Pic.of("9(16)");

    private final Rec accountRecord = Rec.workingStorage(Cvact01y.LAYOUT);
    private final Rec cardXrefRecord = Rec.workingStorage(Cvact03y.LAYOUT);
    private final Rec tranRecord = Rec.workingStorage(Cvtra05y.LAYOUT);
    private boolean confPay;

    public Cobil00c() {
        super("COBIL00C", "CB00", "COBIL00", CB00.layout);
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
            String selected = commarea.text(CB00.selected);
            if (!Text.isBlank(selected)) {
                map.set("ACTIDIN", selected);
                processEnterKey();
            }
            sendBillpayScreen();
            return;
        }
        receiveMap();
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> throw returnToCaller("COMEN01C");
            case PF4 -> clearCurrentScreen();
            default -> {
                error(null, CCDA_MSG_INVALID_KEY);
                sendBillpayScreen();
            }
        }
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        confPay = false;
        if (map.isBlank("ACTIDIN")) {
            error("ACTIDIN", "Acct ID can NOT be empty...");
            sendBillpayScreen();
        }
        if (!errFlg) {
            String acctId = Text.toUnsignedInteger(map.get("ACTIDIN"), 11);
            accountRecord.text(Cvact01y.ACCT_ID, acctId);
            cardXrefRecord.text(Cvact03y.XREF_ACCT_ID, acctId);
            switch (map.get("CONFIRM")) {
                case "Y", "y" -> {
                    confPay = true;
                    readAcctdatFile();
                }
                case "N", "n" -> {
                    clearCurrentScreen();
                    errFlg = true;
                }
                case " ", "\0" -> readAcctdatFile();
                default -> {
                    error("CONFIRM", "Invalid value. Valid values are (Y/N)...");
                    sendBillpayScreen();
                }
            }
            map.set("CURBAL", WS_CURR_BAL.format(accountRecord.num(Cvact01y.ACCT_CURR_BAL)));
        }
        if (!errFlg && accountRecord.num(Cvact01y.ACCT_CURR_BAL).signum() <= 0 && !map.isBlank("ACTIDIN")) {
            error("ACTIDIN", "You have nothing to pay...");
            sendBillpayScreen();
        }
        if (!errFlg) {
            if (confPay) {
                payBalance();
            } else {
                wsMessage = "Confirm to make a bill payment...";
                map.cursor("CONFIRM");
            }
            sendBillpayScreen();
        }
    }

    /** The CONF-PAY-YES branch of PROCESS-ENTER-KEY. */
    private void payBalance() {
        readCxacaixFile();
        String tranId = lastTransactionId();
        BigDecimal wsTranIdNum = WS_TRAN_ID_NUM.store(Zoned.lowOrderDigits(tranId).add(BigDecimal.ONE));
        BigDecimal balance = accountRecord.num(Cvact01y.ACCT_CURR_BAL);
        tranRecord.initialize();
        tranRecord.text(Cvtra05y.TRAN_ID, Zoned.encode(wsTranIdNum, WS_TRAN_ID_NUM));
        tranRecord.text(Cvtra05y.TRAN_TYPE_CD, "02");
        tranRecord.num(Cvtra05y.TRAN_CAT_CD, 2);
        tranRecord.text(Cvtra05y.TRAN_SOURCE, "POS TERM");
        tranRecord.text(Cvtra05y.TRAN_DESC, "BILL PAYMENT - ONLINE");
        // MOVE ACCT-CURR-BAL (S9(10)V99) TO TRAN-AMT (S9(09)V99): the tenth integer digit is dropped.
        tranRecord.num(Cvtra05y.TRAN_AMT, balance);
        tranRecord.text(Cvtra05y.TRAN_CARD_NUM, cardXrefRecord.text(Cvact03y.XREF_CARD_NUM));
        tranRecord.num(Cvtra05y.TRAN_MERCHANT_ID, 999999999);
        tranRecord.text(Cvtra05y.TRAN_MERCHANT_NAME, "BILL PAYMENT");
        tranRecord.text(Cvtra05y.TRAN_MERCHANT_CITY, "N/A");
        tranRecord.text(Cvtra05y.TRAN_MERCHANT_ZIP, "N/A");
        String wsTimestamp = currentTimestamp();
        tranRecord.text(Cvtra05y.TRAN_ORIG_TS, wsTimestamp);
        tranRecord.text(Cvtra05y.TRAN_PROC_TS, wsTimestamp);
        writeTransactFile();
        // COMPUTE ACCT-CURR-BAL = ACCT-CURR-BAL - TRAN-AMT
        accountRecord.num(Cvact01y.ACCT_CURR_BAL, balance.subtract(tranRecord.num(Cvtra05y.TRAN_AMT)));
        updateAcctdatFile();
    }

    /** GET-CURRENT-TIMESTAMP: {@code YYYY-MM-DD HH:MM:SS.000000}. */
    private String currentTimestamp() {
        String c = task.clock().currentDate();
        return c.substring(0, 4) + "-" + c.substring(4, 6) + "-" + c.substring(6, 8) + " "
                + c.substring(8, 10) + ":" + c.substring(10, 12) + ":" + c.substring(12, 14) + ".000000";
    }

    private void sendBillpayScreen() {
        sendMap();
    }

    /** READ-ACCTDAT-FILE (UPDATE). */
    private void readAcctdatFile() {
        FileControl.Read read = task.files().readUpdate(CicsFile.ACCTDAT, accountRecord.text(Cvact01y.ACCT_ID));
        switch (read.resp()) {
            case NORMAL -> accountRecord.raw(read.record());
            case NOTFND -> {
                error("ACTIDIN", "Account ID NOT found...");
                sendBillpayScreen();
            }
            default -> {
                error("ACTIDIN", "Unable to lookup Account...");
                sendBillpayScreen();
            }
        }
    }

    /** UPDATE-ACCTDAT-FILE. */
    private void updateAcctdatFile() {
        Resp resp = task.files().rewrite(CicsFile.ACCTDAT, accountRecord.raw());
        switch (resp) {
            case NORMAL -> { }
            case NOTFND -> {
                error("ACTIDIN", "Account ID NOT found...");
                sendBillpayScreen();
            }
            default -> {
                error("ACTIDIN", "Unable to Update Account...");
                sendBillpayScreen();
            }
        }
    }

    /** READ-CXACAIX-FILE. */
    private void readCxacaixFile() {
        FileControl.Read read = task.files().read(CicsFile.CXACAIX, cardXrefRecord.text(Cvact03y.XREF_ACCT_ID));
        if (read.record() != null) {
            cardXrefRecord.raw(read.record());
        }
        switch (read.resp()) {
            case NORMAL -> { }
            case NOTFND -> {
                error("ACTIDIN", "Account ID NOT found...");
                sendBillpayScreen();
            }
            default -> {
                error("ACTIDIN", "Unable to lookup XREF AIX file...");
                sendBillpayScreen();
            }
        }
    }

    /** STARTBR with HIGH-VALUES, READPREV and ENDBR of TRANSACT; zeros when the file is empty. */
    private String lastTransactionId() {
        Browse browse = task.files().startBrowse(CicsFile.TRANSACT, "\u00ff".repeat(16));
        FileControl.Read read = browse.readPrev();
        browse.end();
        return switch (read.resp()) {
            case NORMAL -> {
                // The FILLER of this record ends up in the new transaction: INITIALIZE leaves it alone.
                tranRecord.raw(read.record());
                yield tranRecord.text(Cvtra05y.TRAN_ID);
            }
            case ENDFILE -> "0".repeat(16);
            // The program goes on with TRAN-ID = HIGH-VALUES, which is not numeric data for ADD 1 TO WS-TRAN-ID-NUM.
            default -> throw new AbendException("ASRA", "Unable to lookup Transaction...");
        };
    }

    /** WRITE-TRANSACT-FILE. */
    private void writeTransactFile() {
        switch (task.files().write(CicsFile.TRANSACT, tranRecord.raw())) {
            case NORMAL -> {
                initializeAllFields();
                map.color("ERRMSG", Color.GREEN);
                wsMessage = "Payment successful. " + " Your Transaction ID is "
                        + Text.upTo(tranRecord.text(Cvtra05y.TRAN_ID), " ") + ".";
            }
            case DUPKEY, DUPREC -> error("ACTIDIN", "Tran ID already exist...");
            default -> error("ACTIDIN", "Unable to Add Bill pay Transaction...");
        }
        sendBillpayScreen();
    }

    /** CLEAR-CURRENT-SCREEN. */
    private void clearCurrentScreen() {
        initializeAllFields();
        sendBillpayScreen();
    }

    /** INITIALIZE-ALL-FIELDS. */
    private void initializeAllFields() {
        map.cursor("ACTIDIN");
        map.spaces("ACTIDIN", "CURBAL", "CONFIRM");
        wsMessage = "";
    }
}
