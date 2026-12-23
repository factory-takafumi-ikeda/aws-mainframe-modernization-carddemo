package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact02y;
import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;

/** COCRDUPC (transaction CCUP, map COCRDUP): updates the name, status and expiry date of a credit card. */
public final class Cocrdupc extends CardSupport {

    /** CCUP-OLD-DETAILS or CCUP-NEW-DETAILS. */
    private static final class Details {
        final Field acctid;
        final Field cardid;
        final Field cvvCd;
        final Field crdname;
        final Field expyear;
        final Field expmon;
        final Field expday;
        final Field crdstcd;

        Details(Layout.Builder b, String prefix) {
            acctid = b.x(prefix + "-ACCTID", 11);
            cardid = b.x(prefix + "-CARDID", 16);
            cvvCd = b.x(prefix + "-CVV-CD", 3);
            crdname = b.x(prefix + "-CRDNAME", 50);
            expyear = b.x(prefix + "-EXPYEAR", 4);
            expmon = b.x(prefix + "-EXPMON", 2);
            expday = b.x(prefix + "-EXPDAY", 2);
            crdstcd = b.x(prefix + "-CRDSTCD", 1);
        }

        Field[] all() {
            return new Field[] {acctid, cardid, cvvCd, crdname, expyear, expmon, expday, crdstcd};
        }

        /** CCUP-xxx-CARDDATA. */
        String cardData(Rec r) {
            return r.slice(crdname.offset(), crdstcd.end() - crdname.offset());
        }
    }

    private static final Field CCUP_CHANGE_ACTION;
    private static final Details OLD;
    private static final Details NEW;
    private static final Layout WS_THIS_PROGCOMMAREA;

    static {
        Layout.Builder b = Layout.builder("WS-THIS-PROGCOMMAREA");
        CCUP_CHANGE_ACTION = b.x("CCUP-CHANGE-ACTION", 1);
        OLD = new Details(b, "CCUP-OLD");
        NEW = new Details(b, "CCUP-NEW");
        b.filler(150);
        WS_THIS_PROGCOMMAREA = b.build(1 + 2 * 89 + 150);
    }

    /** The values of CCUP-CHANGE-ACTION. */
    private static final char SHOW_DETAILS = 'S';
    private static final char CHANGES_NOT_OK = 'E';
    private static final char CHANGES_OK_NOT_CONFIRMED = 'N';
    private static final char OKAYED_AND_DONE = 'C';
    private static final char OKAYED_LOCK_ERROR = 'L';
    private static final char OKAYED_BUT_FAILED = 'F';

    private static final String FOUND_CARDS_FOR_ACCOUNT = "Details of selected card shown above";
    private static final String NO_CHANGES_DETECTED = "No change detected with respect to values fetched.";
    private static final String STATUS_MUST_BE_YES_NO = "Card Active Status must be Y or N";
    private static final String EXPIRY_MONTH_NOT_VALID = "Card expiry month must be between 1 and 12";
    private static final String EXPIRY_YEAR_NOT_VALID = "Invalid card expiry year";
    private static final String COULD_NOT_LOCK_FOR_UPDATE = "Could not lock record for update";
    private static final String DATA_WAS_CHANGED_BEFORE_UPDATE = "Record changed by some one else. Please review";
    private static final String LOCKED_BUT_UPDATE_FAILED = "Update of record failed";

    private final Rec cardRecord = Rec.workingStorage(Cvact02y.LAYOUT);
    private Flag cardName = Flag.BLANK;
    private Flag cardStatus = Flag.BLANK;
    private Flag expiryMonth = Flag.BLANK;
    private Flag expiryYear = Flag.BLANK;

    public Cocrdupc() {
        super("COCRDUPC", "CCUP", "COCRDUP", WS_THIS_PROGCOMMAREA);
    }

    private char action() {
        return prog.text(CCUP_CHANGE_ACTION).charAt(0);
    }

    private void action(char value) {
        prog.text(CCUP_CHANGE_ACTION, String.valueOf(value));
    }

    /** CCUP-DETAILS-NOT-FETCHED. */
    private boolean detailsNotFetched() {
        return action() == ' ' || action() == 0;
    }

    private boolean changesFailed() {
        return action() == OKAYED_LOCK_ERROR || action() == OKAYED_BUT_FAILED;
    }

    /** 0000-MAIN. */
    @Override
    void procedureDivision() {
        if (!noCommarea()) {
            loadBothCommareas();
        }
        ccardAid = switch (task.aid().folded()) {
            case PF3 -> Aid.PF3;
            case PF5 -> action() == CHANGES_OK_NOT_CONFIRMED ? Aid.PF5 : Aid.ENTER;
            case PF12 -> detailsNotFetched() ? Aid.ENTER : Aid.PF12;
            default -> Aid.ENTER;
        };
        boolean finished = action() == OKAYED_AND_DONE || changesFailed();
        if (ccardAid == Aid.PF3 || finished && lastMapset(LIT_CCLISTMAPSET)) {
            if (lastMapset(LIT_CCLISTMAPSET)) {
                commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
                commarea.num(Cocom01y.CDEMO_CARD_NUM, 0);
            }
            task.files().syncpoint();
            throw exitToCaller();
        }
        if ((!reenter() || ccardAid == Aid.PF12) && from(LIT_CCLISTPGM)) {
            setReenter();
            acctFilter = Flag.VALID;
            cardFilter = Flag.VALID;
            ccAcctId = commarea.text(Cocom01y.CDEMO_ACCT_ID);
            ccCardNum = commarea.text(Cocom01y.CDEMO_CARD_NUM);
            readData();
            action(SHOW_DETAILS);
            sendMapPara();
        } else if (!reenter() && (detailsNotFetched() || from(LIT_MENUPGM))) {
            prog.initialize();
            askForSearchKeys();
        } else if (finished) {
            prog.initialize();
            commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
            commarea.num(Cocom01y.CDEMO_CARD_NUM, 0);
            setEnter();
            askForSearchKeys();
        } else {
            receiveMapPara();
            editMapInputs();
            decideAction();
            sendMapPara();
        }
    }

    private void askForSearchKeys() {
        sendMapPara();
        setReenter();
        action('\0');
    }

    /** 1100-RECEIVE-MAP. The card verification value is not on the screen, so CCUP-NEW-CVV-CD stays blank. */
    private void receiveMapPara() {
        receiveMap();
        for (Field f : NEW.all()) {
            prog.text(f, "");
        }
        ccAcctId = received("ACCTSID");
        ccCardNum = received("CARDSID");
        prog.text(NEW.acctid, ccAcctId);
        prog.text(NEW.cardid, ccCardNum);
        prog.text(NEW.crdname, received("CRDNAME"));
        prog.text(NEW.crdstcd, received("CRDSTCD"));
        prog.text(NEW.expday, map.get("EXPDAY"));
        prog.text(NEW.expmon, received("EXPMON"));
        prog.text(NEW.expyear, received("EXPYEAR"));
    }

    /** 1200-EDIT-MAP-INPUTS. */
    private void editMapInputs() {
        if (detailsNotFetched()) {
            editAccount();
            prog.text(NEW.acctid, acctFilter == Flag.VALID ? ccAcctId : Text.lowValues(11));
            editCard();
            prog.text(NEW.cardid, switch (cardFilter) {
                case VALID -> ccCardNum;
                case BLANK -> "0".repeat(16);
                default -> Text.lowValues(16);
            });
            for (Field f : new Field[] {NEW.crdname, NEW.expyear, NEW.expmon, NEW.expday, NEW.crdstcd}) {
                prog.text(f, Text.lowValues(f.length()));
            }
            if (acctFilter == Flag.BLANK && cardFilter == Flag.BLANK) {
                returnMsg(NO_INPUT_RECEIVED);
            }
            return;
        }
        wsInfoMsg = FOUND_CARDS_FOR_ACCOUNT;
        acctFilter = Flag.VALID;
        cardFilter = Flag.VALID;
        commarea.text(Cocom01y.CDEMO_ACCT_ID, Text.toUnsignedInteger(prog.text(OLD.acctid), 11));
        commarea.text(Cocom01y.CDEMO_CARD_NUM, Text.toUnsignedInteger(prog.text(OLD.cardid), 16));
        cardRecord.text(Cvact02y.CARD_EMBOSSED_NAME, prog.text(OLD.crdname));
        cardRecord.text(Cvact02y.CARD_ACTIVE_STATUS, prog.text(OLD.crdstcd));
        if (Text.upperCase(NEW.cardData(prog)).equals(Text.upperCase(OLD.cardData(prog)))) {
            returnMsg(NO_CHANGES_DETECTED);
        }
        if (noChangesDetected() || action() == CHANGES_OK_NOT_CONFIRMED) {
            cardName = Flag.VALID;
            cardStatus = Flag.VALID;
            expiryMonth = Flag.VALID;
            expiryYear = Flag.VALID;
            return;
        }
        action(CHANGES_NOT_OK);
        cardName = editName(prog.text(NEW.crdname));
        cardStatus = edit(prog.text(NEW.crdstcd), "YN".contains(prog.text(NEW.crdstcd)), STATUS_MUST_BE_YES_NO);
        expiryMonth = edit(prog.text(NEW.expmon), between(prog.text(NEW.expmon), 1, 12), EXPIRY_MONTH_NOT_VALID);
        expiryYear = edit(prog.text(NEW.expyear), between(prog.text(NEW.expyear), 1950, 2099), EXPIRY_YEAR_NOT_VALID);
        if (!inputError) {
            action(CHANGES_OK_NOT_CONFIRMED);
        }
    }

    private boolean noChangesDetected() {
        return wsMessage.equals(NO_CHANGES_DETECTED);
    }

    /** 1230-EDIT-NAME. */
    private Flag editName(String name) {
        if (notSupplied(name)) {
            inputError = true;
            firstMsg("Card name not provided");
            return Flag.BLANK;
        }
        if (!name.chars().allMatch(c -> c == ' ' || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z')) {
            inputError = true;
            firstMsg("Card name can only contain alphabets and spaces");
            return Flag.NOT_OK;
        }
        return Flag.VALID;
    }

    /** 1240-EDIT-CARDSTATUS, 1250-EDIT-EXPIRY-MON and 1260-EDIT-EXPIRY-YEAR. */
    private Flag edit(String entered, boolean valid, String message) {
        if (!notSupplied(entered) && valid) {
            return Flag.VALID;
        }
        inputError = true;
        firstMsg(message);
        return notSupplied(entered) ? Flag.BLANK : Flag.NOT_OK;
    }

    /** Equal to LOW-VALUES, SPACES or ZEROS. */
    private static boolean notSupplied(String s) {
        return Text.isBlank(s) || s.chars().allMatch(c -> c == '0');
    }

    /** VALID-MONTH and VALID-YEAR: a numeric redefinition of the entered characters. */
    private static boolean between(String entered, int low, int high) {
        int n = Zoned.lowOrderDigits(entered).intValue();
        return n >= low && n <= high;
    }

    /** 2000-DECIDE-ACTION. */
    private void decideAction() {
        if (detailsNotFetched() || ccardAid == Aid.PF12) {
            if (acctFilter == Flag.VALID && cardFilter == Flag.VALID) {
                readData();
                if (foundCards()) {
                    action(SHOW_DETAILS);
                }
            }
        } else if (action() == SHOW_DETAILS) {
            if (!inputError && !noChangesDetected()) {
                action(CHANGES_OK_NOT_CONFIRMED);
            }
        } else if (action() == CHANGES_OK_NOT_CONFIRMED && ccardAid == Aid.PF5) {
            writeProcessing();
            action(switch (wsMessage) {
                case COULD_NOT_LOCK_FOR_UPDATE -> OKAYED_LOCK_ERROR;
                case LOCKED_BUT_UPDATE_FAILED -> OKAYED_BUT_FAILED;
                case DATA_WAS_CHANGED_BEFORE_UPDATE -> SHOW_DETAILS;
                default -> OKAYED_AND_DONE;
            });
        }
    }

    private boolean foundCards() {
        return wsInfoMsg.equals(FOUND_CARDS_FOR_ACCOUNT);
    }

    /** 3000-SEND-MAP. */
    private void sendMapPara() {
        screenInit();
        setupScreenVars();
        setupInfomsg();
        setupScreenAttrs();
        sendScreen();
    }

    /** 3200-SETUP-SCREEN-VARS. */
    private void setupScreenVars() {
        if (!reenter()) {
            return;
        }
        if (!isZero(ccAcctId)) {
            map.set("ACCTSID", ccAcctId);
        }
        if (!isZero(ccCardNum)) {
            map.set("CARDSID", ccCardNum);
        }
        if (detailsNotFetched()) {
            return;
        }
        Details shown = action() == SHOW_DETAILS ? OLD : NEW;
        map.set("CRDNAME", prog.text(shown.crdname));
        map.set("CRDSTCD", prog.text(shown.crdstcd));
        map.set("EXPMON", prog.text(shown.expmon));
        map.set("EXPYEAR", prog.text(shown.expyear));
        map.set("EXPDAY", prog.text(OLD.expday));
    }

    /** 3250-SETUP-INFOMSG. */
    private void setupInfomsg() {
        if (!reenter() || detailsNotFetched()) {
            wsInfoMsg = WS_PROMPT_FOR_INPUT;
        } else {
            wsInfoMsg = switch (action()) {
                case SHOW_DETAILS -> FOUND_CARDS_FOR_ACCOUNT;
                case CHANGES_NOT_OK -> "Update card details presented above.";
                case CHANGES_OK_NOT_CONFIRMED -> "Changes validated.Press F5 to save";
                case OKAYED_AND_DONE -> "Changes committed to database";
                default -> "Changes unsuccessful. Please try again";
            };
        }
        setMessages();
    }

    /** 3300-SETUP-SCREEN-ATTRS. */
    private void setupScreenAttrs() {
        boolean keysOpen = detailsNotFetched() || changesFailed();
        boolean dataOpen = action() == SHOW_DETAILS || action() == CHANGES_NOT_OK;
        for (String field : new String[] {"ACCTSID", "CARDSID"}) {
            map.attribute(field, keysOpen ? FieldAttribute.DFHBMFSE : FieldAttribute.DFHBMPRF);
            if (lastMapset(LIT_CCLISTMAPSET)) {
                map.color(field, Color.DEFAULT);
            }
        }
        for (String field : new String[] {"CRDNAME", "CRDSTCD", "EXPMON", "EXPYEAR"}) {
            map.attribute(field, dataOpen ? FieldAttribute.DFHBMFSE : FieldAttribute.DFHBMPRF);
        }
        map.cursor(cursorField());
        markKeyField("ACCTSID", acctFilter);
        markKeyField("CARDSID", cardFilter);
        if (action() == CHANGES_NOT_OK) {
            markKeyField("CRDNAME", cardName);
            markKeyField("CRDSTCD", cardStatus);
            markKeyField("EXPMON", expiryMonth);
            markKeyField("EXPYEAR", expiryYear);
        }
        map.attribute("INFOMSG", SHOWN);
        if (action() == CHANGES_OK_NOT_CONFIRMED) {
            map.attribute("FKEYSC", SHOWN);
        }
    }

    private String cursorField() {
        if (foundCards() || noChangesDetected()) {
            return "CRDNAME";
        }
        if (wrong(acctFilter)) {
            return "ACCTSID";
        }
        if (wrong(cardFilter)) {
            return "CARDSID";
        }
        if (wrong(cardName)) {
            return "CRDNAME";
        }
        if (wrong(cardStatus)) {
            return "CRDSTCD";
        }
        if (wrong(expiryMonth)) {
            return "EXPMON";
        }
        return wrong(expiryYear) ? "EXPYEAR" : "ACCTSID";
    }

    /** 9000-READ-DATA. */
    private void readData() {
        for (Field f : OLD.all()) {
            prog.text(f, "");
        }
        prog.text(OLD.acctid, ccAcctId);
        prog.text(OLD.cardid, ccCardNum);
        getCardByAcctCard();
        if (foundCards()) {
            storeOldDetails();
        }
    }

    private void storeOldDetails() {
        upperCaseName();
        String expiry = cardRecord.text(Cvact02y.CARD_EXPIRAION_DATE);
        prog.text(OLD.cvvCd, cardRecord.text(Cvact02y.CARD_CVV_CD));
        prog.text(OLD.crdname, cardRecord.text(Cvact02y.CARD_EMBOSSED_NAME));
        prog.text(OLD.expyear, expiry.substring(0, 4));
        prog.text(OLD.expmon, expiry.substring(5, 7));
        prog.text(OLD.expday, expiry.substring(8, 10));
        prog.text(OLD.crdstcd, cardRecord.text(Cvact02y.CARD_ACTIVE_STATUS));
    }

    /** INSPECT CARD-EMBOSSED-NAME CONVERTING LIT-LOWER TO LIT-UPPER. */
    private void upperCaseName() {
        cardRecord.text(Cvact02y.CARD_EMBOSSED_NAME, Text.upperCase(cardRecord.text(Cvact02y.CARD_EMBOSSED_NAME)));
    }

    /** 9100-GETCARD-BYACCTCARD: by card number only; the account number is not compared. */
    private void getCardByAcctCard() {
        FileControl.Read read = read(CicsFile.CARDDAT, ccCardNum);
        switch (read.resp()) {
            case NORMAL -> {
                cardRecord.raw(read.record());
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

    /**
     * 9200-WRITE-PROCESSING. Two effects of the original are kept: the record takes the account
     * number entered on the screen, even when the card belongs to another account, and its card
     * verification value becomes 000 because nothing fills CCUP-NEW-CVV-CD.
     */
    private void writeProcessing() {
        FileControl.Read read = task.files().readUpdate(CicsFile.CARDDAT, ccCardNum);
        if (read.resp() != Resp.NORMAL) {
            inputError = true;
            firstMsg(COULD_NOT_LOCK_FOR_UPDATE);
            return;
        }
        cardRecord.raw(read.record());
        if (changedSinceRead()) {
            returnMsg(DATA_WAS_CHANGED_BEFORE_UPDATE);
            storeOldDetails();
            return;
        }
        Rec cardUpdateRecord = Rec.workingStorage(Cvact02y.LAYOUT);
        cardUpdateRecord.text(Cvact02y.CARD_NUM, prog.text(NEW.cardid));
        cardUpdateRecord.text(Cvact02y.CARD_ACCT_ID, Text.toUnsignedInteger(ccAcctId, 11));
        cardUpdateRecord.text(Cvact02y.CARD_CVV_CD, Text.toUnsignedInteger(prog.text(NEW.cvvCd), 3));
        cardUpdateRecord.text(Cvact02y.CARD_EMBOSSED_NAME, prog.text(NEW.crdname));
        cardUpdateRecord.text(Cvact02y.CARD_EXPIRAION_DATE,
                prog.text(NEW.expyear) + "-" + prog.text(NEW.expmon) + "-" + prog.text(NEW.expday));
        cardUpdateRecord.text(Cvact02y.CARD_ACTIVE_STATUS, prog.text(NEW.crdstcd));
        if (task.files().rewrite(CicsFile.CARDDAT, cardUpdateRecord.raw()) != Resp.NORMAL) {
            returnMsg(LOCKED_BUT_UPDATE_FAILED);
        }
    }

    /** 9300-CHECK-CHANGE-IN-REC. */
    private boolean changedSinceRead() {
        upperCaseName();
        String expiry = cardRecord.text(Cvact02y.CARD_EXPIRAION_DATE);
        return !(cardRecord.text(Cvact02y.CARD_CVV_CD).equals(prog.text(OLD.cvvCd))
                && cardRecord.text(Cvact02y.CARD_EMBOSSED_NAME).equals(prog.text(OLD.crdname))
                && expiry.substring(0, 4).equals(prog.text(OLD.expyear))
                && expiry.substring(5, 7).equals(prog.text(OLD.expmon))
                && expiry.substring(8, 10).equals(prog.text(OLD.expday))
                && cardRecord.text(Cvact02y.CARD_ACTIVE_STATUS).equals(prog.text(OLD.crdstcd)));
    }
}
