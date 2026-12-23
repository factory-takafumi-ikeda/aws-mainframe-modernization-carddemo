package com.aws.carddemo.online;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.batch.RecordFiles;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.MemoryFileControl;
import com.aws.carddemo.cics.Programs;
import com.aws.carddemo.cics.Region;
import com.aws.carddemo.cics.Screen;
import com.aws.carddemo.cics.Terminal;
import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Runs online programs from a file of key presses, on the same code as the web screens:
 *
 * <pre>
 * carddemo-online PROGRAM --in DIR --out DIR --cases CASES.tsv [--current-date YYYYMMDDHHMMSSss]
 * </pre>
 *
 * A line of CASES.tsv is one key press: {@code caseId TAB AID=ENTER TAB FIELD=value ...}.
 * Consecutive lines with the same case ID are one conversation; each case starts from the data
 * in {@code --in} with PROGRAM freshly entered from its menu. One line per key press goes to
 * {@code results.tsv}; the records a case added or changed go to {@code cases/<caseId>/}.
 */
public final class OnlineCli {

    private record Step(String caseId, Aid aid, Map<String, String> typed) {
    }

    private final String program;
    private final Path outDir;
    private final CobolClock clock;
    private final Map<DataSet, List<String>> initial = new EnumMap<>(DataSet.class);

    private OnlineCli(String program, Path in, Path outDir, CobolClock clock) {
        this.program = program;
        this.outDir = outDir;
        this.clock = clock;
        for (CicsFile f : CicsFile.values()) {
            DataSet ds = f.dataSet();
            Path p = in.resolve(ds.fileName());
            if (Files.exists(p)) {
                initial.put(ds, RecordFiles.read(p, ds.recordLength()));
            } else {
                initial.put(ds, ds == DataSet.USRSEC ? InitialUsers.records() : List.of());
            }
        }
    }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        String program = null;
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            if (!args[i].startsWith("--")) {
                program = args[i].toUpperCase();
            } else if (i + 1 < args.length) {
                options.put(args[i], args[++i]);
            }
        }
        if (program == null || !options.keySet().containsAll(List.of("--in", "--out", "--cases"))) {
            err.println("usage: carddemo-online PROGRAM --in DIR --out DIR --cases CASES.tsv [--current-date YYYYMMDDHHMMSSss]");
            return 8;
        }
        try {
            String date = options.get("--current-date");
            OnlineCli cli = new OnlineCli(program, Path.of(options.get("--in")), Path.of(options.get("--out")),
                    date == null ? CobolClock.system() : CobolClock.fixed(date));
            int cases = cli.runCases(parse(Path.of(options.get("--cases"))));
            out.println(program + " cases=" + cases);
            return 0;
        } catch (IllegalArgumentException | IOException | UncheckedIOException e) {
            err.println(e.getMessage());
            return 8;
        }
    }

    private static List<Step> parse(Path cases) throws IOException {
        List<Step> steps = new ArrayList<>();
        int lineNumber = 0;
        for (String raw : Files.readAllLines(cases, StandardCharsets.UTF_8)) {
            lineNumber++;
            String line = raw.endsWith("\r") ? raw.substring(0, raw.length() - 1) : raw;
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] columns = line.split("\t", -1);
            String caseId = columns[0].strip();
            if (caseId.isEmpty() || !caseId.matches("[\\w.-]+")) {
                throw new IllegalArgumentException("line " + lineNumber + ": case ID may only have letters, digits, '_', '-' and '.'");
            }
            Aid aid = Aid.ENTER;
            Map<String, String> typed = new LinkedHashMap<>();
            for (int i = 1; i < columns.length; i++) {
                if (columns[i].isEmpty()) {
                    continue;
                }
                int eq = columns[i].indexOf('=');
                if (eq <= 0) {
                    throw new IllegalArgumentException("line " + lineNumber + ": expected FIELD=value but found '" + columns[i] + "'");
                }
                String name = columns[i].substring(0, eq).strip().toUpperCase();
                String value = columns[i].substring(eq + 1);
                if (name.equals("AID")) {
                    aid = Aid.valueOf(value.strip().toUpperCase());
                } else {
                    typed.put(name, value);
                }
            }
            steps.add(new Step(caseId, aid, typed));
        }
        return steps;
    }

    private int runCases(List<Step> steps) throws IOException {
        Files.createDirectories(outDir);
        StringBuilder results = new StringBuilder();
        int cases = 0;
        for (int i = 0; i < steps.size();) {
            int end = i;
            while (end < steps.size() && steps.get(end).caseId().equals(steps.get(i).caseId())) {
                end++;
            }
            runCase(steps.subList(i, end), results);
            cases++;
            i = end;
        }
        Files.writeString(outDir.resolve("results.tsv"), results, StandardCharsets.UTF_8);
        return cases;
    }

    private void runCase(List<Step> steps, StringBuilder results) throws IOException {
        Map<DataSet, IndexedFile> files = new EnumMap<>(DataSet.class);
        initial.forEach((ds, records) -> {
            IndexedFile f = ds.newIndexedFile();
            f.load(records);
            files.put(ds, f);
        });
        List<String> jobs = new ArrayList<>();
        Region region = new Region(clock, jobs::addAll);
        MemoryFileControl fileControl = new MemoryFileControl(files::get);
        Terminal terminal = new Terminal();
        terminal.next(Programs.transactionOf(program), commareaFromMenu(program));
        region.run(terminal, Aid.ENTER, Map.of(), fileControl);
        int number = 0;
        for (Step step : steps) {
            number++;
            for (String field : step.typed().keySet()) {
                Screen.Cell cell = terminal.screen().cell(field);
                if (cell == null || cell.attribute().isProtected()) {
                    throw new IllegalArgumentException("case " + step.caseId() + " step " + number + ": "
                            + field + (cell == null ? " is not a field of " : " is protected on ") + describe(terminal));
                }
            }
            region.run(terminal, step.aid(), step.typed(), fileControl);
            results.append(result(step.caseId(), number, terminal)).append('\n');
        }
        writeChanges(steps.getFirst().caseId(), files, jobs);
    }

    /** The COMMAREA a menu passes when the user selects the program; none for the sign-on screen. */
    private static String commareaFromMenu(String program) {
        if (program.equals("COSGN00C")) {
            return null;
        }
        boolean admin = program.equals("COADM01C") || program.startsWith("COUSR");
        boolean menu = program.equals("COADM01C") || program.equals("COMEN01C");
        String from = menu ? "COSGN00C" : admin ? "COADM01C" : "COMEN01C";
        Rec commarea = Rec.workingStorage(Cocom01y.LAYOUT);
        commarea.text(Cocom01y.CDEMO_FROM_TRANID, Programs.transactionOf(from));
        commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, from);
        commarea.text(Cocom01y.CDEMO_USER_ID, admin ? "ADMIN001" : "USER0001");
        commarea.text(Cocom01y.CDEMO_USER_TYPE, admin ? "A" : "U");
        return commarea.raw();
    }

    private static String describe(Terminal terminal) {
        return terminal.screen().map() == null ? "a text screen" : terminal.screen().map().map();
    }

    private static String result(String caseId, int number, Terminal terminal) {
        Screen screen = terminal.screen();
        StringJoiner row = new StringJoiner("\t").add(caseId).add("STEP=" + number);
        if (terminal.nextTransid() != null) {
            row.add("PROGRAM=" + Programs.programOf(terminal.nextTransid()));
        }
        if (screen.map() == null) {
            return row.add("TEXT=" + screen.text().replace('\0', ' ').stripTrailing()).toString();
        }
        row.add("MAP=" + screen.map().map()).add("CURSOR=" + (screen.cursorField() == null ? "" : screen.cursorField()));
        screen.cells().forEach((name, cell) -> row.add(name + "=" + cell.value()));
        return row.toString();
    }

    private void writeChanges(String caseId, Map<DataSet, IndexedFile> files, List<String> jobs) throws IOException {
        Path dir = outDir.resolve("cases").resolve(caseId);
        deleteOld(dir);
        for (Map.Entry<DataSet, IndexedFile> e : files.entrySet()) {
            DataSet ds = e.getKey();
            IndexedFile before = ds.newIndexedFile();
            before.load(initial.get(ds));
            IndexedFile after = e.getValue();
            writeIfAny(dir, ds.fileName(), after.records().values().stream()
                    .filter(r -> !r.equals(before.read(after.keyOf(r)).orElse(null))).toList());
            writeIfAny(dir, ds.fileName().replace(".txt", ".deleted.txt"), before.records().values().stream()
                    .filter(r -> after.read(before.keyOf(r)).isEmpty()).toList());
        }
        writeIfAny(dir, "jobs.txt", jobs);
    }

    private static void writeIfAny(Path dir, String name, List<String> records) throws IOException {
        if (!records.isEmpty()) {
            Files.createDirectories(dir);
            RecordFiles.write(dir.resolve(name), records);
        }
    }

    private static void deleteOld(Path dir) throws IOException {
        if (Files.isDirectory(dir)) {
            try (var old = Files.newDirectoryStream(dir, "*.txt")) {
                for (Path p : old) {
                    Files.delete(p);
                }
            }
        }
    }
}
