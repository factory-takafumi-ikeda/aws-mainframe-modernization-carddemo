package com.aws.carddemo.cics;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.vsam.IndexedFile;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** File control over data sets held in memory (command line runner and unit tests). */
public class MemoryFileControl extends FileControl {

    private final Function<DataSet, IndexedFile> dataSets;
    private final Deque<Runnable> undo = new ArrayDeque<>();

    public MemoryFileControl(Function<DataSet, IndexedFile> dataSets) {
        this.dataSets = dataSets;
    }

    private IndexedFile file(CicsFile f) {
        return dataSets.apply(f.dataSet());
    }

    @Override
    protected Read fetch(CicsFile file, String ridfld) {
        if (file.alternate()) {
            List<String> all = file(file).readAllByAlternate(ridfld);
            if (all.isEmpty()) {
                return Read.of(Resp.NOTFND);
            }
            return new Read(all.size() > 1 ? Resp.DUPKEY : Resp.NORMAL, all.getFirst());
        }
        return file(file).read(ridfld).map(r -> new Read(Resp.NORMAL, r)).orElse(Read.of(Resp.NOTFND));
    }

    @Override
    protected Read fetchLocked(CicsFile file, String ridfld) {
        return fetch(file, ridfld);
    }

    @Override
    protected Resp insert(CicsFile file, String record) {
        IndexedFile f = file(file);
        if (!f.write(record)) {
            return Resp.DUPREC;
        }
        String key = f.keyOf(record);
        undo.push(() -> f.delete(key));
        return Resp.NORMAL;
    }

    @Override
    protected Resp replace(CicsFile file, String record) {
        IndexedFile f = file(file);
        String before = f.read(f.keyOf(record)).orElse(null);
        if (before == null) {
            return Resp.NOTFND;
        }
        f.rewrite(record);
        undo.push(() -> f.rewrite(before));
        return Resp.NORMAL;
    }

    @Override
    protected Resp remove(CicsFile file, String key) {
        IndexedFile f = file(file);
        String before = f.read(key).orElse(null);
        if (before == null) {
            return Resp.NOTFND;
        }
        f.delete(key);
        undo.push(() -> f.write(before));
        return Resp.NORMAL;
    }

    @Override
    protected String atOrAfter(CicsFile file, String key, boolean exclusive) {
        Map.Entry<String, String> e = exclusive ? file(file).records().higherEntry(key) : file(file).records().ceilingEntry(key);
        return e == null ? null : e.getValue();
    }

    @Override
    protected String before(CicsFile file, String key) {
        Map.Entry<String, String> e = key == null ? file(file).records().lastEntry() : file(file).records().lowerEntry(key);
        return e == null ? null : e.getValue();
    }

    @Override
    protected void commit() {
        undo.clear();
    }

    @Override
    protected void backOut() {
        while (!undo.isEmpty()) {
            undo.pop().run();
        }
    }
}
