package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.vsam.IndexedFile;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a batch program sees of the outside world: its data sets (the DD statements of the JCL
 * step), the clock behind FUNCTION CURRENT-DATE, and SYSOUT for DISPLAY.
 *
 * <p>Data sets are read from {@code inDir} the first time a program opens them and kept in
 * memory, so several jobs run with the same environment see each other's updates, like jobs
 * sharing VSAM files. {@link #flush()} writes every data set a program opened for output or
 * I-O to {@code outDir}.
 */
public final class BatchEnvironment {

    private final Path inDir;
    private final Path outDir;
    private final CobolClock clock;
    private final PrintStream sysout;
    private final Map<DataSet, IndexedFile> indexed = new EnumMap<>(DataSet.class);
    private final Map<DataSet, List<String>> sequential = new EnumMap<>(DataSet.class);
    private final Set<DataSet> written = new LinkedHashSet<>();
    private final Map<String, List<String>> extraFiles = new java.util.LinkedHashMap<>();

    public BatchEnvironment(Path inDir, Path outDir, CobolClock clock, PrintStream sysout) {
        this.inDir = inDir;
        this.outDir = outDir;
        this.clock = clock;
        this.sysout = sysout;
    }

    public CobolClock clock() {
        return clock;
    }

    /** DISPLAY to SYSOUT. */
    public void display(String line) {
        sysout.println(line);
    }

    /** OPEN INPUT of a VSAM KSDS. */
    public IndexedFile openInput(DataSet ds) {
        return indexed(ds);
    }

    /** OPEN I-O of a VSAM KSDS: its final content is written to the output directory. */
    public IndexedFile openIo(DataSet ds) {
        written.add(ds);
        return indexed(ds);
    }

    /** OPEN OUTPUT of a VSAM KSDS: starts empty (DEFINE CLUSTER ... REUSE). */
    public IndexedFile openOutput(DataSet ds) {
        IndexedFile f = newIndexed(ds);
        indexed.put(ds, f);
        sequential.remove(ds);
        written.add(ds);
        return f;
    }

    /** Replaces the content of a KSDS (IDCAMS REPRO into an emptied cluster). */
    public void replace(DataSet ds, List<String> records) {
        IndexedFile f = newIndexed(ds);
        f.load(records);
        indexed.put(ds, f);
        sequential.remove(ds);
        written.add(ds);
    }

    /** OPEN INPUT of a sequential data set: all of its records. */
    public List<String> readSequential(DataSet ds) {
        List<String> cached = sequential.get(ds);
        if (cached != null) {
            return List.copyOf(cached);
        }
        IndexedFile f = indexed.get(ds);
        if (f != null) {
            return new ArrayList<>(f.records().values());
        }
        return readFile(ds.fileName(), ds.recordLength());
    }

    /** OPEN OUTPUT of a sequential data set; records added to the returned list are written in order. */
    public List<String> openSequentialOutput(DataSet ds) {
        List<String> out = new ArrayList<>();
        sequential.put(ds, out);
        indexed.remove(ds);
        written.add(ds);
        return out;
    }

    /** A sequential output that is not one of the {@link DataSet}s (reports, statements). */
    public List<String> openReportOutput(String fileName) {
        List<String> out = new ArrayList<>();
        extraFiles.put(fileName, out);
        return out;
    }

    /** Lines of an input file that is not a {@link DataSet} (for example a date parameter card). */
    public List<String> readOptionalLines(String fileName) {
        Path p = inDir.resolve(fileName);
        if (!Files.exists(p)) {
            return List.of();
        }
        try {
            return Files.readAllLines(p, StandardCharsets.ISO_8859_1).stream().map(BatchEnvironment::stripCr).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public boolean exists(DataSet ds) {
        return indexed.containsKey(ds) || sequential.containsKey(ds) || Files.exists(inDir.resolve(ds.fileName()));
    }

    /** Writes every data set opened for output or I-O, and every report, to the output directory. */
    public void flush() {
        try {
            Files.createDirectories(outDir);
            for (DataSet ds : written) {
                List<String> records = indexed.containsKey(ds)
                        ? new ArrayList<>(indexed.get(ds).records().values())
                        : sequential.getOrDefault(ds, List.of());
                writeFile(outDir.resolve(ds.fileName()), records);
            }
            for (Map.Entry<String, List<String>> e : extraFiles.entrySet()) {
                writeFile(outDir.resolve(e.getKey()), e.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private IndexedFile indexed(DataSet ds) {
        IndexedFile f = indexed.get(ds);
        if (f == null) {
            f = newIndexed(ds);
            List<String> seq = sequential.remove(ds);
            f.load(seq != null ? seq : readFile(ds.fileName(), ds.recordLength()));
            indexed.put(ds, f);
        }
        return f;
    }

    private static IndexedFile newIndexed(DataSet ds) {
        return new IndexedFile(ds.name(), ds.recordLength(), ds.keyOffset(), ds.keyLength(), ds.altOffset(), ds.altLength());
    }

    private List<String> readFile(String fileName, int recordLength) {
        Path p = inDir.resolve(fileName);
        if (!Files.exists(p)) {
            throw new UncheckedIOException(new IOException("Input data set not found: " + p));
        }
        try {
            List<String> out = new ArrayList<>();
            for (String line : Files.readAllLines(p, StandardCharsets.ISO_8859_1)) {
                String r = stripCr(line);
                if (r.length() > recordLength) {
                    throw new IOException(p + ": record longer than " + recordLength + ": " + r.length());
                }
                out.add(r + " ".repeat(recordLength - r.length()));
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String stripCr(String line) {
        return line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
    }

    private static void writeFile(Path p, List<String> records) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (String r : records) {
            sb.append(r).append('\n');
        }
        Files.writeString(p, sb, StandardCharsets.ISO_8859_1);
    }
}
