package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.Browse;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cics.Task;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact02y;
import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;

/** COCRDLIC (transaction CCLI, map COCRDLI): lists credit cards, seven per page. */
public final class Cocrdlic extends CardSupport {

    private static final int WS_MAX_SCREEN_LINES = 7;

    private static final Field WS_CA_LAST_CARD_NUM;
    private static final Field WS_CA_LAST_CARD_ACCT_ID;
    private static final Field WS_CA_FIRST_CARD_NUM;
    private static final Field WS_CA_FIRST_CARD_ACCT_ID;
    private static final Field WS_CA_SCREEN_NUM;
    private static final Field WS_CA_LAST_PAGE_DISPLAYED;
    private static final Field WS_CA_NEXT_PAGE_IND;
    private static final Field[] WS_ROW_ACCTNO = new Field[WS_MAX_SCREEN_LINES + 1];
    private static final Field[] WS_ROW_CARD_NUM = new Field[WS_MAX_SCREEN_LINES + 1];
    private static final Field[] WS_ROW_CARD_STATUS = new Field[WS_MAX_SCREEN_LINES + 1];
    private static final Layout WS_THIS_PROGCOMMAREA;

    static {
        Layout.Builder b = Layout.builder("WS-THIS-PROGCOMMAREA");
        WS_CA_LAST_CARD_NUM = b.x("WS-CA-LAST-CARD-NUM", 16);
        WS_CA_LAST_CARD_ACCT_ID = b.num("WS-CA-LAST-CARD-ACCT-ID", "9(11)");
        WS_CA_FIRST_CARD_NUM = b.x("WS-CA-FIRST-CARD-NUM", 16);
        WS_CA_FIRST_CARD_ACCT_ID = b.num("WS-CA-FIRST-CARD-ACCT-ID", "9(11)");
        WS_CA_SCREEN_NUM = b.num("WS-CA-SCREEN-NUM", "9(1)");
        WS_CA_LAST_PAGE_DISPLAYED = b.num("WS-CA-LAST-PAGE-DISPLAYED", "9(1)");
        WS_CA_NEXT_PAGE_IND = b.x("WS-CA-NEXT-PAGE-IND", 1);
        b.x("WS-RETURN-FLAG", 1);
        for (int i = 1; i <= WS_MAX_SCREEN_LINES; i++) {
            WS_ROW_ACCTNO[i] = b.x("WS-ROW-ACCTNO-" + i, 11);
            WS_ROW_CARD_NUM[i] = b.x("WS-ROW-CARD-NUM-" + i, 16);
            WS_ROW_CARD_STATUS[i] = b.x("WS-ROW-CARD-STATUS-" + i, 1);
        }
        WS_THIS_PROGCOMMAREA = b.build(58 + 28 * WS_MAX_SCREEN_LINES);
    }

    private static final String NO_RECORDS_FOUND = "NO RECORDS FOUND FOR THIS SEARCH CONDITION.";
    private static final String NO_MORE_RECORDS = "NO MORE RECORDS TO SHOW";
    private static final String MORE_THAN_1_ACTION = "PLEASE SELECT ONLY ONE RECORD TO VIEW OR UPDATE";

    private final Rec cardRecord = Rec.workingStorage(Cvact02y.LAYOUT);
    /** WS-EDIT-SELECT and WS-ROW-CRDSELECT-ERROR, subscripts 1 to 7. */
    private final char[] select = "        ".toCharArray();
    private final boolean[] selectError = new boolean[WS_MAX_SCREEN_LINES + 1];
    private int selected;
    private boolean protectSelectRows;
    private String ridCardNum = " ".repeat(16);

    public Cocrdlic() {
        super("COCRDLIC", "CCLI", "COCRDLI", WS_THIS_PROGCOMMAREA);
    }

    /** 0000-MAIN. */
    @Override
    void procedureDivision() {
        if (noCommarea()) {
            startAsFirstProgram();
        } else {
            loadBothCommareas();
        }
        if (!reenter() && !from(wsPgmname)) {
            prog.initialize();
            commarea.text(Cocom01y.CDEMO_LAST_MAP, map.definition().map());
            firstPageNotShown();
        }
        ccardAid = task.aid().folded();
        if (!noCommarea() && from(wsPgmname)) {
            receiveScreen();
            editInputs();
        }
        if (ccardAid != Aid.PF3 && ccardAid != Aid.PF7 && ccardAid != Aid.PF8) {
            ccardAid = Aid.ENTER;
        }
        if (ccardAid == Aid.PF3 && from(wsPgmname)) {
            setCaller();
            commarea.text(Cocom01y.CDEMO_TO_PROGRAM, LIT_MENUPGM);
            throw task.xctl(LIT_MENUPGM, commarea.raw());
        }
        if (ccardAid != Aid.PF8) {
            prog.num(WS_CA_LAST_PAGE_DISPLAYED, 9);
        }

        boolean firstPage = screenNum() == 1;
        if (inputError) {
            if (acctFilter != Flag.NOT_OK && cardFilter != Flag.NOT_OK) {
                readForward();
            }
        } else if (ccardAid == Aid.PF7 && firstPage) {
            readForwardFrom(WS_CA_FIRST_CARD_NUM);
        } else if (ccardAid == Aid.PF3 || reenter() && !from(wsPgmname)) {
            commarea.initialize();
            prog.initialize();
            startAsFirstProgram();
            readForwardFrom(WS_CA_FIRST_CARD_NUM);
        } else if (ccardAid == Aid.PF8 && prog.text(WS_CA_NEXT_PAGE_IND).equals("Y")) {
            prog.num(WS_CA_SCREEN_NUM, screenNum() + 1);
            readForwardFrom(WS_CA_LAST_CARD_NUM);
        } else if (ccardAid == Aid.PF7) {
            ridCardNum = prog.text(WS_CA_FIRST_CARD_NUM);
            prog.num(WS_CA_SCREEN_NUM, screenNum() - 1);
            readBackwards();
        } else if (ccardAid == Aid.ENTER && selected > 0 && from(wsPgmname)) {
            throw transferToSelected(select[selected] == 'S' ? "COCRDSLC" : "COCRDUPC");
        } else {
            readForwardFrom(WS_CA_FIRST_CARD_NUM);
        }
        sendMapPara();
        commarea.text(Cocom01y.CDEMO_FROM_TRANID, wsTranid);
        commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, wsPgmname);
        commarea.text(Cocom01y.CDEMO_LAST_MAPSET, LIT_CCLISTMAPSET);
        commarea.text(Cocom01y.CDEMO_LAST_MAP, map.definition().map());
    }

    private void startAsFirstProgram() {
        setCaller();
        firstPageNotShown();
    }

    /** This program becomes the caller in the commarea. CDEMO-TO-TRANID is not set. */
    private void setCaller() {
        commarea.text(Cocom01y.CDEMO_FROM_TRANID, wsTranid);
        commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, wsPgmname);
        commarea.text(Cocom01y.CDEMO_USER_TYPE, "U");
        setEnter();
        commarea.text(Cocom01y.CDEMO_LAST_MAP, map.definition().map());
        commarea.text(Cocom01y.CDEMO_LAST_MAPSET, LIT_CCLISTMAPSET);
    }

    /** SET CA-FIRST-PAGE, CA-LAST-PAGE-NOT-SHOWN TO TRUE. */
    private void firstPageNotShown() {
        prog.num(WS_CA_SCREEN_NUM, 1);
        prog.num(WS_CA_LAST_PAGE_DISPLAYED, 9);
    }

    private int screenNum() {
        return prog.num(WS_CA_SCREEN_NUM).intValue();
    }

    private Task.Exit transferToSelected(String program) {
        setCaller();
        commarea.text(Cocom01y.CDEMO_ACCT_ID, prog.text(WS_ROW_ACCTNO[selected]));
        commarea.text(Cocom01y.CDEMO_CARD_NUM, prog.text(WS_ROW_CARD_NUM[selected]));
        return task.xctl(program, commarea.raw());
    }

    /** 1000-SEND-MAP. */
    private void sendMapPara() {
        screenInit();
        map.set("PAGENO", prog.text(WS_CA_SCREEN_NUM));
        for (int i = 1; i <= WS_MAX_SCREEN_LINES; i++) {
            if (!rowIsLowValues(i)) {
                map.set("CRDSEL" + i, String.valueOf(select[i]));
                map.set("ACCTNO" + i, prog.text(WS_ROW_ACCTNO[i]));
                map.set("CRDNUM" + i, prog.text(WS_ROW_CARD_NUM[i]));
                map.set("CRDSTS" + i, prog.text(WS_ROW_CARD_STATUS[i]));
            }
            setupRowAttribute(i);
        }
        setupScreenAttrs();
        setupMessage();
        sendScreen();
    }

    private boolean rowIsLowValues(int i) {
        return Text.isLowValues(prog.text(WS_ROW_ACCTNO[i]) + prog.text(WS_ROW_CARD_NUM[i]) + prog.text(WS_ROW_CARD_STATUS[i]));
    }

    /** 1250-SETUP-ARRAY-ATTRIBS. */
    private void setupRowAttribute(int i) {
        String field = "CRDSEL" + i;
        if (rowIsLowValues(i) || protectSelectRows) {
            map.attribute(field, i == 1 ? FieldAttribute.DFHBMPRF : FieldAttribute.DFHBMPRO);
            return;
        }
        if (selectError[i]) {
            map.color(field, Color.RED);
            if (i > 1) {
                map.cursor(field);
            }
        }
        map.attribute(field, FieldAttribute.DFHBMFSE);
    }

    /** 1300-SETUP-SCREEN-ATTRS. */
    private void setupScreenAttrs() {
        if (!noCommarea() && (reenter() || !from(LIT_MENUPGM))) {
            setupFilter("ACCTSID", acctFilter, ccAcctId, Cocom01y.CDEMO_ACCT_ID);
            setupFilter("CARDSID", cardFilter, ccCardNum, Cocom01y.CDEMO_CARD_NUM);
        }
        if (acctFilter == Flag.NOT_OK) {
            map.color("ACCTSID", Color.RED);
            map.cursor("ACCTSID");
        }
        if (cardFilter == Flag.NOT_OK) {
            map.color("CARDSID", Color.RED);
            map.cursor("CARDSID");
        }
        if (!inputError) {
            map.cursor("ACCTSID");
        }
    }

    private void setupFilter(String field, Flag flag, String entered, Field commareaItem) {
        if (flag == Flag.VALID || flag == Flag.NOT_OK) {
            map.set(field, entered);
            map.attribute(field, FieldAttribute.DFHBMFSE);
        } else if (!isZero(commarea.text(commareaItem))) {
            map.set(field, commarea.text(commareaItem));
            map.attribute(field, FieldAttribute.DFHBMFSE);
        }
    }

    /** 1400-SETUP-MESSAGE. */
    private void setupMessage() {
        boolean noNextPage = prog.text(WS_CA_NEXT_PAGE_IND).equals("\0");
        boolean recActions = false;
        if (acctFilter != Flag.NOT_OK && cardFilter != Flag.NOT_OK) {
            if (ccardAid == Aid.PF7 && screenNum() == 1) {
                returnMsg("NO PREVIOUS PAGES TO DISPLAY");
            } else if (ccardAid == Aid.PF8 && noNextPage && prog.text(WS_CA_LAST_PAGE_DISPLAYED).equals("0")) {
                returnMsg("NO MORE PAGES TO DISPLAY");
            } else {
                recActions = true;
                if (ccardAid == Aid.PF8 && noNextPage) {
                    prog.num(WS_CA_LAST_PAGE_DISPLAYED, 0);
                }
            }
        }
        map.set("ERRMSG", wsMessage);
        map.set("INFOMSG", "");
        if (recActions && !wsMessage.equals(NO_RECORDS_FOUND)) {
            map.set("INFOMSG", "TYPE S FOR DETAIL, U TO UPDATE ANY RECORD");
            map.color("INFOMSG", Color.NEUTRAL);
        }
    }

    /** 2100-RECEIVE-SCREEN. */
    private void receiveScreen() {
        receiveMap();
        ccAcctId = map.get("ACCTSID");
        ccCardNum = map.get("CARDSID");
        for (int i = 1; i <= WS_MAX_SCREEN_LINES; i++) {
            select[i] = map.get("CRDSEL" + i).charAt(0);
        }
    }

    /** 2200-EDIT-INPUTS. */
    private void editInputs() {
        acctFilter = editFilter(ccAcctId, Cocom01y.CDEMO_ACCT_ID, ACCT_NOT_NUMERIC);
        cardFilter = editFilter(ccCardNum, Cocom01y.CDEMO_CARD_NUM, CARD_NOT_NUMERIC);
        if (!inputError) {
            editArray();
        }
    }

    /** 2210-EDIT-ACCOUNT and 2220-EDIT-CARD. */
    private Flag editFilter(String entered, Field commareaItem, String notNumeric) {
        if (Text.isBlank(entered) || isZero(entered)) {
            commarea.num(commareaItem, 0);
            return Flag.BLANK;
        }
        if (!Text.isNumeric(entered)) {
            inputError = true;
            protectSelectRows = true;
            firstMsg(notNumeric);
            commarea.num(commareaItem, 0);
            return Flag.NOT_OK;
        }
        commarea.text(commareaItem, entered);
        return Flag.VALID;
    }

    /** 2250-EDIT-ARRAY. */
    private void editArray() {
        long actions = String.valueOf(select).chars().filter(c -> c == 'S' || c == 'U').count();
        if (actions > 1) {
            inputError = true;
            returnMsg(MORE_THAN_1_ACTION);
        }
        for (int i = 1; i <= WS_MAX_SCREEN_LINES; i++) {
            char c = select[i];
            if (c == 'S' || c == 'U') {
                selected = i;
                selectError[i] = actions > 1;
            } else if (c != ' ' && c != 0) {
                inputError = true;
                selectError[i] = true;
                firstMsg("INVALID ACTION CODE");
            }
        }
    }

    private void readForwardFrom(Field key) {
        ridCardNum = prog.text(key);
        readForward();
    }

    /** 9000-READ-FORWARD. */
    private void readForward() {
        clearRows();
        Browse browse = task.files().startBrowse(CicsFile.CARDDAT, ridCardNum);
        readPage(browse);
        browse.end();
    }

    private void readPage(Browse browse) {
        int counter = 0;
        prog.text(WS_CA_NEXT_PAGE_IND, "Y");
        while (true) {
            FileControl.Read read = browse.readNext();
            if (read.resp() == Resp.ENDFILE) {
                noNextPage();
                setLastCard();
                if (screenNum() == 1 && counter == 0) {
                    returnMsg(NO_RECORDS_FOUND);
                }
                return;
            }
            if (read.resp() != Resp.NORMAL) {
                returnMsg(fileError("READ", CicsFile.CARDDAT, read.resp()));
                return;
            }
            cardRecord.raw(read.record());
            if (excluded()) {
                continue;
            }
            counter++;
            setRow(counter);
            if (counter == 1) {
                prog.text(WS_CA_FIRST_CARD_ACCT_ID, cardRecord.text(Cvact02y.CARD_ACCT_ID));
                prog.text(WS_CA_FIRST_CARD_NUM, cardRecord.text(Cvact02y.CARD_NUM));
                if (screenNum() == 0) {
                    prog.num(WS_CA_SCREEN_NUM, 1);
                }
            }
            if (counter == WS_MAX_SCREEN_LINES) {
                setLastCard();
                lookAhead(browse);
                return;
            }
        }
    }

    /** The READNEXT after the last line. It ignores the filters, so a next page may turn out to be empty. */
    private void lookAhead(Browse browse) {
        FileControl.Read next = browse.readNext();
        switch (next.resp()) {
            case NORMAL -> {
                cardRecord.raw(next.record());
                setLastCard();
            }
            case ENDFILE -> noNextPage();
            default -> returnMsg(fileError("READ", CicsFile.CARDDAT, next.resp()));
        }
    }

    private void noNextPage() {
        prog.text(WS_CA_NEXT_PAGE_IND, "\0");
        firstMsg(NO_MORE_RECORDS);
    }

    private void setLastCard() {
        prog.text(WS_CA_LAST_CARD_ACCT_ID, cardRecord.text(Cvact02y.CARD_ACCT_ID));
        prog.text(WS_CA_LAST_CARD_NUM, cardRecord.text(Cvact02y.CARD_NUM));
    }

    /** 9100-READ-BACKWARDS. The page ends before the current first card, which the first READPREV returns. */
    private void readBackwards() {
        clearRows();
        prog.text(WS_CA_LAST_CARD_NUM, prog.text(WS_CA_FIRST_CARD_NUM));
        prog.text(WS_CA_LAST_CARD_ACCT_ID, prog.text(WS_CA_FIRST_CARD_ACCT_ID));
        Browse browse = task.files().startBrowse(CicsFile.CARDDAT, ridCardNum);
        readPageBackwards(browse);
        browse.end();
    }

    private void readPageBackwards(Browse browse) {
        prog.text(WS_CA_NEXT_PAGE_IND, "Y");
        int counter = WS_MAX_SCREEN_LINES + 1;
        while (counter > 0) {
            FileControl.Read read = browse.readPrev();
            if (read.resp() != Resp.NORMAL) {
                returnMsg(fileError("READ", CicsFile.CARDDAT, read.resp()));
                return;
            }
            cardRecord.raw(read.record());
            if (counter > WS_MAX_SCREEN_LINES) {
                counter--;
            } else if (!excluded()) {
                setRow(counter);
                counter--;
            }
        }
        prog.text(WS_CA_FIRST_CARD_ACCT_ID, cardRecord.text(Cvact02y.CARD_ACCT_ID));
        prog.text(WS_CA_FIRST_CARD_NUM, cardRecord.text(Cvact02y.CARD_NUM));
    }

    private void clearRows() {
        for (int i = 1; i <= WS_MAX_SCREEN_LINES; i++) {
            prog.text(WS_ROW_ACCTNO[i], Text.lowValues(11));
            prog.text(WS_ROW_CARD_NUM[i], Text.lowValues(16));
            prog.text(WS_ROW_CARD_STATUS[i], "\0");
        }
    }

    private void setRow(int i) {
        prog.text(WS_ROW_CARD_NUM[i], cardRecord.text(Cvact02y.CARD_NUM));
        prog.text(WS_ROW_ACCTNO[i], cardRecord.text(Cvact02y.CARD_ACCT_ID));
        prog.text(WS_ROW_CARD_STATUS[i], cardRecord.text(Cvact02y.CARD_ACTIVE_STATUS));
    }

    /** 9500-FILTER-RECORDS. */
    private boolean excluded() {
        return acctFilter == Flag.VALID && !cardRecord.text(Cvact02y.CARD_ACCT_ID).equals(ccAcctId)
                || cardFilter == Flag.VALID && !cardRecord.text(Cvact02y.CARD_NUM).equals(ccCardNum);
    }
}
