package com.aws.carddemo.cics;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.vsam.IndexedFile;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** File control in which chosen commands fail with IOERR. */
public final class FailingFileControl extends MemoryFileControl {

    public enum Command { READ, READ_UPDATE, WRITE, REWRITE, DELETE, BROWSE, BROWSE_AFTER_START }

    private final Set<String> failing = new HashSet<>();
    private final Set<CicsFile> started = new HashSet<>();
    private final Map<String, Resp> answers = new HashMap<>();

    public FailingFileControl(Function<DataSet, IndexedFile> dataSets) {
        super(dataSets);
    }

    public void fail(CicsFile file, Command command) {
        failing.add(file + " " + command);
    }

    /** The command answers {@code resp}, as when another task deletes the record in between. */
    public void answer(CicsFile file, Command command, Resp resp) {
        answers.put(file + " " + command, resp);
    }

    private void checkBrowse(CicsFile file) {
        check(file, Command.BROWSE);
        if (failing.contains(file + " " + Command.BROWSE_AFTER_START) && !started.add(file)) {
            throw new IoError("READNEXT " + file, null);
        }
    }

    private void check(CicsFile file, Command command) {
        if (failing.contains(file + " " + command)) {
            throw new IoError(command + " " + file, null);
        }
    }

    @Override
    protected Read fetch(CicsFile file, String ridfld) {
        check(file, Command.READ);
        return super.fetch(file, ridfld);
    }

    @Override
    protected Read fetchLocked(CicsFile file, String ridfld) {
        check(file, Command.READ_UPDATE);
        return answers.containsKey(file + " READ_UPDATE") ? Read.of(answers.get(file + " READ_UPDATE")) : super.fetchLocked(file, ridfld);
    }

    @Override
    protected Resp insert(CicsFile file, String record) {
        check(file, Command.WRITE);
        return super.insert(file, record);
    }

    @Override
    protected Resp replace(CicsFile file, String record) {
        check(file, Command.REWRITE);
        return answers.containsKey(file + " REWRITE") ? answers.get(file + " REWRITE") : super.replace(file, record);
    }

    @Override
    protected Resp remove(CicsFile file, String key) {
        check(file, Command.DELETE);
        return answers.containsKey(file + " DELETE") ? answers.get(file + " DELETE") : super.remove(file, key);
    }

    @Override
    protected String atOrAfter(CicsFile file, String key, boolean exclusive) {
        checkBrowse(file);
        return super.atOrAfter(file, key, exclusive);
    }

    @Override
    protected String before(CicsFile file, String key) {
        checkBrowse(file);
        return super.before(file, key);
    }
}
