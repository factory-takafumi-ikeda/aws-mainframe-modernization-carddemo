package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact02y;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;

/** COCRDSLC (transaction CCDL, map COCRDSL): shows a credit card. */
public final class Cocrdslc extends CardSupport {

    private static final Layout WS_THIS_PROGCOMMAREA;

    static {
        Layout.Builder b = Layout.builder("WS-THIS-PROGCOMMAREA");
        b.x("CA-FROM-PROGRAM", 8);
        b.x("CA-FROM-TRANID", 4);
        WS_THIS_PROGCOMMAREA = b.build(12);
    }

    private static final String FOUND_CARDS_FOR_ACCOUNT = "   Displaying requested details";

    private final Rec cardRecord = Rec.workingStorage(Cvact02y.LAYOUT);
    private boolean foundCards;

    public Cocrdslc() {
        super("COCRDSLC", "CCDL", "COCRDSL", WS_THIS_PROGCOMMAREA);
    }

    /** 0000-MAIN. */
    @Override
    void procedureDivision() {
        if (!noCommarea()) {
            loadBothCommareas();
        }
        ccardAid = task.aid().folded() == Aid.PF3 ? Aid.PF3 : Aid.ENTER;
        if (ccardAid == Aid.PF3) {
            throw exitToCaller();
        }
        if (!reenter() && from(LIT_CCLISTPGM)) {
            ccAcctId = commarea.text(Cocom01y.CDEMO_ACCT_ID);
            ccCardNum = commarea.text(Cocom01y.CDEMO_CARD_NUM);
            getCardByAcctCard();
        } else if (reenter()) {
            processInputs();
            if (!inputError) {
                getCardByAcctCard();
            }
        }
        sendMapPara();
    }

    /** 2000-PROCESS-INPUTS. */
    private void processInputs() {
        receiveMap();
        ccAcctId = received("ACCTSID");
        ccCardNum = received("CARDSID");
        editAccount();
        editCard();
        if (acctFilter == Flag.BLANK && cardFilter == Flag.BLANK) {
            returnMsg(NO_INPUT_RECEIVED);
        }
    }

    /** 9100-GETCARD-BYACCTCARD: by card number only; the account number is not compared. */
    private void getCardByAcctCard() {
        FileControl.Read read = read(CicsFile.CARDDAT, ccCardNum);
        switch (read.resp()) {
            case NORMAL -> {
                cardRecord.raw(read.record());
                foundCards = true;
                wsInfoMsg = FOUND_CARDS_FOR_ACCOUNT;
            }
            case NOTFND -> {
                inputError = true;
                acctFilter = Flag.NOT_OK;
                cardFilter = Flag.NOT_OK;
                firstMsg(DID_NOT_FIND_ACCTCARD_COMBO);
            }
            default -> {
                inputError = true;
                if (returnMsgOff()) {
                    acctFilter = Flag.NOT_OK;
                }
                returnMsg(fileError("READ", CicsFile.CARDDAT, read.resp()));
            }
        }
    }

    /** 1000-SEND-MAP. */
    private void sendMapPara() {
        screenInit();
        setupScreenVars();
        setupScreenAttrs();
        setReenter();
        sendScreen();
    }

    /** 1200-SETUP-SCREEN-VARS. */
    private void setupScreenVars() {
        if (!noCommarea()) {
            if (!isZero(commarea.text(Cocom01y.CDEMO_ACCT_ID))) {
                map.set("ACCTSID", ccAcctId);
            }
            if (!isZero(commarea.text(Cocom01y.CDEMO_CARD_NUM))) {
                map.set("CARDSID", ccCardNum);
            }
            if (foundCards) {
                String expiry = cardRecord.text(Cvact02y.CARD_EXPIRAION_DATE);
                map.set("CRDNAME", cardRecord.text(Cvact02y.CARD_EMBOSSED_NAME));
                map.set("EXPMON", expiry.substring(5, 7));
                map.set("EXPYEAR", expiry.substring(0, 4));
                map.set("CRDSTCD", cardRecord.text(Cvact02y.CARD_ACTIVE_STATUS));
            }
        }
        if (wsInfoMsg.isEmpty()) {
            wsInfoMsg = WS_PROMPT_FOR_INPUT;
        }
        setMessages();
    }

    /** 1300-SETUP-SCREEN-ATTRS. */
    private void setupScreenAttrs() {
        boolean fromList = lastMapset(LIT_CCLISTMAPSET) && from(LIT_CCLISTPGM);
        for (String field : new String[] {"ACCTSID", "CARDSID"}) {
            map.attribute(field, fromList ? FieldAttribute.DFHBMPRF : FieldAttribute.DFHBMFSE);
            if (fromList) {
                map.color(field, Color.DEFAULT);
            }
        }
        map.cursor(!wrong(acctFilter) && wrong(cardFilter) ? "CARDSID" : "ACCTSID");
        markKeyField("ACCTSID", acctFilter);
        markKeyField("CARDSID", cardFilter);
        map.color("INFOMSG", Color.NEUTRAL);
    }
}
