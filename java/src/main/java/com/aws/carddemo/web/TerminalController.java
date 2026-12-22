package com.aws.carddemo.web;

import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.Region;
import com.aws.carddemo.cics.Screen;
import com.aws.carddemo.db.JdbcFileControl;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Shows the screen of the user's terminal and runs a transaction for every key pressed. */
@Controller
class TerminalController {

    private final Region region;
    private final DataSource dataSource;

    TerminalController(Region region, DataSource dataSource) {
        this.region = region;
        this.dataSource = dataSource;
    }

    @GetMapping("/")
    String show(HttpSession session, Model model) throws SQLException {
        TerminalSession t = TerminalSession.of(session);
        synchronized (t) {
            if (!t.started()) {
                run(t, Aid.ENTER, Map.of());
            }
            model.addAttribute("view", ScreenView.of(t.terminal.screen()));
            model.addAttribute("abend", t.terminal.abend());
            model.addAttribute("screenId", t.screenId());
            model.addAttribute("signedOn", t.signedOn());
            return "terminal";
        }
    }

    @PostMapping("/")
    String press(@RequestParam Aid aid, @RequestParam String screen, @RequestParam Map<String, String> form, HttpServletRequest request)
            throws SQLException {
        TerminalSession t = TerminalSession.of(request.getSession());
        synchronized (t) {
            if (t.started() && t.screenId().equals(screen)) {
                boolean signedOn = t.signedOn();
                run(t, aid, typed(t.terminal.screen(), form));
                if (!signedOn && t.signedOn()) {
                    request.changeSessionId();
                }
            }
        }
        return "redirect:/";
    }

    private void run(TerminalSession t, Aid aid, Map<String, String> typed) throws SQLException {
        try (JdbcFileControl files = new JdbcFileControl(dataSource.getConnection())) {
            region.run(t.terminal, aid, typed, files);
        } finally {
            t.nextScreen();
        }
    }

    /** A browser sends every field, a terminal only those the user changed. */
    private static Map<String, String> typed(Screen screen, Map<String, String> form) {
        Map<String, String> typed = new LinkedHashMap<>();
        form.forEach((name, value) -> {
            Screen.Cell cell = screen.cell(name);
            if (cell != null && !cell.attribute().isProtected() && !cell.value().equals(value.stripTrailing())) {
                typed.put(name, inCodePage(ScreenView.entered(cell, value)));
            }
        });
        return typed;
    }

    /** Replaces characters that code page 037 does not have, or a user cannot type on a 3270. */
    private static String inCodePage(String s) {
        return s.replaceAll("[^\\x20-\\x7E\\xA0-\\xFF]", "?");
    }
}
