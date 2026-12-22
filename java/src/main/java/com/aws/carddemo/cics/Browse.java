package com.aws.carddemo.cics;

import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.cobol.Text;

/**
 * One browse of a file by its prime key: STARTBR, READNEXT, READPREV, ENDBR.
 *
 * <p>The first read after STARTBR returns the record the browse is positioned on, and a change
 * of direction returns the last record again, as in CICS. A READPREV right after a STARTBR
 * whose key does not exist gives NOTFND.
 */
public final class Browse {

    private enum State { POSITIONED, FORWARD, BACKWARD }

    private final FileControl files;
    private final CicsFile file;
    private final Resp startResp;
    private String key;
    private boolean exact;
    private boolean atEnd;
    private State state = State.POSITIONED;

    Browse(FileControl files, CicsFile file, String ridfld) {
        this.files = files;
        this.file = file;
        int length = file.dataSet().keyLength();
        if (ridfld.chars().allMatch(c -> c == 0xFF)) {
            atEnd = true;
            startResp = reachable() ? Resp.NORMAL : Resp.IOERR;
            return;
        }
        String wanted = Text.move(ridfld, length);
        String record;
        try {
            record = files.atOrAfter(file, wanted, false);
        } catch (FileControl.IoError e) {
            startResp = Resp.IOERR;
            return;
        }
        if (record == null) {
            startResp = Resp.NOTFND;
        } else {
            key = keyOf(record);
            exact = key.equals(wanted);
            startResp = Resp.NORMAL;
        }
    }

    private boolean reachable() {
        try {
            files.before(file, null);
            return true;
        } catch (FileControl.IoError e) {
            return false;
        }
    }

    /** RESP of the STARTBR command. */
    public Resp startResp() {
        return startResp;
    }

    public FileControl.Read readNext() {
        if (startResp != Resp.NORMAL) {
            return FileControl.Read.of(Resp.INVREQ);
        }
        try {
            return result(atEnd ? null : files.atOrAfter(file, key, state == State.FORWARD), State.FORWARD);
        } catch (FileControl.IoError e) {
            return FileControl.Read.of(Resp.IOERR);
        }
    }

    public FileControl.Read readPrev() {
        if (startResp != Resp.NORMAL) {
            return FileControl.Read.of(Resp.INVREQ);
        }
        if (!atEnd && state == State.POSITIONED && !exact) {
            return FileControl.Read.of(Resp.NOTFND);
        }
        try {
            return result(previous(), State.BACKWARD);
        } catch (FileControl.IoError e) {
            return FileControl.Read.of(Resp.IOERR);
        }
    }

    private String previous() {
        if (atEnd) {
            atEnd = false;
            return files.before(file, null);
        }
        return state == State.BACKWARD ? files.before(file, key) : files.atOrAfter(file, key, false);
    }

    /**
     * ENDBR. Without RESP, the INVREQ (RESP2 35) for a browse that never started ends the task
     * with AEIP, so a STARTBR that found no record ends in an abend when the program goes on to
     * ENDBR.
     */
    public void end() {
        if (startResp != Resp.NORMAL) {
            throw new AbendException("AEIP", "ENDBR INVREQ (RESP2 35) on " + file);
        }
    }

    private FileControl.Read result(String record, State next) {
        state = next;
        if (record == null) {
            return FileControl.Read.of(Resp.ENDFILE);
        }
        key = keyOf(record);
        return new FileControl.Read(Resp.NORMAL, record);
    }

    private String keyOf(String record) {
        return record.substring(file.dataSet().keyOffset(), file.dataSet().keyOffset() + file.dataSet().keyLength());
    }
}
