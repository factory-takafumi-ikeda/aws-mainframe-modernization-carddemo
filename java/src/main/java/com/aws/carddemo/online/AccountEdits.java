package com.aws.carddemo.online;

import com.aws.carddemo.cobol.Numval;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cslkpcdy;
import com.aws.carddemo.record.Layout;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The field edits of COACTUPC: paragraphs 1215 to 1280 and the date edits of CSUTLDPY. Each
 * one gets the text it checks and WS-EDIT-VARIABLE-NAME, reports the first error of the task
 * in WS-RETURN-MSG and returns the flag of the field.
 */
abstract class AccountEdits extends AccountSupport {

    /** WS-NON-KEY-FLAGS by screen field, in the order of the edits, which is also the order of the cursor checks. */
    final Map<String, Flag> flags = new LinkedHashMap<>();

    AccountEdits(String program, String transid, String mapset, Layout progCommarea, String crossRefText) {
        super(program, transid, mapset, progCommarea, crossRefText);
    }

    static boolean wrong(Flag flag) {
        return flag == Flag.NOT_OK || flag == Flag.BLANK;
    }

    private Flag fail(Flag flag, String message) {
        inputError = true;
        firstMsg(message);
        return flag;
    }

    /** 1215-EDIT-MANDATORY. */
    final Flag editMandatory(String value, String name) {
        return Text.isBlank(value) ? fail(Flag.BLANK, name + " must be supplied.") : Flag.VALID;
    }

    /** 1220-EDIT-YESNO. */
    final Flag editYesNo(String value, String name) {
        if (Text.isBlank(value) || value.equals("0")) {
            return fail(Flag.BLANK, name + " must be supplied.");
        }
        return value.equals("Y") || value.equals("N") ? Flag.VALID : fail(Flag.NOT_OK, name + " must be Y or N.");
    }

    /** 1225-EDIT-ALPHA-REQD. */
    final Flag editAlphaReqd(String value, String name) {
        return Text.isBlank(value) ? fail(Flag.BLANK, name + " must be supplied.") : editAlphaOpt(value, name);
    }

    /** 1235-EDIT-ALPHA-OPT. */
    final Flag editAlphaOpt(String value, String name) {
        boolean alphabetic = value.chars().allMatch(c -> c == ' ' || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z');
        return Text.isBlank(value) || alphabetic ? Flag.VALID : fail(Flag.NOT_OK, name + " can have alphabets only.");
    }

    /** 1245-EDIT-NUM-REQD. */
    final Flag editNumReqd(String value, String name) {
        if (Text.isBlank(value)) {
            return fail(Flag.BLANK, name + " must be supplied.");
        }
        if (!Text.isNumeric(value)) {
            return fail(Flag.NOT_OK, name + " must be all numeric.");
        }
        return isZero(value) ? fail(Flag.NOT_OK, name + " must not be zero.") : Flag.VALID;
    }

    /** 1250-EDIT-SIGNED-9V2. */
    final Flag editSigned9v2(String value, String name) {
        if (Text.isBlank(value)) {
            return fail(Flag.BLANK, name + " must be supplied.");
        }
        return Numval.testNumvalC(value) == 0 ? Flag.VALID : fail(Flag.NOT_OK, name + " is not valid");
    }

    /** 1260-EDIT-US-PHONE-NUM; the flags go to the screen fields {@code screen}A, B and C. */
    final void editUsPhoneNum(String a, String b, String c, String name, String screen) {
        Flag flagA;
        Flag flagB;
        Flag flagC;
        if (Text.isBlank(a) && Text.isBlank(b) && (Text.isSpaces(a) || Text.isLowValues(c))) {
            flagA = Flag.VALID;
            flagB = Flag.VALID;
            flagC = Flag.VALID;
        } else {
            flagA = editPhonePart(a, name + ": Area code");
            if (flagA == Flag.VALID && !Cslkpcdy.validGeneralPurpCode(a)) {
                flagA = fail(Flag.NOT_OK, name + ": Not valid North America general purpose area code");
            }
            flagB = editPhonePart(b, name + ": Prefix code");
            flagC = editPhonePart(c, name + ": Line number code");
        }
        flags.put(screen + "A", flagA);
        flags.put(screen + "B", flagB);
        flags.put(screen + "C", flagC);
    }

    private Flag editPhonePart(String value, String name) {
        if (Text.isBlank(value)) {
            return fail(Flag.BLANK, name + " must be supplied.");
        }
        if (!Text.isNumeric(value)) {
            return fail(Flag.NOT_OK, name + " must be A " + value.length() + " digit number.");
        }
        return isZero(value) ? fail(Flag.NOT_OK, name + " cannot be zero") : Flag.VALID;
    }

    /** 1265-EDIT-US-SSN. */
    final void editUsSsn(String part1, String part2, String part3) {
        Flag flag1 = editNumReqd(part1, "SSN: First 3 chars");
        if (flag1 == Flag.VALID && (part1.equals("666") || part1.charAt(0) == '9')) {
            flag1 = fail(Flag.NOT_OK, "SSN: First 3 chars: should not be 000, 666, or between 900 and 999");
        }
        flags.put("ACTSSN1", flag1);
        flags.put("ACTSSN2", editNumReqd(part2, "SSN 4th & 5th chars"));
        flags.put("ACTSSN3", editNumReqd(part3, "SSN Last 4 chars"));
    }

    /** 1270-EDIT-US-STATE-CD after the alphabetic check. */
    final Flag editUsStateCd(String value, String name) {
        Flag flag = editAlphaReqd(value, name);
        return flag == Flag.VALID && !Cslkpcdy.validUsStateCode(value) ? fail(Flag.NOT_OK, name + ": is not a valid state code") : flag;
    }

    /** 1275-EDIT-FICO-SCORE after the numeric check. */
    final Flag editFicoScore(String value, String name) {
        Flag flag = editNumReqd(value, name);
        if (flag != Flag.VALID) {
            return flag;
        }
        int score = Integer.parseInt(value);
        return score >= 300 && score <= 850 ? Flag.VALID : fail(Flag.NOT_OK, name + ": should be between 300 and 850");
    }

    /** 1280-EDIT-US-STATE-ZIP-CD. */
    final void editUsStateZipCd(String state, String zip) {
        if (!Cslkpcdy.validUsStateZipCd2Combo(state + zip.substring(0, 2))) {
            flags.put("ACSSTTE", fail(Flag.NOT_OK, "Invalid zip code for state"));
            flags.put("ACSZIPC", Flag.NOT_OK);
        }
    }

    /**
     * EDIT-DATE-CCYYMMDD of CSUTLDPY; the flags go to the screen fields {@code screen}YEAR, MON
     * and DAY.
     *
     * @return the date in the form YYYYMMDD when all three parts are valid, otherwise null
     */
    final String editDateCcyymmdd(String ccyy, String mm, String dd, String name, String screen) {
        Flag year = editYearCcyy(ccyy, name);
        // The edits turn "5 " and " 5" into 05 in their own work area only, not in the entered value.
        String month = mm;
        String day = dd;
        Flag monthFlag;
        if (Text.isBlank(mm)) {
            monthFlag = fail(Flag.BLANK, name + " : Month must be supplied.");
        } else if (!between(mm, 1, 12) || Numval.testNumval(mm) != 0) {
            monthFlag = fail(Flag.NOT_OK, name + ": Month must be a number between 1 and 12.");
        } else {
            month = twoDigits(mm);
            monthFlag = Flag.VALID;
        }
        Flag dayFlag;
        if (Text.isBlank(dd)) {
            dayFlag = fail(Flag.BLANK, name + " : Day must be supplied.");
        } else if (Numval.testNumval(dd) != 0) {
            dayFlag = fail(Flag.NOT_OK, name + ":day must be a number between 1 and 31.");
        } else {
            day = twoDigits(dd);
            dayFlag = between(day, 1, 31) ? Flag.VALID : fail(Flag.NOT_OK, name + ":day must be a number between 1 and 31.");
        }

        int m = Zoned.lowOrderDigits(month).intValue();
        int d = Zoned.lowOrderDigits(day).intValue();
        boolean valid = false;
        if (d == 31 && !(m == 1 || m == 3 || m == 5 || m == 7 || m == 8 || m == 10 || m == 12)) {
            monthFlag = dayFlag = fail(Flag.NOT_OK, name + ":Cannot have 31 days in this month.");
        } else if (m == 2 && d == 30) {
            monthFlag = dayFlag = fail(Flag.NOT_OK, name + ":Cannot have 30 days in this month.");
        } else if (m == 2 && d == 29 && !leapYear(ccyy)) {
            year = monthFlag = dayFlag = fail(Flag.NOT_OK, name + ":Not a leap year.Cannot have 29 days in this month.");
        } else if (year == Flag.VALID && monthFlag == Flag.VALID && dayFlag == Flag.VALID) {
            valid = true;
            editDateLe(ccyy + month + day, name);
        }
        flags.put(screen + "YEAR", year);
        flags.put(screen + "MON", monthFlag);
        flags.put(screen + "DAY", dayFlag);
        return valid ? ccyy + month + day : null;
    }

    /** EDIT-YEAR-CCYY. */
    private Flag editYearCcyy(String ccyy, String name) {
        if (Text.isBlank(ccyy)) {
            return fail(Flag.BLANK, name + " : Year must be supplied.");
        }
        if (!Text.isNumeric(ccyy)) {
            return fail(Flag.NOT_OK, name + " must be 4 digit number.");
        }
        return ccyy.startsWith("19") || ccyy.startsWith("20") ? Flag.VALID : fail(Flag.NOT_OK, name + " : Century is not valid.");
    }

    /** The February 29 check of EDIT-DAY-MONTH-YEAR. */
    private static boolean leapYear(String ccyy) {
        int divisor = isZero(ccyy.substring(2)) ? 400 : 4;
        return Zoned.lowOrderDigits(ccyy).intValue() % divisor == 0;
    }

    /** EDIT-DATE-LE. A failure is an input error, but the three flags are set to valid afterwards. */
    private void editDateLe(String ccyymmdd, String name) {
        Csutldtc.Result result = Csutldtc.call(ccyymmdd, "YYYYMMDD");
        if (!result.valid()) {
            fail(Flag.NOT_OK, name + " validation error Sev code: " + result.severity() + " Message code: " + result.messageNumber());
        }
    }

    /** EDIT-DATE-OF-BIRTH: today is not accepted either. */
    final void editDateOfBirth(String ccyymmdd, String name, String screen) {
        if (task.clock().currentDate().substring(0, 8).compareTo(ccyymmdd) <= 0) {
            Flag flag = fail(Flag.NOT_OK, name + ":cannot be in the future ");
            flags.put(screen + "YEAR", flag);
            flags.put(screen + "MON", flag);
            flags.put(screen + "DAY", flag);
        }
    }

    private static boolean between(String digits, int low, int high) {
        int n = Zoned.lowOrderDigits(digits).intValue();
        return n >= low && n <= high;
    }

    /** COMPUTE of a PIC 9(2) item from FUNCTION NUMVAL. */
    private static String twoDigits(String entered) {
        BigDecimal n = Numval.numval(entered).abs();
        return String.format("%02d", n.intValue() % 100);
    }
}
