package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchFixture.account;
import static com.aws.carddemo.batch.BatchFixture.transaction;
import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.copybook.Cvexport;
import com.aws.carddemo.record.Rec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterFileJobsTest {

    private static final Path SAMPLE = Path.of("../app/data/ASCII");

    @TempDir
    Path dir;

    private static void run(BatchFixture f, String job) {
        BatchEnvironment env = f.env();
        assertThat(Jobs.run(job, env, null)).isZero();
        env.flush();
    }

    private static String hex(String s) {
        return HexFormat.of().formatHex(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    @Test
    void accountExtractsUsePackedDecimal() throws Exception {
        BatchFixture f = new BatchFixture(dir);
        f.write(DataSet.ACCTDATA,
                account(1, "-1.23", "50", "0", "0", "2025-05-20", "A000000000"),
                account(2, "7", "50", "0", "-3.00", "2025-05-20", "A000000000"));
        run(f, "READACCT");

        String pscomp = Files.readString(f.out.resolve("acctdata.pscomp.dat"), StandardCharsets.ISO_8859_1);
        assertThat(pscomp).hasSize(2 * 107);
        assertThat(pscomp.substring(12, 24)).isEqualTo("00000000012L");
        assertThat(pscomp.substring(68, 78)).isEqualTo("20250520  ");
        assertThat(hex(pscomp.substring(90, 97))).isEqualTo("0000000252500c");
        // a debit that is not zero is not moved: the amount of the record before stays
        assertThat(hex(pscomp.substring(107 + 90, 107 + 97))).isEqualTo("0000000252500c");

        String arry = Files.readString(f.out.resolve("acctdata.arryps.dat"), StandardCharsets.ISO_8859_1);
        assertThat(arry).hasSize(2 * 110);
        assertThat(arry.substring(11, 23)).isEqualTo("00000000012L");
        assertThat(hex(arry.substring(23, 30))).isEqualTo("0000000100500c");
        assertThat(arry.substring(49, 61)).isEqualTo("00000010250}");
        assertThat(hex(arry.substring(61, 68))).isEqualTo("0000000250000d");
        assertThat(hex(arry.substring(80, 87))).isEqualTo("0000000000000c");

        assertThat(f.output(DataSet.ACCTDATA_VBPS).stream().map(String::stripTrailing)).containsExactly(
                "00000000001Y", "0000000000100000000012L00000000500{2025",
                "00000000002Y", "0000000000200000000070{00000000500{2025");
    }

    @Test
    void exportAndImportGiveTheSampleMastersBack() throws Exception {
        BatchFixture f = new BatchFixture(dir);
        for (DataSet ds : List.of(DataSet.CUSTDATA, DataSet.ACCTDATA, DataSet.CARDXREF, DataSet.CARDDATA)) {
            Files.copy(SAMPLE.resolve(ds.fileName()), f.in.resolve(ds.fileName()));
        }
        f.write(DataSet.TRANSACT, transaction("0000000000000001", "-999999999.99", "1111111111111111", "2022-01-01"));
        run(f, "CBEXPORT");
        Files.copy(f.out.resolve("export.dat"), f.in.resolve("export.dat"));
        run(f, "CBIMPORT");

        List<String> export = read(f.in, DataSet.EXPORT_DATA);
        assertThat(export).hasSize(50 * 4 + 1);
        Rec first = Rec.of(Cvexport.EXPORT_RECORD, export.getFirst());
        assertThat(export.getFirst()).startsWith("C2022-07-18 12:34:56.00");
        assertThat(first.num(Cvexport.EXPORT_SEQUENCE_NUM)).isEqualByComparingTo("1");
        assertThat(f.output(DataSet.CUSTDATA_IMPORT)).isEqualTo(itemsOnly(f, DataSet.CUSTDATA, 332));
        assertThat(f.output(DataSet.ACCTDATA_IMPORT)).isEqualTo(itemsOnly(f, DataSet.ACCTDATA, 122));
        assertThat(f.output(DataSet.CARDXREF_IMPORT)).isEqualTo(itemsOnly(f, DataSet.CARDXREF, 36));
        assertThat(f.output(DataSet.CARDDATA_IMPORT)).isEqualTo(itemsOnly(f, DataSet.CARDDATA, 91));
        assertThat(f.output(DataSet.TRANSACT_IMPORT)).isEqualTo(itemsOnly(f, DataSet.TRANSACT, 330));
        assertThat(f.output(DataSet.IMPORT_ERRORS)).isEmpty();
    }

    /** The records in key order, with FILLER replaced by spaces. */
    private static List<String> itemsOnly(BatchFixture f, DataSet ds, int length) {
        return read(f.in, ds).stream().sorted()
                .map(r -> r.substring(0, length) + " ".repeat(r.length() - length)).toList();
    }

    private static List<String> read(Path in, DataSet ds) {
        return new RecordFiles(in, in).read(ds);
    }

    @Test
    void theJobStreamRunsOnTheSampleData() throws Exception {
        Path out = dir.resolve("out");
        Path in = Files.createDirectories(dir.resolve("in"));
        try (var files = Files.list(SAMPLE)) {
            for (Path p : files.toList()) {
                Files.copy(p, in.resolve(p.getFileName().toString()));
            }
        }
        Files.createFile(in.resolve("transact.txt"));
        int rc = BatchCli.run(new String[] {"POSTTRAN", "INTCALC", "TRANBKP", "COMBTRAN", "CREASTMT", "TRANREPT", "PRTCATBL",
                "--in", in.toString(), "--out", out.toString(), "--current-date", BatchFixture.CURRENT_DATE,
                "--parm", "INTCALC=2022071800", "--parm", "TRANREPT=2022-01-01,2022-12-31"}, System.out, System.err);
        assertThat(rc).isEqualTo(4); // POSTTRAN rejects some of the sample transactions
        long posted = Files.lines(out.resolve("transact.bkup.txt")).count();
        long rejected = Files.lines(out.resolve("dalyrejs.txt")).count();
        long input = Files.lines(in.resolve("dailytran.txt")).count();
        assertThat(Files.readString(out.resolve("RESULT-COMBTRAN.txt"))).isEqualTo("RC=0000\n");
        long interest = Files.lines(out.resolve("systran.txt")).count();
        assertThat(posted + rejected - interest).isEqualTo(input);
        assertThat(Files.lines(out.resolve("statemnt.ps.txt")).filter(l -> l.contains("END OF STATEMENT")).count()).isEqualTo(50);
        assertThat(Files.lines(out.resolve("tcatbalf.rept.txt")).count())
                .isEqualTo(Files.lines(out.resolve("tcatbal.txt")).count());
    }
}
