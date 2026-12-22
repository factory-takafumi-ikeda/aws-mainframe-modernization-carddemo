package com.aws.carddemo.cics;

/** A user's terminal between tasks: its screen, and the transaction and COMMAREA of the next task. */
public final class Terminal {

    /** Transaction that starts the application. */
    public static final String SIGNON = "CC00";

    private final Screen screen = new Screen();
    private String nextTransid = SIGNON;
    private String commarea;
    private String abend;

    public Screen screen() {
        return screen;
    }

    public String nextTransid() {
        return nextTransid;
    }

    public String commarea() {
        return commarea;
    }

    /** Message of an abended task, or null. */
    public String abend() {
        return abend;
    }

    /** Sets what the next task starts with. */
    public void next(String transid, String nextCommarea) {
        nextTransid = transid;
        commarea = nextCommarea;
        abend = null;
    }

    void abended(String message) {
        nextTransid = SIGNON;
        commarea = null;
        abend = message;
        screen.sendText(message);
    }
}
