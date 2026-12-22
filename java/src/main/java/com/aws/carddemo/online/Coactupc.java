package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cobol.Numval;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.record.Usage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** COACTUPC (transaction CAUP, map COACTUP): updates an account and its customer. */
public final class Coactupc extends AccountEdits {

    /** PIC of ACUP-xxx-CURR-BAL-N and the other amounts. */
    static final Pic AMOUNT_N = Pic.of("S9(10)V99");

    /** ACUP-OLD-DETAILS or ACUP-NEW-DETAILS. All items are alphanumeric; the numeric views redefine them. */
    private static final class Details {
        final Field acctId;
        final Field custId;
        final Field ssn;
        final Field dob;
        final Field phone1;
        final Field phone2;
        final int start;
        final int end;
        /** The item behind each screen field; the amounts are apart because the screen shows them edited. */
        final Map<String, Field> items = new LinkedHashMap<>();
        final Map<String, Field> amounts = new LinkedHashMap<>();

        Details(Layout.Builder b, String prefix) {
            acctId = b.x(prefix + "-ACCT-ID", 11);
            start = acctId.offset();
            items.put("ACSTTUS", b.x(prefix + "-ACTIVE-STATUS", 1));
            amounts.put("ACURBAL", b.x(prefix + "-CURR-BAL", 12));
            amounts.put("ACRDLIM", b.x(prefix + "-CREDIT-LIMIT", 12));
            amounts.put("ACSHLIM", b.x(prefix + "-CASH-CREDIT-LIMIT", 12));
            date(b.x(prefix + "-OPEN-DATE", 8), "OPN");
            date(b.x(prefix + "-EXPIRAION-DATE", 8), "EXP");
            date(b.x(prefix + "-REISSUE-DATE", 8), "RIS");
            amounts.put("ACRCYCR", b.x(prefix + "-CURR-CYC-CREDIT", 12));
            amounts.put("ACRCYDB", b.x(prefix + "-CURR-CYC-DEBIT", 12));
            items.put("AADDGRP", b.x(prefix + "-GROUP-ID", 10));
            custId = b.x(prefix + "-CUST-ID", 9);
            items.put("ACSTNUM", custId);
            items.put("ACSFNAM", b.x(prefix + "-CUST-FIRST-NAME", 25));
            items.put("ACSMNAM", b.x(prefix + "-CUST-MIDDLE-NAME", 25));
            items.put("ACSLNAM", b.x(prefix + "-CUST-LAST-NAME", 25));
            items.put("ACSADL1", b.x(prefix + "-CUST-ADDR-LINE-1", 50));
            items.put("ACSADL2", b.x(prefix + "-CUST-ADDR-LINE-2", 50));
            items.put("ACSCITY", b.x(prefix + "-CUST-ADDR-LINE-3", 50));
            items.put("ACSSTTE", b.x(prefix + "-CUST-ADDR-STATE-CD", 2));
            items.put("ACSCTRY", b.x(prefix + "-CUST-ADDR-COUNTRY-CD", 3));
            items.put("ACSZIPC", b.x(prefix + "-CUST-ADDR-ZIP", 10));
            phone1 = b.x(prefix + "-CUST-PHONE-NUM-1", 15);
            phone(phone1, "ACSPH1");
            phone2 = b.x(prefix + "-CUST-PHONE-NUM-2", 15);
            phone(phone2, "ACSPH2");
            ssn = b.x(prefix + "-CUST-SSN", 9);
            items.put("ACTSSN1", part(ssn, "-1", 0, 3));
            items.put("ACTSSN2", part(ssn, "-2", 3, 2));
            items.put("ACTSSN3", part(ssn, "-3", 5, 4));
            items.put("ACSGOVT", b.x(prefix + "-CUST-GOVT-ISSUED-ID", 20));
            dob = b.x(prefix + "-CUST-DOB-YYYY-MM-DD", 8);
            date(dob, "DOB");
            items.put("ACSEFTC", b.x(prefix + "-CUST-EFT-ACCOUNT-ID", 10));
            items.put("ACSPFLG", b.x(prefix + "-CUST-PRI-HOLDER-IND", 1));
            Field fico = b.x(prefix + "-CUST-FICO-SCORE", 3);
            items.put("ACSTFCO", fico);
            end = fico.end();
        }

        private void date(Field f, String screen) {
            items.put(screen + "YEAR", part(f, "-YEAR", 0, 4));
            items.put(screen + "MON", part(f, "-MON", 4, 2));
            items.put(screen + "DAY", part(f, "-DAY", 6, 2));
        }

        private void phone(Field f, String screen) {
            items.put(screen + "A", part(f, "A", 1, 3));
            items.put(screen + "B", part(f, "B", 5, 3));
            items.put(screen + "C", part(f, "C", 9, 4));
        }

        private static Field part(Field f, String suffix, int offset, int length) {
            return new Field(f.name() + suffix, f.offset() + offset, length, null, Usage.DISPLAY);
        }

        Field item(String screen) {
            Field f = items.get(screen);
            return f == null ? amounts.get(screen) : f;
        }
    }

    private static final Field ACUP_CHANGE_ACTION;
    private static final Details OLD;
    private static final Details NEW;
    private static final Layout WS_THIS_PROGCOMMAREA;

    static {
        Layout.Builder b = Layout.builder("WS-THIS-PROGCOMMAREA");
        ACUP_CHANGE_ACTION = b.x("ACUP-CHANGE-ACTION", 1);
        OLD = new Details(b, "ACUP-OLD");
        NEW = new Details(b, "ACUP-NEW");
        WS_THIS_PROGCOMMAREA = b.build(1 + 2 * 436);
    }

    /** The values of ACUP-CHANGE-ACTION. */
    private static final char SHOW_DETAILS = 'S';
    private static final char CHANGES_NOT_OK = 'E';
    private static final char CHANGES_OK_NOT_CONFIRMED = 'N';
    private static final char OKAYED_AND_DONE = 'C';
    private static final char OKAYED_LOCK_ERROR = 'L';
    private static final char OKAYED_BUT_FAILED = 'F';

    private static final String NO_CHANGES_DETECTED = "No change detected with respect to values fetched.";
    private static final String COULD_NOT_LOCK_ACCT_FOR_UPDATE = "Could not lock account record for update";
    private static final String COULD_NOT_LOCK_CUST_FOR_UPDATE = "Could not lock customer record for update";
    private static final String DATA_WAS_CHANGED_BEFORE_UPDATE = "Record changed by some one else. Please review";
    private static final String LOCKED_BUT_UPDATE_FAILED = "Update of record failed";

    /** Screen fields whose comparison with the fetched value ignores case and surrounding blanks. */
    private static final String[] COMPARED_TRIMMED = {"AADDGRP", "ACSTNUM", "ACSFNAM", "ACSMNAM", "ACSLNAM", "ACSADL1", "ACSADL2",
        "ACSCITY", "ACSSTTE", "ACSCTRY", "ACSZIPC", "ACSGOVT", "ACSPFLG"};

    /** ACUP-NEW-CREDIT-LIMIT-X and the other PIC X(15) items with the amounts as entered. */
    private final Map<String, String> enteredAmounts = new HashMap<>();

    public Coactupc() {
        super("COACTUPC", "CAUP", "COACTUP", WS_THIS_PROGCOMMAREA, " Cross ref file. Resp:");
    }

    private char action() {
        return prog.text(ACUP_CHANGE_ACTION).charAt(0);
    }

    private void action(char value) {
        prog.text(ACUP_CHANGE_ACTION, String.valueOf(value));
    }

    /** ACUP-DETAILS-NOT-FETCHED. */
    private boolean detailsNotFetched() {
        return action() == ' ' || action() == 0;
    }

    private boolean changesFailed() {
        return action() == OKAYED_LOCK_ERROR || action() == OKAYED_BUT_FAILED;
    }

    private String entered(String screen) {
        return prog.text(NEW.item(screen));
    }

    private String fetched(String screen) {
        return prog.text(OLD.item(screen));
    }

    private void initializeDetails(Details d) {
        prog.text(new Field("ACUP-DETAILS", d.start, d.end - d.start, null, Usage.DISPLAY), "");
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
        if (ccardAid == Aid.PF3) {
            task.files().syncpoint();
            throw exitToCaller();
        }
        if (!reenter() && (detailsNotFetched() || from(LIT_MENUPGM))) {
            prog.initialize();
            askForSearchKeys();
        } else if (action() == OKAYED_AND_DONE || changesFailed()) {
            prog.initialize();
            commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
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

    /** 1100-RECEIVE-MAP. */
    private void receiveMapPara() {
        receiveMap();
        initializeDetails(NEW);
        ccAcctId = received("ACCTSID");
        prog.text(NEW.acctId, ccAcctId);
        if (detailsNotFetched()) {
            return;
        }
        NEW.items.forEach((screen, item) -> prog.text(item, notEntered(screen) ? Text.lowValues(item.length()) : map.get(screen)));
        NEW.amounts.forEach((screen, item) -> {
            String x = notEntered(screen) ? Text.lowValues(15) : map.get(screen);
            enteredAmounts.put(screen, x);
            if (!notEntered(screen) && Numval.testNumvalC(x) == 0) {
                prog.text(item, Zoned.encode(amountOf(x), AMOUNT_N));
            }
        });
    }

    /**
     * COMPUTE ACUP-NEW-xxx-N = FUNCTION NUMVAL-C(...). NUMVAL-C returns a floating-point value
     * and a store from floating point is always rounded (Language Reference, ROUNDED phrase),
     * unlike every other COMPUTE without ROUNDED. The high-order digits are lost after that.
     */
    static BigDecimal amountOf(String entered) {
        return AMOUNT_N.store(Numval.numvalC(entered).setScale(2, RoundingMode.HALF_UP));
    }

    private boolean notEntered(String screen) {
        String value = map.get(screen);
        return Text.isSpaces(value) || value.stripTrailing().equals("*");
    }

    /** 1200-EDIT-MAP-INPUTS. */
    private void editMapInputs() {
        if (detailsNotFetched()) {
            editAccount();
            if (acctFilter == Flag.BLANK) {
                returnMsg(NO_INPUT_RECEIVED);
            }
            return;
        }
        foundAcct = true;
        foundCust = true;
        acctFilter = Flag.VALID;
        boolean noChanges = noChangesFound();
        if (noChanges) {
            returnMsg(NO_CHANGES_DETECTED);
        }
        if (noChanges || action() == CHANGES_OK_NOT_CONFIRMED) {
            allFlagsValid();
            return;
        }
        action(CHANGES_NOT_OK);
        editNewDetails();
        if (!inputError) {
            action(CHANGES_OK_NOT_CONFIRMED);
        }
    }

    /** MOVE LOW-VALUES TO WS-NON-KEY-FLAGS. */
    private void allFlagsValid() {
        NEW.items.keySet().forEach(screen -> flags.put(screen, Flag.VALID));
        NEW.amounts.keySet().forEach(screen -> flags.put(screen, Flag.VALID));
    }

    private void editNewDetails() {
        flags.put("ACSTTUS", editYesNo(entered("ACSTTUS"), "Account Status"));
        editDate("OPN", "Open Date");
        editAmount("ACRDLIM", "Credit Limit");
        editDate("EXP", "Expiry Date");
        editAmount("ACSHLIM", "Cash Credit Limit");
        editDate("RIS", "Reissue Date");
        editAmount("ACURBAL", "Current Balance");
        // WS-EDIT-VARIABLE-NAME is PIC X(25), which cuts the t of Limit.
        editAmount("ACRCYCR", "Current Cycle Credit Limi");
        editAmount("ACRCYDB", "Current Cycle Debit Limit");
        editUsSsn(entered("ACTSSN1"), entered("ACTSSN2"), entered("ACTSSN3"));
        String dateOfBirth = editDate("DOB", "Date of Birth");
        if (dateOfBirth != null) {
            editDateOfBirth(dateOfBirth, "Date of Birth", "DOB");
        }
        flags.put("ACSTFCO", editFicoScore(entered("ACSTFCO"), "FICO Score"));
        flags.put("ACSFNAM", editAlphaReqd(entered("ACSFNAM"), "First Name"));
        flags.put("ACSMNAM", editAlphaOpt(entered("ACSMNAM"), "Middle Name"));
        flags.put("ACSLNAM", editAlphaReqd(entered("ACSLNAM"), "Last Name"));
        flags.put("ACSADL1", editMandatory(entered("ACSADL1"), "Address Line 1"));
        flags.put("ACSSTTE", editUsStateCd(entered("ACSSTTE"), "State"));
        flags.put("ACSZIPC", editNumReqd(entered("ACSZIPC").substring(0, 5), "Zip"));
        flags.put("ACSCITY", editAlphaReqd(entered("ACSCITY"), "City"));
        flags.put("ACSCTRY", editAlphaReqd(entered("ACSCTRY"), "Country"));
        editUsPhoneNum(entered("ACSPH1A"), entered("ACSPH1B"), entered("ACSPH1C"), "Phone Number 1", "ACSPH1");
        editUsPhoneNum(entered("ACSPH2A"), entered("ACSPH2B"), entered("ACSPH2C"), "Phone Number 2", "ACSPH2");
        flags.put("ACSEFTC", editNumReqd(entered("ACSEFTC"), "EFT Account Id"));
        flags.put("ACSPFLG", editYesNo(entered("ACSPFLG"), "Primary Card Holder"));
        if (flags.get("ACSSTTE") == Flag.VALID && flags.get("ACSZIPC") == Flag.VALID) {
            editUsStateZipCd(entered("ACSSTTE"), entered("ACSZIPC"));
        }
    }

    private String editDate(String screen, String name) {
        return editDateCcyymmdd(entered(screen + "YEAR"), entered(screen + "MON"), entered(screen + "DAY"), name, screen);
    }

    private void editAmount(String screen, String name) {
        flags.put(screen, editSigned9v2(enteredAmounts.get(screen), name));
    }

    /**
     * 1205-COMPARE-OLD-NEW. An empty screen field is LOW-VALUES here and the fetched one is
     * blank, so a record with an empty middle name, second address line or group always counts
     * as changed.
     */
    private boolean noChangesFound() {
        if (!prog.text(NEW.acctId).equals(prog.text(OLD.acctId))) {
            return false;
        }
        Map<String, Field> exact = new HashMap<>(NEW.items);
        exact.putAll(NEW.amounts);
        exact.remove("ACSTTUS");
        for (String screen : COMPARED_TRIMMED) {
            exact.remove(screen);
            if (!sameIgnoringCaseAndBlanks(entered(screen), fetched(screen))) {
                return false;
            }
        }
        return Text.upperCase(entered("ACSTTUS")).equals(Text.upperCase(fetched("ACSTTUS")))
                && exact.keySet().stream().allMatch(screen -> entered(screen).equals(fetched(screen)));
    }

    /** UPPER-CASE(TRIM(a)) = UPPER-CASE(TRIM(b)); TRIM removes blanks but not LOW-VALUES. */
    private static boolean sameIgnoringCaseAndBlanks(String a, String b) {
        return Text.upperCase(trim(a)).equals(Text.upperCase(trim(b)));
    }

    private static String trim(String s) {
        int from = 0;
        int to = s.length();
        while (from < to && s.charAt(from) == ' ') {
            from++;
        }
        while (to > from && s.charAt(to - 1) == ' ') {
            to--;
        }
        return s.substring(from, to);
    }

    /** 1210-EDIT-ACCOUNT. */
    private void editAccount() {
        if (Text.isBlank(ccAcctId)) {
            inputError = true;
            acctFilter = Flag.BLANK;
            commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
        } else if (!Text.isNumeric(ccAcctId) || isZero(ccAcctId)) {
            inputError = true;
            acctFilter = Flag.NOT_OK;
            firstMsg("Account Number if supplied must be a 11 digit Non-Zero Number");
            commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
        } else {
            commarea.text(Cocom01y.CDEMO_ACCT_ID, ccAcctId);
            acctFilter = Flag.VALID;
        }
    }

    /** 2000-DECIDE-ACTION. */
    private void decideAction() {
        if (detailsNotFetched() || ccardAid == Aid.PF12) {
            if (acctFilter == Flag.VALID) {
                wsMessage = "";
                readAcct();
                if (foundCust) {
                    action(SHOW_DETAILS);
                }
            }
        } else if (action() == CHANGES_OK_NOT_CONFIRMED && ccardAid == Aid.PF5) {
            writeProcessing();
            // A customer record that cannot be locked is not checked, so the screen reports success.
            action(switch (wsMessage) {
                case COULD_NOT_LOCK_ACCT_FOR_UPDATE -> OKAYED_LOCK_ERROR;
                case LOCKED_BUT_UPDATE_FAILED -> OKAYED_BUT_FAILED;
                case DATA_WAS_CHANGED_BEFORE_UPDATE -> SHOW_DETAILS;
                default -> OKAYED_AND_DONE;
            });
        }
    }

    /** 3000-SEND-MAP. */
    private void sendMapPara() {
        screenInit();
        if (reenter()) {
            setupScreenVars();
        }
        setupInfomsg();
        setupScreenAttrs();
        sendScreen();
    }

    /** 3200-SETUP-SCREEN-VARS. */
    private void setupScreenVars() {
        if (!isZero(ccAcctId) || acctFilter != Flag.VALID) {
            map.set("ACCTSID", ccAcctId);
        }
        if (detailsNotFetched() || isZero(ccAcctId)) {
            return;
        }
        if (action() == SHOW_DETAILS) {
            showOriginalValues();
        } else {
            showUpdatedValues();
        }
    }

    /** 3202-SHOW-ORIGINAL-VALUES. */
    private void showOriginalValues() {
        allFlagsValid();
        if (foundAcct || foundCust) {
            OLD.items.forEach((screen, item) -> map.set(screen, prog.text(item)));
            OLD.amounts.forEach((screen, item) -> map.set(screen, AMOUNT.format(amount(item))));
        }
    }

    /** 3203-SHOW-UPDATED-VALUES. */
    private void showUpdatedValues() {
        NEW.items.forEach((screen, item) -> map.set(screen, prog.text(item)));
        NEW.amounts.forEach((screen, item) ->
                map.set(screen, flags.get(screen) == Flag.VALID ? AMOUNT.format(amount(item)) : enteredAmounts.get(screen)));
    }

    /** The -N redefinition of an amount. */
    private BigDecimal amount(Field item) {
        return Zoned.decode(prog.text(item), AMOUNT_N);
    }

    /** 3250-SETUP-INFOMSG. */
    private void setupInfomsg() {
        if (!reenter() || detailsNotFetched()) {
            wsInfoMsg = "Enter or update id of account to update";
        } else {
            wsInfoMsg = switch (action()) {
                case SHOW_DETAILS, CHANGES_NOT_OK -> "Update account details presented above.";
                case CHANGES_OK_NOT_CONFIRMED -> "Changes validated.Press F5 to save";
                case OKAYED_AND_DONE -> "Changes committed to database";
                default -> "Changes unsuccessful. Please try again";
            };
        }
        setMessages();
    }

    /** 3300-SETUP-SCREEN-ATTRS and 3390-SETUP-INFOMSG-ATTRS. */
    private void setupScreenAttrs() {
        boolean dataOpen = action() == SHOW_DETAILS || action() == CHANGES_NOT_OK;
        boolean keyOpen = detailsNotFetched() || changesFailed();
        for (Map<String, Field> fields : List.of(NEW.items, NEW.amounts)) {
            for (String screen : fields.keySet()) {
                boolean open = dataOpen && !screen.equals("ACSTNUM") && !screen.equals("ACSCTRY");
                map.attribute(screen, open ? FieldAttribute.DFHBMFSE : FieldAttribute.DFHBMPRF);
            }
        }
        map.attribute("ACCTSID", keyOpen ? FieldAttribute.DFHBMFSE : FieldAttribute.DFHBMPRF);
        map.cursor(cursorField());

        if (lastMapset(LIT_CCLISTMAPSET)) {
            map.color("ACCTSID", Color.DEFAULT);
        }
        markField("ACCTSID", acctFilter);
        if (!detailsNotFetched() && !wrong(acctFilter)) {
            flags.forEach(this::markField);
        }

        map.attribute("INFOMSG", SHOWN);
        if (action() == CHANGES_NOT_OK || action() == CHANGES_OK_NOT_CONFIRMED || changesFailed()) {
            map.attribute("FKEY12", SHOWN);
        }
        if (action() == CHANGES_OK_NOT_CONFIRMED) {
            map.attribute("FKEY05", SHOWN);
        }
    }

    private String cursorField() {
        if (wsMessage.equals(NO_CHANGES_DETECTED)) {
            return "ACSTTUS";
        }
        if (wrong(acctFilter)) {
            return "ACCTSID";
        }
        return flags.entrySet().stream().filter(e -> wrong(e.getValue())).map(Map.Entry::getKey).findFirst().orElse("ACCTSID");
    }

    /** CSSETATY, and the same rule for the account number. */
    private void markField(String field, Flag flag) {
        if (flag == Flag.NOT_OK && (reenter() || field.equals("ACCTSID")) || flag == Flag.BLANK && reenter()) {
            map.color(field, Color.RED);
            if (flag == Flag.BLANK) {
                map.set(field, "*");
            }
        }
    }

    /** 9000-READ-ACCT. */
    private void readAcct() {
        initializeDetails(OLD);
        prog.text(OLD.acctId, ccAcctId);
        if (readAccount(ccAcctId)) {
            storeFetchedData();
        }
    }

    /** 9500-STORE-FETCHED-DATA. */
    private void storeFetchedData() {
        commarea.text(Cocom01y.CDEMO_ACCT_ID, accountRecord.text(Cvact01y.ACCT_ID));
        commarea.text(Cocom01y.CDEMO_CUST_ID, customerRecord.text(Cvcus01y.CUST_ID));
        commarea.text(Cocom01y.CDEMO_CUST_FNAME, customerRecord.text(Cvcus01y.CUST_FIRST_NAME));
        commarea.text(Cocom01y.CDEMO_CUST_MNAME, customerRecord.text(Cvcus01y.CUST_MIDDLE_NAME));
        commarea.text(Cocom01y.CDEMO_CUST_LNAME, customerRecord.text(Cvcus01y.CUST_LAST_NAME));
        commarea.text(Cocom01y.CDEMO_ACCT_STATUS, accountRecord.text(Cvact01y.ACCT_ACTIVE_STATUS));
        commarea.text(Cocom01y.CDEMO_CARD_NUM, cardXrefRecord.text(Cvact03y.XREF_CARD_NUM));

        initializeDetails(OLD);
        prog.text(OLD.acctId, accountRecord.text(Cvact01y.ACCT_ID));
        prog.text(OLD.item("ACSTTUS"), accountRecord.text(Cvact01y.ACCT_ACTIVE_STATUS));
        storeAmount("ACURBAL", Cvact01y.ACCT_CURR_BAL);
        storeAmount("ACRDLIM", Cvact01y.ACCT_CREDIT_LIMIT);
        storeAmount("ACSHLIM", Cvact01y.ACCT_CASH_CREDIT_LIMIT);
        storeAmount("ACRCYCR", Cvact01y.ACCT_CURR_CYC_CREDIT);
        storeAmount("ACRCYDB", Cvact01y.ACCT_CURR_CYC_DEBIT);
        storeDate("OPN", accountRecord.text(Cvact01y.ACCT_OPEN_DATE));
        storeDate("EXP", accountRecord.text(Cvact01y.ACCT_EXPIRAION_DATE));
        storeDate("RIS", accountRecord.text(Cvact01y.ACCT_REISSUE_DATE));
        prog.text(OLD.item("AADDGRP"), accountRecord.text(Cvact01y.ACCT_GROUP_ID));

        prog.text(OLD.custId, customerRecord.text(Cvcus01y.CUST_ID));
        prog.text(OLD.ssn, customerRecord.text(Cvcus01y.CUST_SSN));
        storeDate("DOB", customerRecord.text(Cvcus01y.CUST_DOB_YYYY_MM_DD));
        prog.text(OLD.item("ACSTFCO"), customerRecord.text(Cvcus01y.CUST_FICO_CREDIT_SCORE));
        prog.text(OLD.item("ACSFNAM"), customerRecord.text(Cvcus01y.CUST_FIRST_NAME));
        prog.text(OLD.item("ACSMNAM"), customerRecord.text(Cvcus01y.CUST_MIDDLE_NAME));
        prog.text(OLD.item("ACSLNAM"), customerRecord.text(Cvcus01y.CUST_LAST_NAME));
        prog.text(OLD.item("ACSADL1"), customerRecord.text(Cvcus01y.CUST_ADDR_LINE_1));
        prog.text(OLD.item("ACSADL2"), customerRecord.text(Cvcus01y.CUST_ADDR_LINE_2));
        prog.text(OLD.item("ACSCITY"), customerRecord.text(Cvcus01y.CUST_ADDR_LINE_3));
        prog.text(OLD.item("ACSSTTE"), customerRecord.text(Cvcus01y.CUST_ADDR_STATE_CD));
        prog.text(OLD.item("ACSCTRY"), customerRecord.text(Cvcus01y.CUST_ADDR_COUNTRY_CD));
        prog.text(OLD.item("ACSZIPC"), customerRecord.text(Cvcus01y.CUST_ADDR_ZIP));
        prog.text(OLD.phone1, customerRecord.text(Cvcus01y.CUST_PHONE_NUM_1));
        prog.text(OLD.phone2, customerRecord.text(Cvcus01y.CUST_PHONE_NUM_2));
        prog.text(OLD.item("ACSGOVT"), customerRecord.text(Cvcus01y.CUST_GOVT_ISSUED_ID));
        prog.text(OLD.item("ACSEFTC"), customerRecord.text(Cvcus01y.CUST_EFT_ACCOUNT_ID));
        prog.text(OLD.item("ACSPFLG"), customerRecord.text(Cvcus01y.CUST_PRI_CARD_HOLDER_IND));
    }

    private void storeAmount(String screen, Field item) {
        prog.text(OLD.item(screen), Zoned.encode(accountRecord.num(item), AMOUNT_N));
    }

    private void storeDate(String screen, String date) {
        prog.text(OLD.item(screen + "YEAR"), date.substring(0, 4));
        prog.text(OLD.item(screen + "MON"), date.substring(5, 7));
        prog.text(OLD.item(screen + "DAY"), date.substring(8, 10));
    }

    /** 9600-WRITE-PROCESSING. */
    private void writeProcessing() {
        FileControl.Read acct = task.files().readUpdate(CicsFile.ACCTDAT, ccAcctId);
        if (acct.resp() != Resp.NORMAL) {
            inputError = true;
            firstMsg(COULD_NOT_LOCK_ACCT_FOR_UPDATE);
            return;
        }
        accountRecord.raw(acct.record());
        FileControl.Read cust = task.files().readUpdate(CicsFile.CUSTDAT, commarea.text(Cocom01y.CDEMO_CUST_ID));
        if (cust.resp() != Resp.NORMAL) {
            inputError = true;
            firstMsg(COULD_NOT_LOCK_CUST_FOR_UPDATE);
            return;
        }
        customerRecord.raw(cust.record());
        if (changedSinceRead()) {
            returnMsg(DATA_WAS_CHANGED_BEFORE_UPDATE);
            return;
        }
        if (task.files().rewrite(CicsFile.ACCTDAT, acctUpdateRecord().raw()) != Resp.NORMAL) {
            returnMsg(LOCKED_BUT_UPDATE_FAILED);
        } else if (task.files().rewrite(CicsFile.CUSTDAT, custUpdateRecord().raw()) != Resp.NORMAL) {
            returnMsg(LOCKED_BUT_UPDATE_FAILED);
            task.files().rollback();
        }
    }

    /**
     * ACCT-UPDATE-RECORD. It has no ZIP item, so the group is written at the position of
     * ACCT-ADDR-ZIP, and the position of ACCT-GROUP-ID becomes blank.
     */
    private Rec acctUpdateRecord() {
        Rec r = Rec.workingStorage(Cvact01y.LAYOUT);
        r.text(Cvact01y.ACCT_ID, prog.text(NEW.acctId));
        r.text(Cvact01y.ACCT_ACTIVE_STATUS, entered("ACSTTUS"));
        r.num(Cvact01y.ACCT_CURR_BAL, amount(NEW.item("ACURBAL")));
        r.num(Cvact01y.ACCT_CREDIT_LIMIT, amount(NEW.item("ACRDLIM")));
        r.num(Cvact01y.ACCT_CASH_CREDIT_LIMIT, amount(NEW.item("ACSHLIM")));
        r.num(Cvact01y.ACCT_CURR_CYC_CREDIT, amount(NEW.item("ACRCYCR")));
        r.num(Cvact01y.ACCT_CURR_CYC_DEBIT, amount(NEW.item("ACRCYDB")));
        r.text(Cvact01y.ACCT_OPEN_DATE, enteredDate("OPN"));
        r.text(Cvact01y.ACCT_EXPIRAION_DATE, enteredDate("EXP"));
        r.text(Cvact01y.ACCT_REISSUE_DATE, enteredDate("RIS"));
        r.text(Cvact01y.ACCT_ADDR_ZIP, entered("AADDGRP"));
        return r;
    }

    /** CUST-UPDATE-RECORD. Fields left empty on the screen are stored as LOW-VALUES. */
    private Rec custUpdateRecord() {
        Rec r = Rec.workingStorage(Cvcus01y.LAYOUT);
        r.text(Cvcus01y.CUST_ID, prog.text(NEW.custId));
        r.text(Cvcus01y.CUST_FIRST_NAME, entered("ACSFNAM"));
        r.text(Cvcus01y.CUST_MIDDLE_NAME, entered("ACSMNAM"));
        r.text(Cvcus01y.CUST_LAST_NAME, entered("ACSLNAM"));
        r.text(Cvcus01y.CUST_ADDR_LINE_1, entered("ACSADL1"));
        r.text(Cvcus01y.CUST_ADDR_LINE_2, entered("ACSADL2"));
        r.text(Cvcus01y.CUST_ADDR_LINE_3, entered("ACSCITY"));
        r.text(Cvcus01y.CUST_ADDR_STATE_CD, entered("ACSSTTE"));
        r.text(Cvcus01y.CUST_ADDR_COUNTRY_CD, entered("ACSCTRY"));
        r.text(Cvcus01y.CUST_ADDR_ZIP, entered("ACSZIPC"));
        r.text(Cvcus01y.CUST_PHONE_NUM_1, enteredPhone("ACSPH1"));
        r.text(Cvcus01y.CUST_PHONE_NUM_2, enteredPhone("ACSPH2"));
        r.text(Cvcus01y.CUST_SSN, prog.text(NEW.ssn));
        r.text(Cvcus01y.CUST_GOVT_ISSUED_ID, entered("ACSGOVT"));
        r.text(Cvcus01y.CUST_DOB_YYYY_MM_DD, enteredDate("DOB"));
        r.text(Cvcus01y.CUST_EFT_ACCOUNT_ID, entered("ACSEFTC"));
        r.text(Cvcus01y.CUST_PRI_CARD_HOLDER_IND, entered("ACSPFLG"));
        r.text(Cvcus01y.CUST_FICO_CREDIT_SCORE, entered("ACSTFCO"));
        return r;
    }

    private String enteredDate(String screen) {
        return entered(screen + "YEAR") + "-" + entered(screen + "MON") + "-" + entered(screen + "DAY");
    }

    private String enteredPhone(String screen) {
        return "(" + entered(screen + "A") + ")" + entered(screen + "B") + "-" + entered(screen + "C");
    }

    /** 9700-CHECK-CHANGE-IN-REC. ACUP-OLD-DETAILS is not refreshed, so saving again fails until PF12 reads the record. */
    private boolean changedSinceRead() {
        return !(same(accountRecord, Cvact01y.ACCT_ACTIVE_STATUS, "ACSTTUS")
                && sameAmount(Cvact01y.ACCT_CURR_BAL, "ACURBAL")
                && sameAmount(Cvact01y.ACCT_CREDIT_LIMIT, "ACRDLIM")
                && sameAmount(Cvact01y.ACCT_CASH_CREDIT_LIMIT, "ACSHLIM")
                && sameAmount(Cvact01y.ACCT_CURR_CYC_CREDIT, "ACRCYCR")
                && sameAmount(Cvact01y.ACCT_CURR_CYC_DEBIT, "ACRCYDB")
                && sameDate(accountRecord.text(Cvact01y.ACCT_OPEN_DATE), "OPN")
                && sameDate(accountRecord.text(Cvact01y.ACCT_EXPIRAION_DATE), "EXP")
                && sameDate(accountRecord.text(Cvact01y.ACCT_REISSUE_DATE), "RIS")
                && sameIgnoringCase(accountRecord, Cvact01y.ACCT_GROUP_ID, "AADDGRP")
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_FIRST_NAME, "ACSFNAM")
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_MIDDLE_NAME, "ACSMNAM")
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_LAST_NAME, "ACSLNAM")
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_ADDR_LINE_1, "ACSADL1")
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_ADDR_LINE_2, "ACSADL2")
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_ADDR_LINE_3, "ACSCITY")
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_ADDR_STATE_CD, "ACSSTTE")
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_ADDR_COUNTRY_CD, "ACSCTRY")
                && same(customerRecord, Cvcus01y.CUST_ADDR_ZIP, "ACSZIPC")
                && customerRecord.text(Cvcus01y.CUST_PHONE_NUM_1).equals(prog.text(OLD.phone1))
                && customerRecord.text(Cvcus01y.CUST_PHONE_NUM_2).equals(prog.text(OLD.phone2))
                && customerRecord.text(Cvcus01y.CUST_SSN).equals(prog.text(OLD.ssn))
                && sameIgnoringCase(customerRecord, Cvcus01y.CUST_GOVT_ISSUED_ID, "ACSGOVT")
                && sameDate(customerRecord.text(Cvcus01y.CUST_DOB_YYYY_MM_DD), "DOB")
                && same(customerRecord, Cvcus01y.CUST_EFT_ACCOUNT_ID, "ACSEFTC")
                && same(customerRecord, Cvcus01y.CUST_PRI_CARD_HOLDER_IND, "ACSPFLG")
                && same(customerRecord, Cvcus01y.CUST_FICO_CREDIT_SCORE, "ACSTFCO"));
    }

    private boolean same(Rec current, Field item, String screen) {
        return current.text(item).equals(fetched(screen));
    }

    private boolean sameIgnoringCase(Rec current, Field item, String screen) {
        return Text.upperCase(current.text(item)).equals(Text.upperCase(fetched(screen)));
    }

    private boolean sameAmount(Field item, String screen) {
        return accountRecord.num(item).compareTo(amount(OLD.item(screen))) == 0;
    }

    private boolean sameDate(String current, String screen) {
        return (current.substring(0, 4) + current.substring(5, 7) + current.substring(8, 10))
                .equals(fetched(screen + "YEAR") + fetched(screen + "MON") + fetched(screen + "DAY"));
    }
}
