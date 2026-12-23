package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.util.Comparator;
import java.util.List;

/** Paragraphs repeated in the batch programs, and pieces of the SORT and IDCAMS steps. */
final class BatchSupport {

    private BatchSupport() {
    }

    /** 9910-DISPLAY-IO-STATUS for a two-digit numeric file status. */
    static void displayIoStatus(BatchEnvironment env, String status) {
        env.display("FILE STATUS IS: NNNN00" + status);
    }

    /** 9999-ABEND-PROGRAM: CALL 'CEE3ABD' with ABCODE 999. */
    static AbendException abend(BatchEnvironment env, String reason) {
        env.display("ABENDING PROGRAM");
        return new AbendException("U0999", reason);
    }

    /** Displays the error message, the file status and abends (the common error branch of each I/O paragraph). */
    static AbendException ioError(BatchEnvironment env, String message, String status) {
        env.display(message);
        displayIoStatus(env, status);
        return abend(env, message + " (file status " + status + ")");
    }

    /** READ INTO a record area; the program abends when the key does not exist. */
    static void readInto(BatchEnvironment env, IndexedFile file, String key, Rec into, String message) {
        into.raw(file.read(key).orElseThrow(() -> ioError(env, message + key, "23")));
    }

    /** SORT FIELDS=(position,length,ZD,A) on a field of unsigned digits; {@code position} counts from 1. */
    static Comparator<String> zd(int position, int length) {
        return Comparator.comparing(r -> Zoned.lowOrderDigits(r.substring(position - 1, position - 1 + length)));
    }

    /**
     * IDCAMS REPRO into a KSDS that may already hold records. A duplicate key is reported and
     * skipped; the fourth error ends the copy.
     *
     * @return the condition code
     */
    static int repro(BatchEnvironment env, List<String> records, IndexedFile target) {
        int errors = 0;
        for (String r : records) {
            if (!target.write(r)) {
                errors++;
                env.display("IDC3308I ** DUPLICATE RECORD " + target.keyOf(r));
                if (errors == 4) {
                    env.display("IDC31467I MAXIMUM ERROR LIMIT REACHED.");
                    return 12;
                }
            }
        }
        return errors == 0 ? 0 : 8;
    }
}
