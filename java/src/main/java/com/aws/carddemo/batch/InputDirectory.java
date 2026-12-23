package com.aws.carddemo.batch;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Checks {@code --in} before the first job. {@link RecordFiles} takes a file it cannot find as a data set that
 * does not exist, and on the database the jobs would then use the data that is already there.
 */
final class InputDirectory {

    private static final int NAMES_SHOWN = 10;

    private final Path dir;
    private final List<String> names;

    private InputDirectory(Path dir, List<String> names) {
        this.dir = dir;
        this.names = names;
    }

    /** @throws IOException when the directory does not exist or cannot be opened */
    static InputDirectory open(Path dir) throws IOException {
        if (Files.notExists(dir)) {
            throw new IOException("--in " + dir + ": there is no such directory");
        }
        if (Files.exists(dir) && !Files.isDirectory(dir)) {
            throw new IOException("--in " + dir + ": this is not a directory");
        }
        try (Stream<Path> files = Files.list(dir)) {
            return new InputDirectory(dir, files.map(p -> p.getFileName().toString()).sorted().toList());
        } catch (IOException e) {
            throw new IOException("--in " + dir + ": cannot open the directory as user " + System.getProperty("user.name")
                    + " (it needs the permissions r and x)", e);
        }
    }

    /**
     * Checks the files for a run of jobs.
     *
     * @param load whether the data sets are loaded into the database, which takes no numbered generations
     * @return the files that no job reads, without hidden files and what an earlier run reported
     * @throws IOException when a data set cannot be read, or when there is none to load
     */
    List<String> check(boolean load) throws IOException {
        List<String> ignored = new ArrayList<>();
        boolean found = false;
        for (String name : names) {
            if (isDataSet(name, !load)) {
                found = true;
                Path file = dir.resolve(name);
                if (Files.isDirectory(file) || !Files.isReadable(file)) {
                    throw new IOException("--in " + dir + ": cannot read " + name + " as user " + System.getProperty("user.name"));
                }
            } else if (!name.startsWith(".") && !isReport(name)) {
                ignored.add(name);
            }
        }
        if (load && !found) {
            throw new IOException("--in " + dir + ": no data set to load, such as " + DataSet.DALYTRAN.fileName() + " ("
                    + (names.isEmpty() ? "the directory is empty" : "found only " + shown(names)) + ")");
        }
        return ignored;
    }

    static String shown(List<String> names) {
        String shown = String.join(", ", names.subList(0, Math.min(NAMES_SHOWN, names.size())));
        return names.size() > NAMES_SHOWN ? shown + " and " + (names.size() - NAMES_SHOWN) + " more" : shown;
    }

    private static boolean isDataSet(String name, boolean numbered) {
        return Stream.of(DataSet.values()).anyMatch(ds -> ds.fileName().equals(name)
                || numbered && ds.generation() && !Generation.of(ds, Map.of(name, Instant.EPOCH)).isEmpty());
    }

    private static boolean isReport(String name) {
        return name.matches("(SYSOUT|RESULT)-\\w+\\.txt");
    }
}
