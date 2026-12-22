package com.aws.carddemo.batch;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Line sequential files of fixed-length records, one record per line. */
public final class RecordFiles {

    private RecordFiles() {
    }

    /** Reads every record, padding short lines with spaces; CR LF and LF both end a record. */
    public static List<String> read(Path p, int recordLength) {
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

    public static void write(Path p, List<String> records) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (String r : records) {
            sb.append(r).append('\n');
        }
        Files.writeString(p, sb, StandardCharsets.ISO_8859_1);
    }

    static String stripCr(String line) {
        return line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
    }
}
