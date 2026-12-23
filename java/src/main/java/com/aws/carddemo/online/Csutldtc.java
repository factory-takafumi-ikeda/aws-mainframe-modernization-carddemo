package com.aws.carddemo.online;

import com.aws.carddemo.cobol.Text;
import java.time.DateTimeException;
import java.time.LocalDate;

/**
 * CSUTLDTC: validates a date with the Language Environment service CEEDAYS and returns the
 * 80-byte LS-RESULT message.
 */
public final class Csutldtc {

    private static final LocalDate LILIAN_START = LocalDate.of(1582, 10, 15);

    /** Severity and message number of the CEEDAYS feedback code. */
    enum Feedback {
        VALID(0, 0, "Date is valid"),
        INSUFFICIENT_DATA(3, 2507, "Insufficient"),
        BAD_DATE_VALUE(3, 2508, "Datevalue error"),
        UNSUPPORTED_RANGE(3, 2513, "Unsupp. Range"),
        INVALID_MONTH(3, 2517, "Invalid month"),
        BAD_PIC_STRING(3, 2518, "Bad Pic String"),
        NON_NUMERIC_DATA(3, 2520, "Nonnumeric data");

        final int severity;
        final int number;
        final String text;

        Feedback(int severity, int number, String text) {
            this.severity = severity;
            this.number = number;
            this.text = text;
        }
    }

    /** LS-RESULT, 80 characters. */
    public record Result(String text) {

        /** CSUTLDTC-RESULT-SEV-CD = '0000'. */
        public boolean valid() {
            return severity().equals("0000");
        }

        public String severity() {
            return text.substring(0, 4);
        }

        public String messageNumber() {
            return text.substring(15, 19);
        }

        /**
         * The check of COTRN02C and CORPT00C: they accept message 2513, a date before
         * 15 October 1582, although CEEDAYS rejects it.
         */
        public boolean acceptable() {
            return valid() || messageNumber().equals("2513");
        }
    }

    private Csutldtc() {
    }

    /** CALL 'CSUTLDTC' USING date, format, result. Both arguments are PIC X(10). */
    public static Result call(String date, String format) {
        String lsDate = Text.move(date, 10);
        String lsFormat = Text.move(format, 10);
        Feedback f = ceedays(lsDate, lsFormat);
        // WS-DATE receives the variable-length group, so it starts with the two-byte length X'000A'.
        String wsDate = "\0\n" + lsDate.substring(0, 8);
        return new Result(String.format("%04d", f.severity) + Text.move("Mesg Code:", 11) + String.format("%04d", f.number) + " "
                + Text.move(f.text, 15) + " " + Text.move("TstDate:", 9) + wsDate + " " + "Mask used:" + lsFormat + "    ");
    }

    /** CEEDAYS for picture strings of YYYY, MM, DD and separators. */
    static Feedback ceedays(String date, String format) {
        String picture = format.stripTrailing();
        int y = picture.indexOf("YYYY");
        int m = picture.indexOf("MM");
        int d = picture.indexOf("DD");
        if (y < 0 || m < 0 || d < 0) {
            return Feedback.BAD_PIC_STRING;
        }
        if (date.stripTrailing().length() < picture.length()) {
            return Feedback.INSUFFICIENT_DATA;
        }
        String year = date.substring(y, y + 4);
        String month = date.substring(m, m + 2);
        String day = date.substring(d, d + 2);
        if (!Text.isNumeric(year) || !Text.isNumeric(month) || !Text.isNumeric(day)) {
            return Feedback.NON_NUMERIC_DATA;
        }
        int mm = Integer.parseInt(month);
        if (mm < 1 || mm > 12) {
            return Feedback.INVALID_MONTH;
        }
        try {
            LocalDate value = LocalDate.of(Integer.parseInt(year), mm, Integer.parseInt(day));
            return value.isBefore(LILIAN_START) ? Feedback.UNSUPPORTED_RANGE : Feedback.VALID;
        } catch (DateTimeException e) {
            return Feedback.BAD_DATE_VALUE;
        }
    }
}
