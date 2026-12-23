package com.aws.carddemo.cics;

import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.online.OnlineProgram;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Runs one pseudo-conversational task: from the key the user pressed to the next RETURN. */
public final class Region {

    private final CobolClock clock;
    private final Consumer<List<String>> internalReader;

    public Region(CobolClock clock, Consumer<List<String>> internalReader) {
        this.clock = clock;
        this.internalReader = internalReader;
    }

    /**
     * The user types {@code typed} and presses {@code aid}. The next transaction of the
     * terminal runs, with any program it transfers control to. What it wrote before an abend stays.
     */
    public void run(Terminal terminal, Aid aid, Map<String, String> typed, FileControl files) {
        terminal.screen().type(typed);
        String transid = terminal.nextTransid() == null ? Terminal.SIGNON : terminal.nextTransid();
        String program = Programs.programOf(transid);
        Task task = new Task(terminal.screen(), aid, transid, terminal.commarea(), files, clock, internalReader);
        try {
            while (true) {
                try {
                    if (!Programs.exists(program)) {
                        throw new AbendException("AEI0", "Program " + program + " is not installed");
                    }
                    OnlineProgram p = Programs.load(program);
                    p.run(task);
                    throw new IllegalStateException(program + " ended without RETURN");
                } catch (Task.Xctl x) {
                    program = x.program;
                    task.commarea(x.commarea);
                } catch (Task.Return r) {
                    files.syncpoint();
                    terminal.next(r.transid, r.commarea);
                    return;
                }
            }
        } catch (AbendException e) {
            files.rollback();
            terminal.abended("DFHAC2206 Transaction " + transid + " abend " + e.abendCode() + " in program " + program + ". " + e.getMessage());
        }
    }
}
