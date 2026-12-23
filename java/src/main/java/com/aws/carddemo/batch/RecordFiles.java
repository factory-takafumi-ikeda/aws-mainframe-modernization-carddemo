package com.aws.carddemo.batch;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Data sets as files: read from one directory, written to another. What has been written is also read
 * from there. The first new generation of a generation data group takes the older ones along, so that the
 * output directory has the whole group.
 */
public final class RecordFiles implements RecordStore {

    private final Path inDir;
    private final Path outDir;
    private final Set<DataSet> changed = EnumSet.noneOf(DataSet.class);

    public RecordFiles(Path inDir, Path outDir) {
        this.inDir = inDir;
        this.outDir = outDir;
    }

    private Path path(DataSet ds, String name) {
        return (changed.contains(ds) ? outDir : inDir).resolve(name);
    }

    @Override
    public boolean exists(DataSet ds) {
        return Files.exists(path(ds, ds.fileName()));
    }

    @Override
    public List<String> read(DataSet ds) {
        return read(ds, ds.fileName());
    }

    @Override
    public List<String> read(DataSet ds, Generation generation) {
        return read(ds, generation.storedName());
    }

    private List<String> read(DataSet ds, String name) {
        Path p = path(ds, name);
        return ds.binary() ? readBinary(p, ds.recordLength()) : read(p, ds.recordLength());
    }

    @Override
    public void write(DataSet ds, List<String> records) {
        try {
            Files.createDirectories(outDir);
            if (ds.generation()) {
                if (!changed.contains(ds) && !(Files.isDirectory(inDir) && Files.isSameFile(inDir, outDir))) {
                    copyGenerations(ds, new RecordFiles(inDir, inDir));
                }
                Generation.roll(ds, generationsIn(outDir, ds), this::deleteOutput, this::renameOutput);
            }
            write(outDir.resolve(ds.fileName()), records, ds.binary() ? "" : "\n");
            changed.add(ds);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Gives the output directory the same generations of {@code ds} as {@code from} has. */
    void copyGenerations(DataSet ds, RecordStore from) {
        try {
            Files.createDirectories(outDir);
            generationsIn(outDir, ds).forEach(g -> deleteOutput(g.storedName()));
            for (Generation g : from.generations(ds)) {
                Path p = outDir.resolve(g.storedName());
                write(p, from.read(ds, g));
                Files.setLastModifiedTime(p, FileTime.from(g.written()));
            }
            changed.add(ds);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(DataSet ds) {
        deleteOutput(ds.fileName());
        changed.add(ds);
    }

    private void deleteOutput(String name) {
        try {
            Files.deleteIfExists(outDir.resolve(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void renameOutput(String from, String to) {
        try {
            Files.move(outDir.resolve(from), outDir.resolve(to));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<Generation> generations(DataSet ds) {
        return generationsIn(changed.contains(ds) ? outDir : inDir, ds);
    }

    private static List<Generation> generationsIn(Path dir, DataSet ds) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(dir)) {
            Map<String, Instant> stored = new HashMap<>();
            for (Path p : files.toList()) {
                stored.put(p.getFileName().toString(), Files.getLastModifiedTime(p).toInstant());
            }
            return Generation.of(ds, stored);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads every line as a record, padding short lines with spaces; CR LF and LF both end a record. */
    public static List<String> read(Path p, int recordLength) {
        return lines(p.toString(), content(p), recordLength);
    }

    static List<String> lines(String name, String content, int recordLength) {
        List<String> out = new ArrayList<>();
        int start = 0;
        while (start < content.length()) {
            int end = content.indexOf('\n', start);
            if (end < 0) {
                end = content.length();
            }
            String r = content.substring(start, end > start && content.charAt(end - 1) == '\r' ? end - 1 : end);
            if (r.length() > recordLength) {
                throw new UncheckedIOException(new IOException(name + ": record longer than " + recordLength + ": " + r.length()));
            }
            out.add(r + " ".repeat(recordLength - r.length()));
            start = end + 1;
        }
        return out;
    }

    private static List<String> readBinary(Path p, int recordLength) {
        String content = content(p);
        if (content.length() % recordLength != 0) {
            throw new UncheckedIOException(new IOException(p + ": size is not a multiple of " + recordLength));
        }
        List<String> out = new ArrayList<>();
        for (int i = 0; i < content.length(); i += recordLength) {
            out.add(content.substring(i, i + recordLength));
        }
        return out;
    }

    private static String content(Path p) {
        if (!Files.exists(p)) {
            throw new UncheckedIOException(new IOException("Input data set not found: " + p));
        }
        try {
            return Files.readString(p, StandardCharsets.ISO_8859_1);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void write(Path p, List<String> records) throws IOException {
        write(p, records, "\n");
    }

    private static void write(Path p, List<String> records, String recordEnd) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (String r : records) {
            sb.append(r).append(recordEnd);
        }
        Files.writeString(p, sb, StandardCharsets.ISO_8859_1);
    }
}
