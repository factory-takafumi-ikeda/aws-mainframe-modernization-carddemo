package com.aws.carddemo.cobol;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/** FUNCTION CURRENT-DATE: 21 characters {@code YYYYMMDDHHMMSSss+hhmm}. */
@FunctionalInterface
public interface CobolClock {

    String currentDate();

    /** The current time of {@code clock}. */
    static CobolClock of(Clock clock) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        return () -> {
            ZonedDateTime now = ZonedDateTime.now(clock);
            String hundredths = String.format("%02d", now.getNano() / 10_000_000);
            String offset = now.getOffset().getId().equals("Z") ? "+0000" : now.getOffset().getId().replace(":", "");
            return now.format(f) + hundredths + offset;
        };
    }

    static CobolClock system() {
        return of(Clock.systemDefaultZone());
    }

    /** Always returns {@code yyyymmddhhmmssff} (16 digits) followed by {@code +0000}. */
    static CobolClock fixed(String yyyymmddhhmmssff) {
        if (!yyyymmddhhmmssff.matches("\\d{16}")) {
            throw new IllegalArgumentException("current date must be 16 digits YYYYMMDDHHMMSSss: " + yyyymmddhhmmssff);
        }
        String value = yyyymmddhhmmssff + "+0000";
        return () -> value;
    }

    /**
     * Z-GET-DB2-FORMAT-TIMESTAMP (CBTRN02C, CBACT04C, COBIL00C, COTRN02C):
     * {@code YYYY-MM-DD-HH.MM.SS.ss0000}, 26 characters.
     */
    default String db2Timestamp() {
        String c = currentDate();
        return c.substring(0, 4) + "-" + c.substring(4, 6) + "-" + c.substring(6, 8) + "-"
                + c.substring(8, 10) + "." + c.substring(10, 12) + "." + c.substring(12, 14) + "."
                + c.substring(14, 16) + "0000";
    }
}
