package com.aws.carddemo.cics;

import com.aws.carddemo.cobol.CobolClock;
import java.util.List;
import java.util.function.Consumer;

/**
 * What an online program sees of CICS during one task: the EIB, the COMMAREA, its files and
 * the terminal. RETURN and XCTL end the program, so they are exceptions the program throws:
 * {@code throw task.returnTransid(...)}.
 */
public final class Task {

    /** Ends the program: EXEC CICS RETURN or XCTL. */
    public abstract static sealed class Exit extends RuntimeException permits Return, Xctl {
        private Exit() {
            super(null, null, false, false);
        }
    }

    /** EXEC CICS RETURN; {@code transid} is null for the end of the conversation. */
    public static final class Return extends Exit {
        final String transid;
        final String commarea;

        private Return(String transid, String commarea) {
            this.transid = transid;
            this.commarea = commarea;
        }
    }

    /** EXEC CICS XCTL; {@code commarea} is null when none is passed. */
    public static final class Xctl extends Exit {
        final String program;
        final String commarea;

        private Xctl(String program, String commarea) {
            this.program = program;
            this.commarea = commarea;
        }
    }

    private final Screen screen;
    private final Aid aid;
    private final String transid;
    private final FileControl files;
    private final CobolClock clock;
    private final Consumer<List<String>> internalReader;
    private String commarea;

    Task(Screen screen, Aid aid, String transid, String commarea, FileControl files, CobolClock clock,
            Consumer<List<String>> internalReader) {
        this.screen = screen;
        this.aid = aid;
        this.transid = transid;
        this.commarea = commarea;
        this.files = files;
        this.clock = clock;
        this.internalReader = internalReader;
    }

    void commarea(String value) {
        commarea = value;
    }

    /** DFHCOMMAREA, or null when EIBCALEN is 0. */
    public String commarea() {
        return commarea;
    }

    /** EIBAID. */
    public Aid aid() {
        return aid;
    }

    /** EIBTRNID. */
    public String transid() {
        return transid;
    }

    public FileControl files() {
        return files;
    }

    public CobolClock clock() {
        return clock;
    }

    /** EXEC CICS SEND MAP. */
    public void sendMap(SymbolicMap map, boolean erase) {
        screen.sendMap(map, erase);
    }

    /** EXEC CICS SEND TEXT ERASE. */
    public void sendText(String message) {
        screen.sendText(message);
    }

    /** EXEC CICS RECEIVE MAP: after CLEAR or a PA key, or when nothing was entered, MAPFAIL and the map is unchanged. */
    public Resp receiveMap(SymbolicMap map) {
        if (aid == Aid.CLEAR || aid == Aid.PA1 || aid == Aid.PA2) {
            return Resp.MAPFAIL;
        }
        return screen.receiveMap(map) ? Resp.NORMAL : Resp.MAPFAIL;
    }

    /** EXEC CICS WRITEQ TD QUEUE('JOBS'): the lines go to the internal reader as one job. */
    public Resp submitJob(List<String> jcl) {
        try {
            internalReader.accept(jcl);
            return Resp.NORMAL;
        } catch (FileControl.IoError e) {
            return Resp.IOERR;
        }
    }

    /** EXEC CICS RETURN TRANSID COMMAREA. */
    public Exit returnTransid(String nextTransid, String nextCommarea) {
        return new Return(nextTransid, nextCommarea);
    }

    /** EXEC CICS RETURN without TRANSID. */
    public Exit endConversation() {
        return new Return(null, null);
    }

    /** EXEC CICS XCTL PROGRAM COMMAREA. */
    public Exit xctl(String program, String nextCommarea) {
        return new Xctl(program.strip(), nextCommarea);
    }

    /** EXEC CICS INQUIRE PROGRAM: whether XCTL to it would work instead of raising PGMIDERR. */
    public boolean programInstalled(String program) {
        return Programs.exists(program.strip());
    }
}
