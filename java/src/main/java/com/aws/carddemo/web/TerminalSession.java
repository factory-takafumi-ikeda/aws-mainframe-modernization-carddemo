package com.aws.carddemo.web;

import com.aws.carddemo.cics.Terminal;
import jakarta.servlet.http.HttpSession;
import java.util.UUID;

/** The terminal of a browser session. Requests must hold its monitor while they use it. */
final class TerminalSession {

    private static final String ATTRIBUTE = TerminalSession.class.getName();

    final Terminal terminal = new Terminal();
    private String screenId = "";

    /** The terminal of the session, new when the session has none. */
    static synchronized TerminalSession of(HttpSession session) {
        TerminalSession t = (TerminalSession) session.getAttribute(ATTRIBUTE);
        if (t == null) {
            t = new TerminalSession();
            session.setAttribute(ATTRIBUTE, t);
        }
        return t;
    }

    /**
     * Identifies the screen that is shown. A form with another id comes from an older page (back button,
     * double click) or from another site, and must not run a transaction.
     */
    String screenId() {
        return screenId;
    }

    void nextScreen() {
        screenId = UUID.randomUUID().toString();
    }

    boolean started() {
        return terminal.screen().map() != null || terminal.screen().text() != null;
    }

    /** The user id in the COMMAREA does not tell: several programs clear it. */
    boolean signedOn() {
        return terminal.nextTransid() != null && !terminal.nextTransid().equals(Terminal.SIGNON);
    }
}
