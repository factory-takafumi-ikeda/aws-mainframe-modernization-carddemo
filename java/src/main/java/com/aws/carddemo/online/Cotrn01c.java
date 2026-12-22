package com.aws.carddemo.online;

import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;

/** COTRN01C (transaction CT01, map COTRN01): shows one transaction. */
public final class Cotrn01c extends OnlineSupport {

    static final Cocom01y.Paging CT01 = new Cocom01y.Paging("CDEMO-CT01-TRNID", 16);

    private static final String[] DETAILS = {"TRNID", "CARDNUM", "TTYPCD", "TCATCD", "TRNSRC", "TRNAMT", "TDESC", "TORIGDT",
        "TPROCDT", "MID", "MNAME", "MCITY", "MZIP"};

    private final Rec tranRecord = Rec.workingStorage(Cvtra05y.LAYOUT);

    public Cotrn01c() {
        super("COTRN01C", "CT01", "COTRN01", CT01.layout);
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
            map.cursor("TRNIDIN");
            String selected = commarea.text(CT01.selected);
            if (!Text.isBlank(selected)) {
                map.set("TRNIDIN", selected);
                processEnterKey();
            }
            sendMap();
            return;
        }
        receiveMap();
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> throw returnToCaller("COMEN01C");
            case PF4 -> clearCurrentScreen();
            case PF5 -> throw returnTo("COTRN00C");
            default -> {
                error(null, CCDA_MSG_INVALID_KEY);
                sendMap();
            }
        }
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        map.cursor("TRNIDIN");
        if (map.isBlank("TRNIDIN")) {
            error("TRNIDIN", "Tran ID can NOT be empty...");
            sendMap();
            return;
        }
        map.spaces(DETAILS);
        readTransactFile(map.get("TRNIDIN"));
        if (errFlg) {
            return;
        }
        map.set("TRNID", tranRecord.text(Cvtra05y.TRAN_ID));
        map.set("CARDNUM", tranRecord.text(Cvtra05y.TRAN_CARD_NUM));
        map.set("TTYPCD", tranRecord.text(Cvtra05y.TRAN_TYPE_CD));
        map.set("TCATCD", tranRecord.text(Cvtra05y.TRAN_CAT_CD));
        map.set("TRNSRC", tranRecord.text(Cvtra05y.TRAN_SOURCE));
        map.set("TRNAMT", Cotrn00c.WS_TRAN_AMT.format(tranRecord.num(Cvtra05y.TRAN_AMT)));
        map.set("TDESC", tranRecord.text(Cvtra05y.TRAN_DESC));
        map.set("TORIGDT", tranRecord.text(Cvtra05y.TRAN_ORIG_TS));
        map.set("TPROCDT", tranRecord.text(Cvtra05y.TRAN_PROC_TS));
        map.set("MID", tranRecord.text(Cvtra05y.TRAN_MERCHANT_ID));
        map.set("MNAME", tranRecord.text(Cvtra05y.TRAN_MERCHANT_NAME));
        map.set("MCITY", tranRecord.text(Cvtra05y.TRAN_MERCHANT_CITY));
        map.set("MZIP", tranRecord.text(Cvtra05y.TRAN_MERCHANT_ZIP));
        sendMap();
    }

    /** READ-TRANSACT-FILE (UPDATE). */
    private void readTransactFile(String tranId) {
        FileControl.Read read = task.files().readUpdate(CicsFile.TRANSACT, tranId);
        switch (read.resp()) {
            case NORMAL -> tranRecord.raw(read.record());
            case NOTFND -> {
                error("TRNIDIN", "Transaction ID NOT found...");
                sendMap();
            }
            default -> {
                error("TRNIDIN", "Unable to lookup Transaction...");
                sendMap();
            }
        }
    }

    /** CLEAR-CURRENT-SCREEN and INITIALIZE-ALL-FIELDS. */
    private void clearCurrentScreen() {
        map.cursor("TRNIDIN");
        map.spaces("TRNIDIN");
        map.spaces(DETAILS);
        wsMessage = "";
        sendMap();
    }
}
