package com.aws.carddemo.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.aws.carddemo.CardDemoApplication;
import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.db.JdbcRecordStore;
import com.aws.carddemo.db.TestDatabase;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.record.Rec;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.HtmlUtils;

/** Drives the pages as a browser does: every key press submits all the fields of the form. */
@Tag("db")
@SpringBootTest(classes = CardDemoApplication.class)
@AutoConfigureMockMvc
class WebTest {

    private static final String CHANGED = "Record changed by some one else. Please review";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void initialLoad() throws Exception {
        TestDatabase.reset(dataSource);
    }

    private final class Browser {
        private final MockHttpSession session = new MockHttpSession();
        private String html;

        Browser() throws Exception {
            open("/");
        }

        MockHttpServletResponse open(String path) throws Exception {
            MockHttpServletResponse r = mvc.perform(get(path).session(session)).andReturn().getResponse();
            html = r.getContentAsString();
            return r;
        }

        Map<String, String> form() {
            Map<String, String> form = new LinkedHashMap<>();
            Matcher input = Pattern.compile("<input [^>]*>").matcher(html);
            while (input.find()) {
                form.put(attribute(input.group(), "name"), attribute(input.group(), "value"));
            }
            return form;
        }

        private String attribute(String tag, String name) {
            Matcher m = Pattern.compile(" " + name + "=\"([^\"]*)\"").matcher(tag);
            return m.find() ? HtmlUtils.htmlUnescape(m.group(1)) : "";
        }

        Browser press(String aid, String... fieldsAndValues) throws Exception {
            Map<String, String> form = form();
            for (int i = 0; i < fieldsAndValues.length; i += 2) {
                assertThat(form).containsKey(fieldsAndValues[i]);
                form.put(fieldsAndValues[i], fieldsAndValues[i + 1]);
            }
            return submit(aid, form);
        }

        Browser submit(String aid, Map<String, String> form) throws Exception {
            MockHttpServletRequestBuilder post = post("/").session(session).param("aid", aid);
            form.forEach(post::param);
            assertThat(mvc.perform(post).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/");
            open("/");
            return this;
        }

        Browser signOn(String user) throws Exception {
            return press("ENTER", "USERID", user, "PASSWD", "PASSWORD");
        }

        String shown(String field) {
            Matcher m = Pattern.compile("data-field=\"" + field + "\"[^>]*>([^<]*)<").matcher(html);
            return m.find() ? HtmlUtils.htmlUnescape(m.group(1)).stripTrailing() : "";
        }
    }

    private Rec account() throws Exception {
        try (Connection c = dataSource.getConnection()) {
            return Rec.of(Cvact01y.LAYOUT, new JdbcRecordStore(c).read(DataSet.ACCTDATA).getFirst());
        }
    }

    private void customerThatCoactupcAccepts() throws Exception {
        try (Connection c = dataSource.getConnection()) {
            JdbcRecordStore store = new JdbcRecordStore(c);
            List<String> customers = new ArrayList<>(store.read(DataSet.CUSTDATA));
            Rec r = Rec.of(Cvcus01y.LAYOUT, customers.getFirst());
            r.num(Cvcus01y.CUST_FICO_CREDIT_SCORE, 700);
            r.text(Cvcus01y.CUST_PHONE_NUM_1, "(908)555-0100");
            r.text(Cvcus01y.CUST_PHONE_NUM_2, "(908)555-0101");
            r.text(Cvcus01y.CUST_ADDR_ZIP, "27601");
            customers.set(0, r.raw());
            store.write(DataSet.CUSTDATA, customers);
        }
    }

    @Test
    void signOnChecksTheUserAndOpensTheMenuOfTheUserType() throws Exception {
        Browser b = new Browser();
        assertThat(b.press("ENTER").shown("ERRMSG")).isEqualTo("Please enter User ID ...");
        assertThat(b.press("ENTER", "USERID", "USER0001", "PASSWD", "wrong").shown("ERRMSG")).isEqualTo("Wrong Password. Try again ...");
        assertThat(b.signOn("user0001").shown("PGMNAME")).isEqualTo("COMEN01C");
        assertThat(new Browser().signOn("ADMIN001").shown("PGMNAME")).isEqualTo("COADM01C");
        b.press("PF3");
        assertThat(b.shown("PGMNAME")).isEqualTo("COSGN00C");
        b.press("PF3");
        assertThat(b.html).contains("Thank you for using CardDemo application");
        assertThat(b.press("ENTER").shown("PGMNAME")).isEqualTo("COSGN00C");
    }

    @Test
    void anUntouchedPasswordFieldSendsItsInitialValueAndAnErasedOneNothing() throws Exception {
        Browser b = new Browser();
        assertThat(b.form()).containsEntry("PASSWD", "________");
        assertThat(b.press("ENTER", "USERID", "USER0001").shown("ERRMSG")).isEqualTo("Wrong Password. Try again ...");
        assertThat(b.press("ENTER", "PASSWD", "").shown("ERRMSG")).isEqualTo("Please enter Password ...");
        assertThat(b.press("ENTER").shown("ERRMSG")).isEqualTo("Wrong Password. Try again ...");
        assertThat(b.press("ENTER", "USERID", "").shown("ERRMSG")).isEqualTo("Please enter User ID ...");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PASSWORD", "password", "________PASSWORD", "PASSWORD________", "___PASSWORD_____", "PASSWORD9"})
    void aPasswordTypedOverOrNextToTheInitialValueIsAccepted(String sent) throws Exception {
        assertThat(new Browser().press("ENTER", "USERID", "USER0001", "PASSWD", sent).shown("PGMNAME")).isEqualTo("COMEN01C");
    }

    @Test
    void aPaymentIsMadeOnceEvenWhenTheFormIsSentTwice() throws Exception {
        Browser b = new Browser().signOn("USER0001").press("ENTER", "OPTION", "10").press("ENTER", "ACTIDIN", "00000000001");
        assertThat(b.shown("CURBAL").strip()).isEqualTo("+0000000194.00");
        Map<String, String> form = b.form();
        form.put("CONFIRM", "Y");
        b.submit("ENTER", form);
        assertThat(b.shown("ERRMSG")).isEqualTo("Payment successful.  Your Transaction ID is 0000000000000001.");
        assertThat(account().num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo(BigDecimal.ZERO);
        b.submit("ENTER", form);
        assertThat(b.shown("ERRMSG")).isEqualTo("Payment successful.  Your Transaction ID is 0000000000000001.");
        try (Connection c = dataSource.getConnection()) {
            assertThat(new JdbcRecordStore(c).read(DataSet.TRANSACT)).hasSize(2);
        }
    }

    @Test
    void untouchedFieldsCountAsUnchanged() throws Exception {
        Browser b = new Browser().signOn("ADMIN001").press("ENTER", "OPTION", "3").press("ENTER", "USRIDIN", "USER0001");
        assertThat(b.press("PF5").shown("ERRMSG")).isEqualTo("Please modify to update ...");
        assertThat(b.press("PF5", "LNAME", "\u5c71\u7530").shown("ERRMSG")).startsWith("User USER0001 has been updated");
        try (Connection c = dataSource.getConnection()) {
            assertThat(new JdbcRecordStore(c).read(DataSet.USRSEC)).anySatisfy(u -> assertThat(u).startsWith("USER0001").contains("?? "));
        }
    }

    @Test
    void twoSessionsThatUpdateTheSameAccount() throws Exception {
        customerThatCoactupcAccepts();
        Browser[] users = {new Browser().signOn("USER0001"), new Browser().signOn("USER0002")};
        String[] limits = {"1111.00", "2222.00"};
        for (int i = 0; i < 2; i++) {
            users[i].press("ENTER", "OPTION", "2").press("ENTER", "ACCTSID", "00000000001").press("ENTER", "ACRDLIM", limits[i]);
            assertThat(users[i].shown("INFOMSG").strip()).isEqualTo("Changes validated.Press F5 to save");
        }
        assertThat(users[0].press("PF5").shown("INFOMSG").strip()).isEqualTo("Changes committed to database");
        assertThat(users[1].press("PF5").shown("ERRMSG")).isEqualTo(CHANGED);
        assertThat(account().num(Cvact01y.ACCT_CREDIT_LIMIT)).isEqualByComparingTo("1111.00");
    }

    @Test
    void twoSessionsThatUpdateTheSameCard() throws Exception {
        Browser[] users = {new Browser().signOn("USER0001"), new Browser().signOn("USER0002")};
        String[] names = {"ANNA ONE", "BERTA TWO"};
        for (int i = 0; i < 2; i++) {
            users[i].press("ENTER", "OPTION", "5").press("ENTER", "ACCTSID", "00000000050", "CARDSID", "0500024453765740")
                    .press("ENTER", "CRDNAME", names[i]);
            assertThat(users[i].shown("INFOMSG").strip()).isEqualTo("Changes validated.Press F5 to save");
        }
        assertThat(users[0].press("PF5").shown("INFOMSG").strip()).isEqualTo("Changes committed to database");
        assertThat(users[1].press("PF5").shown("ERRMSG")).isEqualTo(CHANGED);
        assertThat(users[1].form()).containsEntry("CRDNAME", "ANNA ONE");
    }

    @Test
    void anAbendIsShownAndTheApplicationGoesOn() throws Exception {
        Browser b = new Browser().signOn("USER0001").press("ENTER", "OPTION", "6").press("ENTER", "TRNIDIN", "9999999999999999");
        assertThat(b.html).contains("The transaction ended abnormally", "Transaction CT00 abend AEIP in program COTRN00C");
        assertThat(b.press("ENTER").signOn("USER0001").shown("PGMNAME")).isEqualTo("COMEN01C");
    }

    @Test
    void aReportFromTheScreenRunsAsAJob() throws Exception {
        assertThat(new Browser().open("/jobs").getStatus()).isEqualTo(403);
        assertThat(new Browser().open("/reports/tranrept").getStatus()).isEqualTo(403);
        Browser b = new Browser().signOn("USER0001").press("ENTER", "OPTION", "9").press("ENTER", "YEARLY", "X", "CONFIRM", "Y");
        assertThat(b.shown("ERRMSG")).isEqualTo("Yearly report submitted for printing ...");
        long end = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        do {
            Thread.sleep(100);
            b.open("/jobs");
        } while (!b.html.contains("RC=0000") && System.nanoTime() < end);
        assertThat(b.html).contains("TRANREPT", "RC=0000");
        assertThat(b.open("/jobs/1").getStatus()).isEqualTo(200);
        assertThat(b.html).contains("END OF EXECUTION OF PROGRAM CBTRN03C");
        MockHttpServletResponse report = b.open("/reports/tranrept");
        assertThat(report.getHeader("Content-Security-Policy")).startsWith("sandbox");
        assertThat(report.getStatus()).isEqualTo(200);
    }
}
