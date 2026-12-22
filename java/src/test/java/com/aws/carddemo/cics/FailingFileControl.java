package com.aws.carddemo.cics;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.vsam.IndexedFile;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

/** File control in which chosen commands fail with IOERR. */
public final class FailingFileControl extends MemoryFileControl {

    public enum Command { READ, READ_UPDATE, WRITE, REWRITE, DELETE, BROWSE }

    private final Set<String> failing = new HashSet<>();

    public FailingFileControl(Function<DataSet, IndexedFile> dataSets) {
        super(dataSets);
    }

    public void fail(CicsFile file, Command command) {
        failing.add(file + " " + command);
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
        return super.fetchLocked(file, ridfld);
    }

    @Override
    protected Resp insert(CicsFile file, String record) {
        check(file, Command.WRITE);
        return super.insert(file, record);
    }

    @Override
    protected Resp replace(CicsFile file, String record) {
        check(file, Command.REWRITE);
        return super.replace(file, record);
    }

    @Override
    protected Resp remove(CicsFile file, String key) {
        check(file, Command.DELETE);
        return super.remove(file, key);
    }

    @Override
    protected String atOrAfter(CicsFile file, String key, boolean exclusive) {
        check(file, Command.BROWSE);
        return super.atOrAfter(file, key, exclusive);
    }

    @Override
    protected String before(CicsFile file, String key) {
        check(file, Command.BROWSE);
        return super.before(file, key);
    }
}
