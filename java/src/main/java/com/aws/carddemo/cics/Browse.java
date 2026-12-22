package com.aws.carddemo.cics;

import com.aws.carddemo.cobol.Text;

/**
 * One browse of a file by its prime key: STARTBR, READNEXT, READPREV.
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
            startResp = Resp.NORMAL;
            return;
        }
        String wanted = Text.move(ridfld, length);
        String record = files.atOrAfter(file, wanted, false);
        if (record == null) {
            startResp = Resp.NOTFND;
        } else {
            key = keyOf(record);
            exact = key.equals(wanted);
            startResp = Resp.NORMAL;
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
        String record = atEnd ? null : files.atOrAfter(file, key, state == State.FORWARD);
        return result(record, State.FORWARD);
    }

    public FileControl.Read readPrev() {
        if (startResp != Resp.NORMAL) {
            return FileControl.Read.of(Resp.INVREQ);
        }
        String record;
        if (atEnd) {
            record = files.before(file, null);
            atEnd = false;
        } else if (state == State.POSITIONED && !exact) {
            return FileControl.Read.of(Resp.NOTFND);
        } else if (state == State.BACKWARD) {
            record = files.before(file, key);
        } else {
            record = files.atOrAfter(file, key, false);
        }
        return result(record, State.BACKWARD);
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
