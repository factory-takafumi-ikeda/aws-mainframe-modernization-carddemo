package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.AbendException;

/** Paragraphs repeated in every CardDemo batch program. */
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
}
