package com.aws.carddemo.batch;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Data sets as files: read from one directory, written to another. */
public final class RecordFiles implements RecordStore {

    private final Path inDir;
    private final Path outDir;

    public RecordFiles(Path inDir, Path outDir) {
        this.inDir = inDir;
        this.outDir = outDir;
    }

    @Override
    public boolean exists(DataSet ds) {
        return Files.exists(inDir.resolve(ds.fileName()));
    }

    @Override
    public List<String> read(DataSet ds) {
        Path p = inDir.resolve(ds.fileName());
        return ds.binary() ? readBinary(p, ds.recordLength()) : read(p, ds.recordLength());
    }

    @Override
    public void write(DataSet ds, List<String> records) {
        try {
            Files.createDirectories(outDir);
            write(outDir.resolve(ds.fileName()), records, ds.binary() ? "" : "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(DataSet ds) {
        try {
            Files.deleteIfExists(outDir.resolve(ds.fileName()));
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
