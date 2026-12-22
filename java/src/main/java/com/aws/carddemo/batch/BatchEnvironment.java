package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.vsam.IndexedFile;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a batch program sees of the outside world: its data sets (the DD statements of the JCL
 * step), the clock behind FUNCTION CURRENT-DATE, and SYSOUT for DISPLAY.
 *
 * <p>Data sets are read from the {@link RecordStore} the first time a program opens them and
 * kept in memory, so several jobs run with the same environment see each other's updates, like
 * jobs sharing VSAM files. {@link #flush()} writes every data set a program opened for output
 * or I-O back to the store.
 */
public final class BatchEnvironment {

    private final RecordStore store;
    private final CobolClock clock;
    private final PrintStream sysout;
    private final Map<DataSet, IndexedFile> indexed = new EnumMap<>(DataSet.class);
    private final Map<DataSet, List<String>> sequential = new EnumMap<>(DataSet.class);
    private final Set<DataSet> written = new LinkedHashSet<>();
    /** The data sets the current step created, with what was in memory of the one before; null if nothing. */
    private final Map<DataSet, List<String>> newInStep = new EnumMap<>(DataSet.class);
    private final List<NewGeneration> newGenerations = new ArrayList<>();

    /** A generation that a finished step created. */
    private record NewGeneration(DataSet ds, List<String> records) {
    }

    public BatchEnvironment(RecordStore store, CobolClock clock, PrintStream sysout) {
        this.store = store;
        this.clock = clock;
        this.sysout = sysout;
    }

    public BatchEnvironment(Path inDir, Path outDir, CobolClock clock, PrintStream sysout) {
        this(new RecordFiles(inDir, outDir), clock, sysout);
    }

    public CobolClock clock() {
        return clock;
    }

    /** DISPLAY to SYSOUT. */
    public void display(String line) {
        sysout.print(line + "\n");
    }

    /** OPEN INPUT of a VSAM KSDS. */
    public IndexedFile openInput(DataSet ds) {
        return indexed(ds);
    }

    /** OPEN I-O of a VSAM KSDS: its final content is written back to the store. */
    public IndexedFile openIo(DataSet ds) {
        written.add(ds);
        return indexed(ds);
    }

    /**
     * OPEN OUTPUT of a VSAM KSDS defined without REUSE, which only an empty file allows.
     *
     * @return empty when the open fails because the file holds records
     */
    public Optional<IndexedFile> openOutput(DataSet ds) {
        if (!exists(ds)) {
            return Optional.of(define(ds));
        }
        return indexed(ds).records().isEmpty() ? Optional.of(openIo(ds)) : Optional.empty();
    }

    /** DELETE and DEFINE CLUSTER: the file starts empty. */
    public IndexedFile define(DataSet ds) {
        IndexedFile f = ds.newIndexedFile();
        indexed.put(ds, f);
        sequential.remove(ds);
        written.add(ds);
        return f;
    }

    /** All records of a data set: OPEN INPUT with sequential access, SORTIN, or REPRO INFILE. */
    public List<String> readSequential(DataSet ds) {
        List<String> cached = sequential.get(ds);
        if (cached != null) {
            return List.copyOf(cached);
        }
        if (ds.indexed()) {
            return new ArrayList<>(indexed(ds).records().values());
        }
        return store.read(ds);
    }

    /** OPEN OUTPUT of a sequential data set; records added to the returned list are written in order. */
    public List<String> openSequentialOutput(DataSet ds) {
        List<String> out = new ArrayList<>();
        // EXPORT.DATA is defined as a KSDS before the program opens it.
        if (!ds.indexed() && ds != DataSet.EXPORT_DATA && !newInStep.containsKey(ds)) {
            newInStep.put(ds, sequential.get(ds));
        }
        sequential.put(ds, out);
        indexed.remove(ds);
        if (!ds.generation()) {
            written.add(ds);
        }
        return out;
    }

    public boolean exists(DataSet ds) {
        return indexed.containsKey(ds) || sequential.containsKey(ds) || store.exists(ds);
    }

    /** Keeps what the step wrote: DISP=(NEW,CATLG). */
    void endStep() {
        for (DataSet ds : newInStep.keySet()) {
            if (ds.generation()) {
                newGenerations.add(new NewGeneration(ds, sequential.get(ds)));
            }
        }
        newInStep.clear();
    }

    /**
     * Drops the sequential data sets the abended step created, as DISP=(NEW,CATLG,DELETE) does. Updates
     * of VSAM files stay.
     */
    void abendStep() {
        newInStep.forEach((ds, before) -> {
            sequential.remove(ds);
            if (!ds.generation()) {
                written.remove(ds);
                store.delete(ds);
            } else if (before != null) {
                sequential.put(ds, before);
            }
        });
        newInStep.clear();
    }

    /** Writes every new generation, and every data set opened for output or I-O since the last call, to the store. */
    public void flush() {
        endStep();
        newGenerations.forEach(g -> store.write(g.ds(), g.records()));
        newGenerations.clear();
        for (DataSet ds : written) {
            store.write(ds, indexed.containsKey(ds)
                    ? new ArrayList<>(indexed.get(ds).records().values())
                    : sequential.getOrDefault(ds, List.of()));
        }
        written.clear();
    }

    private IndexedFile indexed(DataSet ds) {
        IndexedFile f = indexed.get(ds);
        if (f == null) {
            f = ds.newIndexedFile();
            List<String> seq = sequential.remove(ds);
            f.load(seq != null ? seq : store.read(ds));
            indexed.put(ds, f);
        }
        return f;
    }
}
