package com.aws.carddemo.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.batch.Generation;
import com.aws.carddemo.batch.InitialData;
import com.aws.carddemo.batch.JobRun;
import com.aws.carddemo.batch.RecordFiles;
import com.aws.carddemo.batch.RecordStore;
import com.aws.carddemo.cics.Browse;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.MemoryFileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.UnaryOperator;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Needs a PostgreSQL database that may be emptied: CARDDEMO_DB_URL, CARDDEMO_DB_USER, CARDDEMO_DB_PASSWORD. */
@Tag("db")
class DatabaseTest {

    private static final CobolClock CLOCK = CobolClock.fixed("2022071812345678");

    private final DataSource dataSource = TestDatabase.dataSource();

    @BeforeEach
    void initialLoad() throws SQLException {
        TestDatabase.reset(dataSource);
    }

    private List<String> read(DataSet ds) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            return new JdbcRecordStore(c).read(ds);
        }
    }

    @Test
    void everyByteOfARecordComesBack() throws SQLException {
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < 350; i++) {
            all.append((char) (i % 256));
        }
        try (Connection c = dataSource.getConnection()) {
            JdbcRecordStore store = new JdbcRecordStore(c);
            store.write(DataSet.TRANSACT, List.of(all.toString()));
            store.write(DataSet.DALYTRAN, List.of(all.toString(), "\0".repeat(350)));
            assertThat(store.read(DataSet.TRANSACT)).containsExactly(all.toString());
            assertThat(store.read(DataSet.DALYTRAN)).containsExactly(all.toString(), "\0".repeat(350));
            assertThat(store.exists(DataSet.SYSTRAN)).isFalse();
            store.write(DataSet.SYSTRAN, List.of());
            assertThat(store.exists(DataSet.SYSTRAN)).isTrue();
            assertThat(store.read(DataSet.SYSTRAN)).isEmpty();
        }
    }

    @Test
    void theKeyFunctionOfTheSchemaMatchesTheProgramsForEveryCharacter() throws SQLException {
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < 256; i++) {
            all.append((char) i);
        }
        try (Connection c = dataSource.getConnection(); var s = c.prepareStatement("SELECT ebcdic(?)")) {
            s.setBytes(1, Tables.bytes(all.toString()));
            try (ResultSet rs = s.executeQuery()) {
                rs.next();
                assertThat(rs.getBytes(1)).isEqualTo(Tables.key(all.toString()));
            }
        }
    }

    @Test
    void columnsShowTheItemsOfTheRecord() throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            JdbcRecordStore store = new JdbcRecordStore(c);
            List<String> accounts = new ArrayList<>(InitialData.records(DataSet.ACCTDATA));
            Rec negative = Rec.of(Cvact01y.LAYOUT, accounts.getFirst());
            negative.num(Cvact01y.ACCT_CURR_BAL, new BigDecimal("-9999999999.99"));
            accounts.set(0, negative.raw());
            store.write(DataSet.ACCTDATA, accounts);
            int row = 0;
            try (ResultSet rs = s.executeQuery("SELECT * FROM account ORDER BY vsam_key")) {
                while (rs.next()) {
                    Rec r = Rec.of(Cvact01y.LAYOUT, accounts.get(row++));
                    for (var f : Cvact01y.LAYOUT.fields()) {
                        String column = f.name().toLowerCase().replace('-', '_');
                        if (f.numeric() && f.pic().scale() > 0) {
                            assertThat(rs.getBigDecimal(column)).as(f.name()).isEqualByComparingTo(r.num(f));
                        } else {
                            assertThat(rs.getString(column)).as(f.name()).isEqualTo(r.text(f).stripTrailing());
                        }
                    }
                }
            }
            assertThat(row).isEqualTo(50);
            try (ResultSet rs = s.executeQuery("SELECT tran_id, tran_amt FROM card_transaction")) {
                rs.next();
                assertThat(rs.getString(1)).isEmpty();
                assertThat(rs.getBigDecimal(2)).isNull();
            }
        }
    }

    /** The unit tests of the online programs use the memory version; the same commands must answer the same here. */
    @Test
    void fileControlAnswersLikeTheMemoryVersion() throws SQLException {
        Map<DataSet, IndexedFile> files = new EnumMap<>(DataSet.class);
        for (DataSet ds : List.of(DataSet.USRSEC, DataSet.CARDXREF)) {
            IndexedFile f = ds.newIndexedFile();
            f.load(InitialData.records(ds));
            files.put(ds, f);
        }
        FileControl memory = new MemoryFileControl(files::get);
        Random random = new Random(7);
        String alphabet = "aB9 \0Z{";
        try (Connection c = dataSource.getConnection()) {
            FileControl database = new JdbcFileControl(c);
            for (int i = 0; i < 1500; i++) {
                StringBuilder key = new StringBuilder("USER000");
                key.append(alphabet.charAt(random.nextInt(alphabet.length())));
                if (random.nextBoolean()) {
                    key.setCharAt(random.nextInt(8), alphabet.charAt(random.nextInt(alphabet.length())));
                }
                String k = key.toString();
                String record = k + String.format("%072d", i);
                String account = String.format("%011d", random.nextInt(53));
                String xref = String.format("%016d%09d%s%14s", random.nextInt(40), i, account, "");
                int command = random.nextInt(9);
                assertThat(answer(database, command, k, record, account, xref)).as("command %d %s", command, k)
                        .isEqualTo(answer(memory, command, k, record, account, xref));
            }
            database.syncpoint();
        }
        assertThat(read(DataSet.USRSEC)).isEqualTo(List.copyOf(files.get(DataSet.USRSEC).records().values()));
        assertThat(read(DataSet.CARDXREF)).isEqualTo(List.copyOf(files.get(DataSet.CARDXREF).records().values()));
    }

    private static List<Object> answer(FileControl f, int command, String key, String record, String account, String xref) {
        return switch (command) {
            case 0 -> List.of(f.write(CicsFile.USRSEC, record));
            case 1 -> List.of(f.readUpdate(CicsFile.USRSEC, key), f.rewrite(CicsFile.USRSEC, record));
            case 2 -> List.of(f.readUpdate(CicsFile.USRSEC, key), f.delete(CicsFile.USRSEC), f.delete(CicsFile.USRSEC));
            case 3 -> List.of(f.write(CicsFile.CCXREF, xref));
            case 4 -> List.of(f.read(CicsFile.CXACAIX, account), f.read(CicsFile.CCXREF, xref.substring(0, 16)));
            case 5 -> {
                f.rollback();
                yield List.of(f.read(CicsFile.USRSEC, key));
            }
            case 6 -> {
                f.syncpoint();
                yield List.of(f.rewrite(CicsFile.USRSEC, record));
            }
            default -> {
                Browse b = f.startBrowse(CicsFile.USRSEC, command == 7 ? key : "\u00ff".repeat(8));
                yield List.of(b.startResp(), b.readNext(), b.readNext(), b.readPrev(), b.readPrev(), b.readPrev(), b.readNext());
            }
        };
    }

    @Test
    void aRecordReadForUpdateIsKeptFromOtherTasksAlsoAfterAnotherWrite() throws SQLException {
        try (JdbcFileControl first = task(); JdbcFileControl second = task()) {
            String customer = first.readUpdate(CicsFile.CUSTDAT, "000000001").record();
            String account = first.readUpdate(CicsFile.ACCTDAT, "00000000001").record();
            first.rewrite(CicsFile.ACCTDAT, account.substring(0, 11) + "N" + account.substring(12));
            assertThat(second.read(CicsFile.ACCTDAT, "00000000001").record()).startsWith("00000000001N");
            assertThat(second.readUpdate(CicsFile.CUSTDAT, "000000001").resp()).isEqualTo(Resp.IOERR);
            assertThat(second.readUpdate(CicsFile.CUSTDAT, "000000002").resp()).isEqualTo(Resp.NORMAL);
            first.rollback();
            assertThat(second.readUpdate(CicsFile.CUSTDAT, "000000001").record()).isEqualTo(customer);
            assertThat(second.read(CicsFile.ACCTDAT, "00000000001").record()).startsWith("00000000001N");
        }
    }

    @Test
    void updatesWaitForARunningJob() throws SQLException {
        try (Connection job = dataSource.getConnection(); JdbcFileControl online = task()) {
            job.setAutoCommit(false);
            new JdbcRecordStore(job).lockFiles();
            assertThat(online.read(CicsFile.USRSEC, "USER0001").resp()).isEqualTo(Resp.NORMAL);
            assertThat(online.readUpdate(CicsFile.USRSEC, "USER0001").resp()).isEqualTo(Resp.IOERR);
            job.commit();
            online.syncpoint();
            assertThat(online.readUpdate(CicsFile.USRSEC, "USER0001").resp()).isEqualTo(Resp.NORMAL);
        }
    }

    private JdbcFileControl task() throws SQLException {
        Connection c = dataSource.getConnection();
        try (Statement s = c.createStatement()) {
            s.execute("SET lock_timeout = '100ms'");
        }
        return new JdbcFileControl(c);
    }

    /** On z/OS the updates a job made before it abended stay in the files. */
    @Test
    void updatesBeforeAnAbendStay() throws SQLException {
        List<String> daily = new ArrayList<>(InitialData.records(DataSet.DALYTRAN));
        daily = List.of(daily.get(0), daily.get(1), daily.get(0));
        try (Connection c = dataSource.getConnection()) {
            new JdbcRecordStore(c).write(DataSet.DALYTRAN, daily);
        }
        List<String> before = read(DataSet.ACCTDATA);
        JobRunner runner = new JobRunner(dataSource, CLOCK);
        assertThat(runner.run("POSTTRAN", null, UnaryOperator.identity()).sysout())
                .contains("ERROR OPENING TRANSACTION FILE", "NNNN0037");
        assertThat(read(DataSet.ACCTDATA)).isEqualTo(before);
        assertThat(read(DataSet.TRANSACT)).isEqualTo(InitialData.records(DataSet.TRANSACT));

        runner.run("TRANBKP", null, UnaryOperator.identity());
        JobRun run = runner.run("POSTTRAN", null, UnaryOperator.identity());
        assertThat(run.result()).isEqualTo("ABEND=U0999");
        assertThat(read(DataSet.TRANSACT)).hasSize(2);
        try (Connection c = dataSource.getConnection()) {
            assertThat(new JdbcRecordStore(c).exists(DataSet.DALYREJS)).isFalse();
        }
        assertThat(read(DataSet.ACCTDATA)).isNotEqualTo(before);
    }

    @Test
    void interestStopsAtAnAccountWithSeveralCards(@TempDir Path dir) throws SQLException {
        RecordStore files = new RecordFiles(dir, dir);
        for (DataSet ds : InitialData.DATA_SETS) {
            files.write(ds, InitialData.records(ds));
        }
        JobRunner runner = new JobRunner(dataSource, CLOCK);
        for (String job : List.of("TRANBKP", "POSTTRAN", "INTCALC")) {
            assertThat(runner.run(job, null, UnaryOperator.identity())).isEqualTo(JobRun.run(job, files, CLOCK, null));
        }
        List<String> cards = new ArrayList<>(files.read(DataSet.CARDXREF));
        cards.add("9999999999999999" + "000000003" + "00000000003" + " ".repeat(14));
        List<String> accounts = read(DataSet.ACCTDATA);
        List<String> interest = read(DataSet.SYSTRAN);
        files.write(DataSet.CARDXREF, cards);
        try (Connection c = dataSource.getConnection()) {
            new JdbcRecordStore(c).write(DataSet.CARDXREF, cards);
        }

        JobRun run = runner.run("INTCALC", null, UnaryOperator.identity());

        assertThat(run).isEqualTo(JobRun.run("INTCALC", files, CLOCK, null));
        assertThat(run.result()).isEqualTo("ABEND=U0999");
        assertThat(run.sysout()).contains("ERROR READING XREF FILE", "FILE STATUS IS: NNNN0002");
        List<String> after = read(DataSet.ACCTDATA);
        assertThat(after).isEqualTo(files.read(DataSet.ACCTDATA));
        assertThat(after.subList(0, 2)).doesNotContainAnyElementsOf(accounts.subList(0, 2));
        assertThat(after.subList(2, after.size())).isEqualTo(accounts.subList(2, accounts.size()));
        try (Connection c = dataSource.getConnection()) {
            for (RecordStore store : List.of(files, new JdbcRecordStore(c))) {
                assertThat(contents(store, DataSet.SYSTRAN)).isEqualTo(Map.of("systran.G0001V00.txt", interest));
            }
        }
    }

    /** The job stream on the database must write exactly what it writes from file to file, in every generation. */
    @Test
    void jobsWriteTheSameDataSetsAsFromFiles(@TempDir Path dir) throws SQLException {
        RecordStore files = new RecordFiles(dir, dir);
        for (DataSet ds : InitialData.DATA_SETS) {
            files.write(ds, InitialData.records(ds));
        }
        JobRunner runner = new JobRunner(dataSource, CLOCK);
        for (String job : List.of("COMBTRAN", "CREASTMT", "TRANREPT", "POSTTRAN", "TRANBKP", "COMBTRAN", "POSTTRAN", "INTCALC", "TRANBKP", "COMBTRAN",
                "CREASTMT", "TRANREPT", "PRTCATBL", "READACCT", "CBEXPORT", "CBIMPORT", "TRANREPT", "TRANREPT", "TRANREPT", "COMBTRAN")) {
            String parm = job.equals("TRANREPT") ? "2022-07-01,2022-07-31" : null;
            JobRun expected = JobRun.run(job, files, CLOCK, parm);
            assertThat(runner.run(job, parm, UnaryOperator.identity())).as(job).isEqualTo(expected);
            try (Connection c = dataSource.getConnection()) {
                JdbcRecordStore database = new JdbcRecordStore(c);
                for (DataSet ds : DataSet.values()) {
                    assertThat(database.exists(ds)).as(job + " " + ds).isEqualTo(files.exists(ds));
                    if (ds == DataSet.ACCTDATA_VBPS && files.exists(ds)) {
                        // Variable-length records: a file read back has them filled up with spaces.
                        assertThat(database.read(ds)).map(String::stripTrailing).isEqualTo(files.read(ds).stream().map(String::stripTrailing).toList());
                    } else if (files.exists(ds)) {
                        assertThat(database.read(ds)).as(job + " " + ds).isEqualTo(sorted(ds, files.read(ds)));
                    }
                    assertThat(contents(database, ds)).as(job + " " + ds).isEqualTo(contents(files, ds));
                }
            }
        }
        assertThat(files.read(DataSet.TRANREPT)).hasSizeGreaterThan(100);
        assertThat(files.generations(DataSet.TRANSACT_BKUP)).extracting(Generation::number).containsExactly(3, 4, 5, 6, 7);
        assertThat(files.generations(DataSet.TRANREPT)).hasSize(5);
    }

    private static Map<String, List<String>> contents(RecordStore store, DataSet ds) {
        Map<String, List<String>> contents = new LinkedHashMap<>();
        for (Generation g : ds.generation() ? store.generations(ds) : List.<Generation>of()) {
            contents.put(g.absoluteName(), store.read(ds, g));
        }
        return contents;
    }

    private static List<String> sorted(DataSet ds, List<String> records) {
        if (!Tables.NAMES.containsKey(ds)) {
            return records;
        }
        IndexedFile f = ds.newIndexedFile();
        f.load(records);
        return List.copyOf(f.records().values());
    }

    @Test
    void combtranWithoutABackupChangesNothing() throws SQLException {
        JobRunner runner = new JobRunner(dataSource, CLOCK);
        JobRun run = runner.run("COMBTRAN", null, UnaryOperator.identity());
        assertThat(run.result()).isEqualTo("JCL ERROR");
        assertThat(run.returnCode()).isEqualTo(16);
        assertThat(run.sysout()).contains("transact.bkup.txt");
        assertThat(read(DataSet.TRANSACT)).isEqualTo(InitialData.records(DataSet.TRANSACT));
        try (Connection c = dataSource.getConnection()) {
            assertThat(new JdbcRecordStore(c).generations(DataSet.TRANSACT_BKUP)).isEmpty();
        }
    }

    @Test
    void loadedFilesBecomeNewGenerations(@TempDir Path dir) throws SQLException {
        new JobRunner(dataSource, CLOCK).run("TRANBKP", null, UnaryOperator.identity());
        RecordFiles files = new RecordFiles(dir, dir);
        String record = "9".repeat(350);
        files.write(DataSet.TRANSACT_BKUP, List.of(record));
        Database.load(dataSource, files);
        try (Connection c = dataSource.getConnection()) {
            assertThat(contents(new JdbcRecordStore(c), DataSet.TRANSACT_BKUP)).isEqualTo(Map.of(
                    "transact.bkup.G0001V00.txt", InitialData.records(DataSet.TRANSACT), "transact.bkup.G0002V00.txt", List.of(record)));
        }
    }

    @Test
    void submittedJobsRunInOrderAndTheirOutcomeIsKept() throws SQLException {
        JobRunner runner = new JobRunner(dataSource, CLOCK);
        runner.submit("TRANREPT", "2022-01-01,2022-12-31");
        long missing = runner.submit("CBIMPORT", null);
        assertThat(runner.runNextSubmitted()).isTrue();
        assertThatThrownBy(runner::runNextSubmitted).hasMessageContaining("export.dat");
        assertThat(runner.runNextSubmitted()).isFalse();
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT string_agg(job_name || ' ' || result, ', ' ORDER BY job_number) FROM batch_job")) {
            rs.next();
            assertThat(rs.getString(1)).isEqualTo("TRANREPT RC=0000, CBIMPORT FAILED");
        }
        assertThat(missing).isPositive();
    }
}
