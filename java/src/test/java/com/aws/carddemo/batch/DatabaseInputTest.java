package com.aws.carddemo.batch;

import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.db.JdbcRecordStore;
import com.aws.carddemo.db.TestDatabase;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code --db --in}: a daily file that is not found must not make POSTTRAN post the one in the database again. */
@Tag("db")
class DatabaseInputTest {

    @TempDir
    Path dir;
    private final DataSource dataSource = TestDatabase.dataSource();
    private Path in;
    private String printed;

    @BeforeEach
    void dataSets() throws IOException, SQLException {
        TestDatabase.reset(dataSource);
        in = Files.createDirectory(dir.resolve("in"));
    }

    private int run(Path in, String... jobs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream p = new PrintStream(out, true, StandardCharsets.UTF_8);
        String[] args = Stream.concat(Stream.of(jobs),
                Stream.of("--db", "--in", in.toString())).toArray(String[]::new);
        int rc = BatchCli.run(args, p, p);
        printed = out.toString(StandardCharsets.UTF_8);
        return rc;
    }

    private Map<DataSet, List<String>> contents() throws SQLException {
        Map<DataSet, List<String>> contents = new EnumMap<>(DataSet.class);
        try (Connection c = dataSource.getConnection()) {
            JdbcRecordStore store = new JdbcRecordStore(c);
            for (DataSet ds : DataSet.values()) {
                if (store.exists(ds)) {
                    contents.put(ds, store.read(ds));
                }
            }
        }
        return contents;
    }

    private int jobsRun() throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT count(*) FROM batch_job")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private void stops(Path in, String message) throws SQLException {
        Map<DataSet, List<String>> before = contents();
        int jobs = jobsRun();
        assertThat(run(in, "TRANBKP", "POSTTRAN")).isEqualTo(12);
        assertThat(printed).contains(message).doesNotContain("RC=");
        assertThat(contents()).isEqualTo(before);
        assertThat(jobsRun()).isEqualTo(jobs);
    }

    @Test
    void inputThatCannotBeLoadedStopsBeforeTheFirstJob() throws IOException, SQLException {
        stops(dir.resolve("missing"), "there is no such directory");
        stops(in, "no data set to load, such as dailytran.txt (the directory is empty)");

        Files.createFile(in.resolve("dailytrans.txt"));
        Files.createFile(in.resolve("transact.bkup.G0001V00.txt"));
        stops(in, "no data set to load, such as dailytran.txt (found only dailytrans.txt, transact.bkup.G0001V00.txt)");

        Path daily = Files.createFile(in.resolve("dailytran.txt"));
        Files.setPosixFilePermissions(daily, PosixFilePermissions.fromString("---------"));
        stops(in, "cannot read dailytran.txt as user");

        Files.setPosixFilePermissions(daily, PosixFilePermissions.fromString("rw-------"));
        Files.setPosixFilePermissions(in, PosixFilePermissions.fromString("---------"));
        try {
            stops(in, "cannot open the directory as user");
        } finally {
            Files.setPosixFilePermissions(in, PosixFilePermissions.fromString("rwx------"));
        }
    }

    @Test
    void aNewDailyFileIsPostedAndOtherFilesAreNamed() throws IOException, SQLException {
        String daily = InitialData.records(DataSet.DALYTRAN).getFirst();
        RecordFiles.write(in.resolve("dailytran.txt"), List.of(daily));
        Files.createFile(in.resolve("acctdat.txt"));
        assertThat(run(in, "TRANBKP", "POSTTRAN")).isZero();
        assertThat(printed).contains("ignored, not the name of a data set to load: acctdat.txt", "POSTTRAN RC=0000");
        assertThat(contents().get(DataSet.TRANSACT)).singleElement().asString().startsWith(daily.substring(0, 16));
    }
}
