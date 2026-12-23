package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchFixture.account;
import static com.aws.carddemo.batch.BatchFixture.dalytran;
import static com.aws.carddemo.batch.BatchFixture.discgrp;
import static com.aws.carddemo.batch.BatchFixture.tcatbal;
import static com.aws.carddemo.batch.BatchFixture.transaction;
import static com.aws.carddemo.batch.BatchFixture.xref;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The generation data groups of DEFGDGB.jcl and DALYREJS.jcl, with the data sets as files. */
class GenerationTest {

    private static final String CARD = "1111111111111111";
    private static final String PAYMENT = transaction("0000000000000001", "194.00", CARD, "2022-06-01");
    private static final String DAILY = dalytran("0000000000000002", "01", 1, "10.00", CARD, "2022-06-10-00.00.00.000000");

    @TempDir
    Path dir;
    private Path data;
    private String printed;

    @BeforeEach
    void dataSets() throws IOException {
        data = Files.createDirectories(dir.resolve("data"));
        write(DataSet.ACCTDATA, account(1, "0", "5000", "0", "0", "2025-05-20", "A000000000"));
        write(DataSet.CARDXREF, xref(CARD, 1, 1));
        write(DataSet.DISCGRP, discgrp("A000000000", "01", 1, "0"));
        write(DataSet.TCATBAL, tcatbal(1, "01", 1, "0"));
        write(DataSet.TRANTYPE, "01Purchase");
        write(DataSet.TRANCATG, "010001Regular Sales Draft");
        write(DataSet.DALYTRAN, DAILY);
        write(DataSet.TRANSACT, PAYMENT);
    }

    private void write(DataSet ds, String... records) throws IOException {
        RecordFiles.write(data.resolve(ds.fileName()), List.of(records));
    }

    private int run(Path in, Path out, String... jobs) {
        List<String> args = new ArrayList<>(List.of(jobs));
        args.addAll(List.of("--in", in.toString(), "--out", out.toString(), "--current-date", BatchFixture.CURRENT_DATE));
        return cli(args.toArray(String[]::new));
    }

    private int cli(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream p = new PrintStream(out, true, StandardCharsets.UTF_8);
        int rc = BatchCli.run(args, p, p);
        printed = out.toString(StandardCharsets.UTF_8);
        return rc;
    }

    private static List<String> names(Path dir, String prefix) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.startsWith(prefix)).sorted().toList();
        }
    }

    private static List<String> lines(Path file) throws IOException {
        return Files.readAllLines(file, StandardCharsets.ISO_8859_1);
    }

    /** Payments made on the screens are only in the first backup of the day once POSTTRAN has filled the new master. */
    @Test
    void theDailyRunKeepsTheTransactionsFromBeforeIt() throws IOException {
        assertThat(run(data, data, "TRANBKP", "POSTTRAN", "INTCALC", "TRANBKP", "COMBTRAN")).isZero();
        assertThat(names(data, "transact.bkup")).containsExactly("transact.bkup.G0001V00.txt", "transact.bkup.txt");
        assertThat(lines(data.resolve("transact.bkup.G0001V00.txt"))).containsExactly(PAYMENT);
        assertThat(lines(data.resolve("transact.bkup.txt"))).singleElement().asString().startsWith("0000000000000002");
        assertThat(lines(data.resolve("transact.txt"))).singleElement().asString().startsWith("0000000000000002");
    }

    @Test
    void theOldestGenerationGoesWhenThereAreMoreThanFive() throws IOException {
        for (int i = 1; i <= 7; i++) {
            write(DataSet.TRANSACT, transaction(String.format("%016d", i), "1.00", CARD, "2022-06-01"));
            // the jobs of one run and of separate runs count alike
            assertThat(i == 3 ? run(data, data, "PRTCATBL", "TRANBKP") : run(data, data, "TRANBKP")).isZero();
        }
        assertThat(names(data, "transact.bkup")).containsExactly("transact.bkup.G0003V00.txt", "transact.bkup.G0004V00.txt",
                "transact.bkup.G0005V00.txt", "transact.bkup.G0006V00.txt", "transact.bkup.txt");
        assertThat(lines(data.resolve("transact.bkup.G0003V00.txt")).getFirst()).startsWith("0000000000000003");
        assertThat(lines(data.resolve("transact.bkup.txt")).getFirst()).startsWith("0000000000000007");
        assertThat(names(data, "tcatbalf.bkup")).containsExactly("tcatbalf.bkup.txt");
    }

    @Test
    void everyGroupOfTheJclKeepsFiveGenerations() {
        for (int day = 0; day < 6; day++) {
            assertThat(run(data, data, "TRANBKP", "POSTTRAN", "INTCALC", "TRANBKP", "COMBTRAN", "TRANREPT", "PRTCATBL")).isZero();
        }
        assertThat(Stream.of(DataSet.values()).filter(ds -> !new RecordFiles(data, data).generations(ds).isEmpty() && ds.generation()))
                .containsExactlyInAnyOrder(DataSet.TRANSACT_BKUP, DataSet.TRANSACT_DALY, DataSet.TRANREPT, DataSet.TCATBALF_BKUP,
                        DataSet.SYSTRAN, DataSet.TRANSACT_COMBINED, DataSet.DALYREJS)
                .allSatisfy(ds -> assertThat(new RecordFiles(data, data).generations(ds)).as(ds.name()).hasSize(5));
        // three backups a day: two by TRANBKP and one by the first step of TRANREPT
        assertThat(new RecordFiles(data, data).generations(DataSet.TRANSACT_BKUP)).extracting(Generation::number)
                .containsExactly(14, 15, 16, 17, 18);
    }

    @Test
    void combtranReadsTheBackupOfTranrept() throws IOException {
        write(DataSet.SYSTRAN);
        assertThat(run(data, data, "TRANBKP")).isZero();
        write(DataSet.TRANSACT, transaction("0000000000000009", "9.00", CARD, "2022-06-01"));
        assertThat(run(data, data, "TRANREPT", "COMBTRAN")).isEqualTo(8);
        assertThat(lines(data.resolve("transact.combined.txt"))).singleElement().asString().startsWith("0000000000000009");
        assertThat(lines(data.resolve("SYSOUT-COMBTRAN.txt"))).contains("IDC3308I ** DUPLICATE RECORD 0000000000000009");
    }

    /** CBTRN03C is the last step of TRANREPT: when it abends, the data sets of the steps before it stay. */
    @Test
    void anAbendedStepLeavesNoGeneration() throws IOException {
        assertThat(run(data, data, "TRANREPT")).isZero();
        List<String> report = lines(data.resolve("tranrept.txt"));
        write(DataSet.CARDXREF);
        assertThat(run(data, data, "TRANREPT", "TRANBKP")).isEqualTo(16);
        assertThat(names(data, "tranrept")).containsExactly("tranrept.txt");
        assertThat(lines(data.resolve("tranrept.txt"))).isEqualTo(report);
        assertThat(names(data, "transact.bkup")).hasSize(2);
        assertThat(names(data, "transact.daly")).hasSize(2);

        assertThat(run(data, data, "POSTTRAN")).isEqualTo(16); // the transaction master is not empty
        assertThat(names(data, "dalyrejs")).isEmpty();
    }

    @Test
    void combtranWithoutAnInputIsAJclErrorAndChangesNothing() throws IOException {
        for (DataSet only : List.of(DataSet.SYSTRAN, DataSet.TRANSACT_BKUP)) {
            write(only, transaction("0000000000000005", "5.00", CARD, "2022-06-01"));
            List<String> before = names(data, "");
            Path out = dir.resolve("out-" + only);
            assertThat(run(data, out, "COMBTRAN", "TRANBKP")).isEqualTo(16);
            String missing = only == DataSet.SYSTRAN ? "transact.bkup.txt" : "systran.txt";
            assertThat(printed).contains("COMBTRAN JCL ERROR: STEP05R SORTIN: no generation (0) of " + missing).doesNotContain("TRANBKP RC");
            assertThat(names(out, "")).containsExactly("RESULT-COMBTRAN.txt", "SYSOUT-COMBTRAN.txt");
            assertThat(lines(out.resolve("RESULT-COMBTRAN.txt"))).containsExactly("JCL ERROR");
            assertThat(names(data, "")).isEqualTo(before);
            assertThat(lines(data.resolve("transact.txt"))).containsExactly(PAYMENT);
            Files.delete(data.resolve(only.fileName()));
        }
    }

    @Test
    void anotherOutputDirectoryGetsTheWholeGroupAndTheInputStays() throws IOException {
        run(data, data, "TRANBKP", "TRANBKP");
        Path out = dir.resolve("out");
        for (int i = 0; i < 2; i++) {
            assertThat(run(data, out, "TRANBKP", "TRANBKP")).isZero();
            assertThat(names(out, "transact.bkup")).containsExactly("transact.bkup.G0001V00.txt", "transact.bkup.G0002V00.txt",
                    "transact.bkup.G0003V00.txt", "transact.bkup.txt");
            assertThat(lines(out.resolve("transact.bkup.G0001V00.txt"))).containsExactly(PAYMENT);
        }
        assertThat(names(data, "transact.bkup")).hasSize(2);
    }

    @Test
    void generationsAreListedAndCopiedUnderTheirNumbers() throws IOException {
        run(data, data, "TRANBKP", "POSTTRAN", "TRANBKP");
        Path out = dir.resolve("copies");
        assertThat(cli("--generations", "--in", data.toString(), "--out", out.toString())).isZero();
        assertThat(printed.lines().filter(l -> l.startsWith("transact.bkup"))).satisfiesExactly(
                l -> assertThat(l).startsWith("transact.bkup.G0001V00.txt").contains("  -1  ").endsWith("1 records"),
                l -> assertThat(l).startsWith("transact.bkup.G0002V00.txt").contains("   0  ").endsWith("1 records"));
        assertThat(names(out, "")).containsExactly("dalyrejs.G0001V00.txt", "transact.bkup.G0001V00.txt", "transact.bkup.G0002V00.txt");
        assertThat(lines(out.resolve("transact.bkup.G0001V00.txt"))).containsExactly(PAYMENT);

        // Numbered copies next to the group itself would count as generations of it.
        assertThat(cli("--generations", "--in", data.toString(), "--out", data.toString())).isEqualTo(12);
        assertThat(names(data, "transact.bkup")).hasSize(2);
        assertThat(cli("--generations")).isEqualTo(8);
        assertThat(cli("--generations", "TRANBKP", "--in", data.toString())).isEqualTo(8);
    }
}
