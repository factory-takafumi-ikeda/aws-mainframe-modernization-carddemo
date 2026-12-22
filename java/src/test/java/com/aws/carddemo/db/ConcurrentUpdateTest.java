package com.aws.carddemo.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Programs;
import com.aws.carddemo.cics.Region;
import com.aws.carddemo.cics.Terminal;
import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact02y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.record.Rec;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Two terminals that change the same record: COACTUPC 9700-CHECK-CHANGE-IN-REC, COCRDUPC 9300-CHECK-CHANGE-IN-REC. */
@Tag("db")
class ConcurrentUpdateTest {

    private static final String ACCT = "00000000001";
    private static final String CARD = "0500024453765740";
    private static final String CARD_ACCT = "00000000050";
    private static final String CHANGED = "Record changed by some one else. Please review";
    private static final String SAVED = "Changes committed to database";

    private final DataSource dataSource = TestDatabase.dataSource();
    private final Region region = new Region(CobolClock.fixed("2022071812345678"), jcl -> { });

    private final class User {
        private final Terminal terminal = new Terminal();

        User start(String program) throws SQLException {
            Rec commarea = Rec.workingStorage(Cocom01y.LAYOUT);
            commarea.text(Cocom01y.CDEMO_FROM_TRANID, "CM00");
            commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, "COMEN01C");
            commarea.text(Cocom01y.CDEMO_USER_TYPE, "U");
            terminal.next(Programs.transactionOf(program), commarea.raw());
            return press(Aid.ENTER);
        }

        User press(Aid aid, String... fieldsAndValues) throws SQLException {
            Map<String, String> typed = new LinkedHashMap<>();
            for (int i = 0; i < fieldsAndValues.length; i += 2) {
                typed.put(fieldsAndValues[i], fieldsAndValues[i + 1]);
            }
            try (JdbcFileControl files = new JdbcFileControl(dataSource.getConnection())) {
                region.run(terminal, aid, typed, files);
            }
            return this;
        }

        String shown(String field) {
            return terminal.screen().cell(field).value();
        }
    }

    @BeforeEach
    void customerThatCoactupcAccepts() throws SQLException {
        TestDatabase.reset(dataSource);
        try (JdbcFileControl files = new JdbcFileControl(dataSource.getConnection())) {
            Rec r = Rec.of(Cvcus01y.LAYOUT, files.readUpdate(CicsFile.CUSTDAT, "000000001").record());
            r.num(Cvcus01y.CUST_FICO_CREDIT_SCORE, 700);
            r.text(Cvcus01y.CUST_PHONE_NUM_1, "(908)555-0100");
            r.text(Cvcus01y.CUST_PHONE_NUM_2, "(908)555-0101");
            r.text(Cvcus01y.CUST_ADDR_ZIP, "27601");
            files.rewrite(CicsFile.CUSTDAT, r.raw());
        }
    }

    private User account(String limit, String firstName) throws SQLException {
        User u = new User().start("COACTUPC").press(Aid.ENTER, "ACCTSID", ACCT)
                .press(Aid.ENTER, "ACRDLIM", limit, "ACSFNAM", firstName);
        assertThat(u.shown("INFOMSG")).isEqualTo("Changes validated.Press F5 to save");
        return u;
    }

    private User card(String name) throws SQLException {
        User u = new User().start("COCRDUPC").press(Aid.ENTER, "ACCTSID", CARD_ACCT, "CARDSID", CARD).press(Aid.ENTER, "CRDNAME", name);
        assertThat(u.shown("INFOMSG")).isEqualTo("Changes validated.Press F5 to save");
        return u;
    }

    private void accountHas(String limit, String firstName) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            FileControl files = new JdbcFileControl(c);
            assertThat(Rec.of(Cvact01y.LAYOUT, files.read(CicsFile.ACCTDAT, ACCT).record()).num(Cvact01y.ACCT_CREDIT_LIMIT))
                    .isEqualByComparingTo(limit);
            assertThat(Rec.of(Cvcus01y.LAYOUT, files.read(CicsFile.CUSTDAT, "000000001").record()).text(Cvcus01y.CUST_FIRST_NAME))
                    .startsWith(firstName + " ");
        }
    }

    private void cardHas(String name) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            assertThat(Rec.of(Cvact02y.LAYOUT, new JdbcFileControl(c).read(CicsFile.CARDDAT, CARD).record()).text(Cvact02y.CARD_EMBOSSED_NAME))
                    .startsWith(name + " ");
        }
    }

    @Test
    void theSecondUserToSaveAnAccountMustReviewIt() throws SQLException {
        User first = account("1111.00", "Anna");
        User second = account("2222.00", "Berta");
        assertThat(first.press(Aid.PF5).shown("INFOMSG")).isEqualTo(SAVED);
        second.press(Aid.PF5);
        assertThat(second.shown("ERRMSG")).isEqualTo(CHANGED);
        accountHas("1111.00", "Anna");
    }

    @Test
    void theSecondUserToSaveACardMustReviewIt() throws SQLException {
        User first = card("ANNA ONE");
        User second = card("BERTA TWO");
        assertThat(first.press(Aid.PF5).shown("INFOMSG")).isEqualTo(SAVED);
        second.press(Aid.PF5);
        assertThat(second.shown("ERRMSG")).isEqualTo(CHANGED);
        assertThat(second.shown("CRDNAME")).isEqualTo("ANNA ONE");
        cardHas("ANNA ONE");
    }

    @Test
    void onlyOneOfTwoUsersSavesAtTheSameMoment() throws Exception {
        for (int i = 0; i < 20; i++) {
            String a = "A" + (char) ('a' + i);
            String b = "B" + (char) ('a' + i);
            User winner = pressPf5Together(account((1000 + i) + ".00", a), account((2000 + i) + ".00", b), 0);
            accountHas((winner.shown("ACSFNAM").equals(a) ? 1000 + i : 2000 + i) + ".00", winner.shown("ACSFNAM"));

            winner = pressPf5Together(card(a.toUpperCase()), card(b.toUpperCase()), i);
            cardHas(winner.shown("CRDNAME"));
        }
    }

    /** Checks that one user saved and the other was told of the change; returns the one who saved. */
    private User pressPf5Together(User a, User b, int round) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            List<Future<User>> users = threads.invokeAll(List.of(() -> pressAt(start, a), () -> pressAt(start, b)));
            List<User> saved = List.of(users.get(0).get(), users.get(1).get()).stream().filter(u -> u.shown("INFOMSG").equals(SAVED)).toList();
            assertThat(saved).as("saved in round %d", round).hasSize(1);
            assertThat((saved.getFirst() == a ? b : a).shown("ERRMSG")).isEqualTo(CHANGED);
            return saved.getFirst();
        }
    }

    private static User pressAt(CyclicBarrier start, User u) throws Exception {
        start.await();
        return u.press(Aid.PF5);
    }
}
