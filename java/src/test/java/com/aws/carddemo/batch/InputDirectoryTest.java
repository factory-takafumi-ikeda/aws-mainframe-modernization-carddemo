package com.aws.carddemo.batch;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code --in} with files that are missing, misspelled or not readable. Must not run as root, who can read everything. */
class InputDirectoryTest {

    @TempDir
    Path dir;
    private Path in;
    private Path out;
    private String printed;
    private String errors;

    @BeforeEach
    void directories() throws IOException {
        in = Files.createDirectory(dir.resolve("in"));
        out = dir.resolve("out");
    }

    private int run(String... args) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        ByteArrayOutputStream e = new ByteArrayOutputStream();
        int rc = BatchCli.run(args, new PrintStream(o, true, StandardCharsets.UTF_8), new PrintStream(e, true, StandardCharsets.UTF_8));
        printed = o.toString(StandardCharsets.UTF_8);
        errors = e.toString(StandardCharsets.UTF_8);
        return rc;
    }

    private void stops(String message, String... args) {
        assertThat(run(args)).isEqualTo(12);
        assertThat(errors).contains(message);
        assertThat(printed).isEmpty();
        assertThat(out).doesNotExist();
    }

    private void permissions(Path p, String permissions) throws IOException {
        Files.setPosixFilePermissions(p, PosixFilePermissions.fromString(permissions));
    }

    @Test
    void aMissingDirectoryStopsTheRun() {
        String missing = dir.resolve("missing").toString();
        stops("there is no such directory", "ACCTFILE", "--in", missing, "--out", out.toString());
        stops("there is no such directory", "ACCTFILE", "--in", missing, "--out", missing);
        stops("there is no such directory", "--generations", "--in", missing);
        assertThat(dir.resolve("missing")).doesNotExist();
    }

    @Test
    void aFileInsteadOfADirectoryStopsTheRun() throws IOException {
        Path file = Files.createFile(in.resolve("dailytran.txt"));
        stops("this is not a directory", "ACCTFILE", "--in", file.toString(), "--out", out.toString());
    }

    @Test
    void aDirectoryThatCannotBeOpenedStopsTheRun() throws IOException {
        Files.createFile(in.resolve("dailytran.txt"));
        for (String p : new String[] {"---------", "-wx--x--x"}) {
            permissions(in, p);
            try {
                stops("cannot open the directory as user", "ACCTFILE", "--in", in.toString(), "--out", out.toString());
                stops("cannot open the directory as user", "--generations", "--in", in.toString());
            } finally {
                permissions(in, "rwx------");
            }
        }
    }

    @Test
    void aDataSetThatCannotBeReadStopsTheRunBeforeTheFirstJob() throws IOException {
        Path daily = Files.createFile(in.resolve("dailytran.txt"));
        permissions(daily, "---------");
        stops("cannot read dailytran.txt as user", "ACCTFILE", "--in", in.toString(), "--out", out.toString());
        Files.delete(daily);
        Files.createSymbolicLink(daily, dir.resolve("missing.txt"));
        stops("cannot read dailytran.txt as user", "ACCTFILE", "--in", in.toString(), "--out", out.toString());
        Files.delete(daily);
        Files.createDirectory(daily);
        stops("cannot read dailytran.txt as user", "ACCTFILE", "--in", in.toString(), "--out", out.toString());
    }

    @Test
    void otherFilesAreNamedAndTheJobsRun() throws IOException {
        for (String name : new String[] {"dailytrans.txt", "DAILYTRAN.TXT", "acctdata.txt", "transact.bkup.G0001V00.txt", ".hidden",
                "SYSOUT-POSTTRAN.txt", "RESULT-POSTTRAN.txt"}) {
            Files.createFile(in.resolve(name));
        }
        assertThat(run("ACCTFILE", "--in", in.toString(), "--out", out.toString())).isZero();
        assertThat(errors).isEqualTo("Warning: --in " + in + ": ignored, not the name of a data set: DAILYTRAN.TXT, dailytrans.txt\n");
        assertThat(printed).isEqualTo("ACCTFILE RC=0000\n");
    }

    /** ACCTFILE and the other jobs that load the sample data need no input. */
    @Test
    void anEmptyDirectoryIsEnoughForFiles() {
        assertThat(run("ACCTFILE", "--in", in.toString(), "--out", in.toString())).isZero();
        assertThat(run("READACCT", "--in", in.toString(), "--out", in.toString())).isZero();
        assertThat(errors).isEmpty();
    }
}
