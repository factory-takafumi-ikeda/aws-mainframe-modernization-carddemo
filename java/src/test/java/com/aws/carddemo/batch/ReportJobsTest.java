package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchFixture.account;
import static com.aws.carddemo.batch.BatchFixture.tcatbal;
import static com.aws.carddemo.batch.BatchFixture.transaction;
import static com.aws.carddemo.batch.BatchFixture.xref;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.record.Rec;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportJobsTest {

    private static final String CARD_1 = "1111111111111111";
    private static final String CARD_2 = "2222222222222222";

    @TempDir
    Path dir;
    private BatchFixture f;

    @BeforeEach
    void masterFiles() throws Exception {
        f = new BatchFixture(dir);
        f.write(DataSet.CARDXREF, xref(CARD_1, 1, 1), xref(CARD_2, 2, 2));
        f.write(DataSet.TRANTYPE, "01Purchase");
        f.write(DataSet.TRANCATG, "010001Regular Sales Draft");
    }

    private int run(String job, String parm) {
        BatchEnvironment env = f.env();
        int rc = Jobs.run(job, env, parm);
        env.flush();
        return rc;
    }

    private static List<String> starting(List<String> lines, String prefix) {
        return lines.stream().filter(l -> l.startsWith(prefix)).map(String::stripTrailing).toList();
    }

    private static String dots(String label, int n, String amount) {
        return label + ".".repeat(n) + amount;
    }

    @Test
    void reportAddsTheLastTransactionTwiceAndOmitsTheLastAccountTotal() throws Exception {
        f.write(DataSet.TRANSACT,
                transaction("0000000000000001", "-0.05", CARD_1, "2022-01-01"),
                transaction("0000000000000002", "1000.00", CARD_1, "2022-07-06"),
                transaction("0000000000000003", "10.10", CARD_2, "2022-03-01"),
                transaction("0000000000000004", "99.00", CARD_1, "2022-07-07"));
        assertThat(run("TRANREPT", null)).isZero();

        List<String> report = f.output(DataSet.TRANREPT);
        assertThat(report).allSatisfy(l -> assertThat(l).hasSize(133));
        assertThat(report.get(4)).isEqualTo("0000000000000001 00000000001 01-Purchase        "
                + "0001-Regular Sales Draft           POS TERM      -           .05" + " ".repeat(21));
        assertThat(starting(report, "Account Total")).containsExactly(dots("Account Total", 84, "+        999.95"));
        assertThat(starting(report, "Page Total")).containsExactly(dots("Page Total ", 86, "+      1,020.15"));
        assertThat(starting(report, "Grand Total")).containsExactly(dots("Grand Total", 86, "+      1,020.15"));
        assertThat(starting(report, "0000000000000004")).isEmpty();
        assertThat(f.output(DataSet.TRANSACT_BKUP)).hasSize(4);
    }

    /** SORT takes its dates from the JCL and CBTRN03C from DATEPARM. */
    @Test
    void theDateParameterDoesNotChangeTheSelection() throws Exception {
        f.write(DataSet.TRANSACT,
                transaction("0000000000000001", "1.00", CARD_1, "2022-02-01"),
                transaction("0000000000000002", "2.00", CARD_1, "2022-06-01"),
                transaction("0000000000000003", "4.00", CARD_2, "2022-02-01"),
                transaction("0000000000000004", "8.00", CARD_2, "2022-08-01"));
        f.write(DataSet.DATEPARM, "2022-02-01 2022-12-31");
        run("TRANREPT", null);
        assertThat(f.output(DataSet.TRANSACT_DALY)).hasSize(3);
        assertThat(starting(f.output(DataSet.TRANREPT), "Grand Total")).containsExactly(dots("Grand Total", 86, "+         11.00"));
        assertThat(f.output(DataSet.TRANREPT).getFirst().stripTrailing()).endsWith("Date Range: 2022-02-01 to 2022-12-31");

        f.write(DataSet.DATEPARM, "2022-02-01 2022-02-28");
        run("TRANREPT", null);
        assertThat(f.output(DataSet.TRANSACT_DALY)).hasSize(3);
        assertThat(f.output(DataSet.TRANREPT)).hasSize(5);
        assertThat(starting(f.output(DataSet.TRANREPT), "Grand Total")).isEmpty();

        run("TRANREPT", "2022-08-01,2022-08-31");
        assertThat(f.output(DataSet.TRANSACT_DALY)).hasSize(1);
        assertThat(starting(f.output(DataSet.TRANREPT), "Grand Total")).containsExactly(dots("Grand Total", 86, "+         16.00"));
        assertThat(f.out.resolve(DataSet.DATEPARM.fileName())).doesNotExist();
    }

    @Test
    void totalsLoseHighOrderDigitsAndZeroTotalsAreBlank() throws Exception {
        f.write(DataSet.TRANSACT,
                transaction("0000000000000001", "999999999.99", CARD_1, "2022-01-01"),
                transaction("0000000000000002", "0.01", CARD_1, "2022-01-01"),
                transaction("0000000000000003", "0.00", CARD_2, "2022-01-01"));
        run("TRANREPT", null);
        List<String> report = f.output(DataSet.TRANREPT);
        assertThat(starting(report, "Account Total")).containsExactly(dots("Account Total", 84, ""));
        assertThat(starting(report, "Grand Total")).containsExactly(dots("Grand Total", 86, ""));
    }

    @Test
    void aTransactionOutsideTheDatesEndsTheProgramWithoutTotals() throws Exception {
        f.write(DataSet.TRANSACT_DALY,
                transaction("0000000000000001", "1.00", CARD_1, "2022-01-01"),
                transaction("0000000000000002", "2.00", CARD_1, "2023-01-01"),
                transaction("0000000000000003", "3.00", CARD_1, "2022-01-01"));
        f.write(DataSet.DATEPARM, "2022-01-01 2022-07-06");
        BatchEnvironment env = f.env();
        new Cbtrn03c().run(env, null);
        env.flush();
        List<String> report = f.output(DataSet.TRANREPT);
        assertThat(report).hasSize(5);
        assertThat(report.getLast()).startsWith("0000000000000001");
    }

    @Test
    void pageTotalsAreWrittenWhenTheLineCounterReachesAMultipleOfTwenty() throws Exception {
        String[] records = new String[40];
        for (int i = 0; i < records.length; i++) {
            records[i] = transaction(String.format("%016d", i + 1), "1.00", CARD_1, "2022-01-01");
        }
        f.write(DataSet.TRANSACT, records);
        run("TRANREPT", "2022-01-01,2022-01-31");
        List<String> report = f.output(DataSet.TRANREPT);
        // 4 header lines and 16 details, then 2 total lines, 4 header lines and 14 details per page;
        // the last page holds 10 details and the last amount once more
        assertThat(starting(report, "Page Total")).containsExactly(
                dots("Page Total ", 86, "+         16.00"),
                dots("Page Total ", 86, "+         14.00"),
                dots("Page Total ", 86, "+         11.00"));
        assertThat(starting(report, "Grand Total")).containsExactly(dots("Grand Total", 86, "+         41.00"));
        assertThat(report.getFirst().stripTrailing()).endsWith("Date Range: 2022-01-01 to 2022-01-31");
    }

    @Test
    void anUnknownCardEndsTheReportWithAnAbend() throws Exception {
        f.write(DataSet.TRANSACT, transaction("0000000000000001", "1.00", "9999999999999999", "2022-01-01"));
        assertThatThrownBy(() -> run("TRANREPT", null)).isInstanceOf(AbendException.class);
        assertThat(f.sysout()).contains("INVALID CARD NUMBER : 9999999999999999", "FILE STATUS IS: NNNN0023");
    }

    @Test
    void categoryBalancesArePrintedWithoutSign() throws Exception {
        f.write(DataSet.TCATBAL,
                tcatbal(1, "02", 1, "0.05"),
                tcatbal(1, "01", 2, "-1234567.89"),
                tcatbal(1, "01", 1, "999999999.99"));
        run("PRTCATBL", null);
        assertThat(f.output(DataSet.TCATBALF_REPT)).containsExactly(
                "00000000001 01 0001 999999999.99        ",
                "00000000001 01 0002 001234567.89        ",
                "00000000001 02 0001 000000000.05        ");
    }

    private void customers() throws Exception {
        f.write(DataSet.CUSTDATA, customer(1, "Mary Ann", "", "Smith", "12 Main St"), customer(2, "Bob", "Q", "Jones", ""));
        f.write(DataSet.ACCTDATA,
                account(1, "-1234567890.12", "0", "0", "0", "2025-05-20", ""),
                account(2, "0.05", "0", "0", "0", "2025-05-20", ""));
    }

    private static String customer(int id, String first, String middle, String last, String line1) {
        Rec r = Rec.workingStorage(Cvcus01y.LAYOUT);
        r.num(Cvcus01y.CUST_ID, id);
        r.text(Cvcus01y.CUST_FIRST_NAME, first);
        r.text(Cvcus01y.CUST_MIDDLE_NAME, middle);
        r.text(Cvcus01y.CUST_LAST_NAME, last);
        r.text(Cvcus01y.CUST_ADDR_LINE_1, line1);
        r.text(Cvcus01y.CUST_ADDR_LINE_3, "New York");
        r.text(Cvcus01y.CUST_ADDR_STATE_CD, "NY");
        r.text(Cvcus01y.CUST_ADDR_COUNTRY_CD, "USA");
        r.text(Cvcus01y.CUST_ADDR_ZIP, "10001");
        r.num(Cvcus01y.CUST_FICO_CREDIT_SCORE, 7);
        return r.raw();
    }

    @Test
    void statementsShowEveryCardAndCutNamesAtTheFirstSpace() throws Exception {
        customers();
        f.write(DataSet.TRANSACT,
                transaction("0000000000000002", "-12.34", CARD_1, "2022-01-01"),
                transaction("0000000000000001", "0.05", CARD_1, "2022-01-01"));
        assertThat(run("CREASTMT", null)).isZero();
        List<String> ps = f.output(DataSet.STATEMNT_PS).stream().map(String::stripTrailing).toList();
        assertThat(ps.get(1)).isEqualTo("Mary  Smith");
        assertThat(ps.get(4)).isEqualTo("New NY USA 10001");
        assertThat(ps.get(8)).isEqualTo("Account ID         :00000000001");
        // ST-CURR-BAL has nine integer digits
        assertThat(ps.get(9)).isEqualTo("Current Balance    :234567890.12-");
        assertThat(ps.get(10)).isEqualTo("FICO Score         :007");
        assertThat(ps.get(16)).isEqualTo("0000000000000001 " + "Test purchase" + " ".repeat(36) + "$         .05");
        assertThat(ps.get(17)).isEqualTo("0000000000000002 " + "Test purchase" + " ".repeat(36) + "$       12.34-");
        assertThat(ps.get(19)).isEqualTo("Total EXP:" + " ".repeat(56) + "$       12.29-");
        assertThat(ps.get(22)).isEqualTo("Bob Q Jones");
        assertThat(ps.get(30)).isEqualTo("Current Balance    :000000000.05");
        assertThat(ps).hasSize(21 + 19);

        List<String> html = f.output(DataSet.STATEMNT_HTML).stream().map(String::stripTrailing).toList();
        assertThat(html).contains("<h3>Statement for Account Number: 00000000001         </h3>",
                "<p style=\"font-size:16px\">Mary  </p>", "<p>12 Main St  </p>", "<p>Test purchase" + " ".repeat(36) + "</p>",
                "<p>       12.34-</p>");
    }

    @Test
    void statementsHaveNoLimitOnCardsOrTransactions() throws Exception {
        customers();
        String[] xrefs = new String[60];
        String[] records = new String[60 * 12];
        for (int c = 0; c < 60; c++) {
            String card = String.format("%016d", 1000 + c);
            xrefs[c] = xref(card, 1 + c % 2, 1 + c % 2);
            for (int t = 0; t < 12; t++) {
                records[c * 12 + t] = transaction(String.format("%016d", c * 12 + t), "1.01", card, "2022-01-01");
            }
        }
        f.write(DataSet.CARDXREF, xrefs);
        f.write(DataSet.TRANSACT, records);
        run("CREASTMT", null);
        assertThat(starting(f.output(DataSet.STATEMNT_PS), "Total EXP:"))
                .hasSize(60).containsOnly("Total EXP:" + " ".repeat(56) + "$       12.12");
    }

    @Test
    void statementsAbendWithoutTransactions() throws Exception {
        customers();
        f.write(DataSet.TRANSACT);
        assertThatThrownBy(() -> run("CREASTMT", null)).isInstanceOf(AbendException.class);
    }

    /** DISP=(NEW,CATLG,DELETE): only the abended step loses its data sets, and an older generation stays. */
    @Test
    void anAbendDeletesTheNewDataSetsOfTheStep() throws Exception {
        customers();
        f.write(DataSet.TRANSACT, transaction("0000000000000001", "1.00", CARD_1, "2022-01-01"));
        BatchEnvironment env = f.env();
        Jobs.run("CREASTMT", env, null);
        Jobs.run("TRANREPT", env, null);
        env.flush();
        List<String> report = f.output(DataSet.TRANREPT);
        env.define(DataSet.CARDXREF);
        assertThatThrownBy(() -> Jobs.run("TRANREPT", env, "2022-01-01,2022-01-31")).isInstanceOf(AbendException.class);
        env.define(DataSet.TRANSACT);
        assertThatThrownBy(() -> Jobs.run("CREASTMT", env, null)).isInstanceOf(AbendException.class);
        env.flush();
        assertThat(f.output(DataSet.TRANREPT)).isEqualTo(report);
        assertThat(f.output(DataSet.TRXFL)).isEmpty();
        assertThat(f.out.resolve(DataSet.STATEMNT_PS.fileName())).doesNotExist();
        assertThat(f.out.resolve(DataSet.STATEMNT_HTML.fileName())).doesNotExist();
    }

    @Test
    void combtranSkipsDuplicatesAndStopsAtTheFourth() throws Exception {
        String[] t = new String[5];
        for (int i = 0; i < t.length; i++) {
            t[i] = transaction("000000000000000" + i, "1.00", CARD_1, "2022-01-01");
        }
        f.write(DataSet.TRANSACT, t[0]);
        f.write(DataSet.TRANSACT_BKUP, t[0], t[1]);
        f.write(DataSet.SYSTRAN, t[2]);
        assertThat(run("COMBTRAN", null)).isEqualTo(8);
        assertThat(f.output(DataSet.TRANSACT)).containsExactly(t[0], t[1], t[2]);

        f.write(DataSet.TRANSACT, t[0], t[1], t[2], t[3]);
        f.write(DataSet.TRANSACT_BKUP, t);
        assertThat(run("COMBTRAN", null)).isEqualTo(12);
        assertThat(f.output(DataSet.TRANSACT)).hasSize(4);
    }
}
