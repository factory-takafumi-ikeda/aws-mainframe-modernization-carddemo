package com.aws.carddemo.web;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.db.JdbcRecordStore;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/** What the operator sees of the batch jobs: their results, SYSOUT, and the printed output. */
@Controller
class JobController {

    private static final Map<String, DataSet> REPORTS = Map.of(
            "tranrept", DataSet.TRANREPT,
            "tcatbalf", DataSet.TCATBALF_REPT,
            "statement-text", DataSet.STATEMNT_PS,
            "statement-html", DataSet.STATEMNT_HTML);

    private final DataSource dataSource;

    JobController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @ModelAttribute
    void requireSignOn(HttpSession session) {
        TerminalSession t = TerminalSession.of(session);
        synchronized (t) {
            if (!t.signedOn()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sign on first");
            }
        }
    }

    @GetMapping("/jobs")
    String jobs(Model model) throws SQLException {
        model.addAttribute("jobs", JdbcClient.create(dataSource).sql("""
                SELECT job_number, job_name, parm, to_char(submitted_at, 'YYYY-MM-DD HH24:MI:SS') AS submitted,
                    CASE WHEN started_at IS NULL THEN 'WAITING' ELSE coalesce(result, 'RUNNING') END AS result
                FROM batch_job ORDER BY job_number DESC LIMIT 100""").query().listOfRows());
        try (Connection connection = dataSource.getConnection()) {
            JdbcRecordStore store = new JdbcRecordStore(connection);
            model.addAttribute("reports", REPORTS.entrySet().stream().filter(e -> store.exists(e.getValue())).map(Map.Entry::getKey).sorted().toList());
        }
        return "jobs";
    }

    @GetMapping("/jobs/{number}")
    String job(@PathVariable long number, Model model) {
        model.addAttribute("job", JdbcClient.create(dataSource).sql("SELECT job_number, job_name, result, sysout FROM batch_job WHERE job_number = ?")
                .param(number).query().listOfRows().stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "job";
    }

    @GetMapping("/reports/{name}")
    ResponseEntity<byte[]> report(@PathVariable String name) throws SQLException {
        DataSet ds = REPORTS.get(name);
        try (Connection connection = dataSource.getConnection()) {
            JdbcRecordStore store = new JdbcRecordStore(connection);
            if (ds == null || !store.exists(ds)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            List<String> records = store.read(ds);
            MediaType type = ds == DataSet.STATEMNT_HTML ? MediaType.TEXT_HTML : MediaType.TEXT_PLAIN;
            // CBSTM03A writes names into the statement without escaping them, so nothing in it may run.
            return ResponseEntity.ok()
                    .contentType(new MediaType(type, StandardCharsets.ISO_8859_1))
                    .header("Content-Security-Policy", "sandbox; default-src 'none'; style-src 'unsafe-inline'")
                    .body((String.join("\n", records) + "\n").replace('\0', ' ').getBytes(StandardCharsets.ISO_8859_1));
        }
    }
}
