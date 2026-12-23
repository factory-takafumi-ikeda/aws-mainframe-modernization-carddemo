package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchFixture.account;
import static com.aws.carddemo.batch.BatchFixture.discgrp;
import static com.aws.carddemo.batch.BatchFixture.tcatbal;
import static com.aws.carddemo.batch.BatchFixture.xref;
import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Cbact04cTest {

    @TempDir
    Path dir;

    @Test
    void interestIsTruncatedAndTheLastAccountIsNeverUpdated() throws Exception {
        BatchFixture f = new BatchFixture(dir);
        f.write(DataSet.ACCTDATA,
                account(1, "1000.00", "5000", "10.00", "-5.00", "2025-05-20", "A000000000"),
                account(2, "500.00", "5000", "7.00", "-3.00", "2025-05-20", "UNKNOWN"));
        f.write(DataSet.CARDXREF, xref("1111111111111111", 1, 1), xref("2222222222222222", 2, 2));
        f.write(DataSet.DISCGRP,
                discgrp("A000000000", "01", 1, "15.00"),
                discgrp("A000000000", "01", 2, "0"),
                discgrp("A000000000", "02", 1, "99.99"),
                discgrp("DEFAULT", "01", 1, "25.00"));
        f.write(DataSet.TCATBAL,
                tcatbal(1, "01", 1, "100.01"),   // 100.01 * 15 / 1200 = 1.250125 -> 1.25
                tcatbal(1, "01", 2, "999.99"),   // rate 0: no interest transaction
                tcatbal(1, "02", 1, "-100.01"),  // -100.01 * 99.99 / 1200 = -8.33333... -> -8.33
                tcatbal(2, "01", 1, "48.00"));   // DEFAULT group: 48 * 25 / 1200 = 1.00
        BatchEnvironment env = f.env();
        new Cbact04c().run(env, "2022071800");
        env.flush();

        List<String> tx = f.output(DataSet.SYSTRAN);
        assertThat(tx).hasSize(3);
        Rec t1 = Rec.of(Cvtra05y.LAYOUT, tx.get(0));
        assertThat(t1.text(Cvtra05y.TRAN_ID)).isEqualTo("2022071800000001");
        assertThat(t1.num(Cvtra05y.TRAN_AMT)).isEqualByComparingTo("1.25");
        assertThat(t1.text(Cvtra05y.TRAN_CAT_CD)).isEqualTo("0005");
        assertThat(t1.text(Cvtra05y.TRAN_DESC).stripTrailing()).isEqualTo("Int. for a/c 00000000001");
        assertThat(t1.text(Cvtra05y.TRAN_CARD_NUM)).isEqualTo("1111111111111111");
        assertThat(t1.text(Cvtra05y.TRAN_ORIG_TS)).isEqualTo("2022-07-18-12.34.56.780000");
        assertThat(tx.get(0).substring(330)).isBlank();
        assertThat(Rec.of(Cvtra05y.LAYOUT, tx.get(1)).num(Cvtra05y.TRAN_AMT)).isEqualByComparingTo("-8.33");
        assertThat(Rec.of(Cvtra05y.LAYOUT, tx.get(2)).num(Cvtra05y.TRAN_AMT)).isEqualByComparingTo("1.00");
        assertThat(f.sysout()).contains("DISCLOSURE GROUP RECORD MISSING", "TRY WITH DEFAULT GROUP CODE");

        List<String> accounts = f.output(DataSet.ACCTDATA);
        Rec a1 = Rec.of(Cvact01y.LAYOUT, accounts.get(0));
        assertThat(a1.num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("992.92");
        assertThat(a1.num(Cvact01y.ACCT_CURR_CYC_CREDIT)).isZero();
        assertThat(a1.num(Cvact01y.ACCT_CURR_CYC_DEBIT)).isZero();
        Rec a2 = Rec.of(Cvact01y.LAYOUT, accounts.get(1));
        assertThat(a2.num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("500.00");
        assertThat(a2.num(Cvact01y.ACCT_CURR_CYC_CREDIT)).isEqualByComparingTo("7.00");
    }

    @Test
    void anAccountWithSeveralCardsAbendsAfterTheAccountsBeforeIt() throws Exception {
        BatchFixture f = new BatchFixture(dir);
        String third = account(3, "300.00", "5000", "3.00", "-3.00", "2025-05-20", "A000000000");
        f.write(DataSet.ACCTDATA,
                account(1, "100.00", "5000", "1.00", "-1.00", "2025-05-20", "A000000000"),
                account(2, "200.00", "5000", "2.00", "-2.00", "2025-05-20", "A000000000"),
                third);
        f.write(DataSet.CARDXREF, xref("1111111111111111", 1, 1), xref("2222222222222222", 2, 2),
                xref("3333333333333333", 3, 3), xref("3333333333333334", 3, 3));
        f.write(DataSet.DISCGRP, discgrp("A000000000", "01", 1, "12.00"));
        f.write(DataSet.TCATBAL, tcatbal(1, "01", 1, "100.00"), tcatbal(2, "01", 1, "200.00"), tcatbal(3, "01", 1, "300.00"));

        JobRun run = JobRun.run("INTCALC", new RecordFiles(f.in, f.out), CobolClock.fixed(BatchFixture.CURRENT_DATE), null);

        assertThat(run.result()).isEqualTo("ABEND=U0999");
        assertThat(run.sysout().lines().toList()).containsSubsequence(tcatbal(3, "01", 1, "300.00"), "ERROR READING XREF FILE",
                "FILE STATUS IS: NNNN0002", "ABENDING PROGRAM").doesNotContain("END OF EXECUTION OF PROGRAM CBACT04C");
        List<String> accounts = f.output(DataSet.ACCTDATA);
        assertThat(accounts.subList(0, 2)).extracting(a -> Rec.of(Cvact01y.LAYOUT, a).num(Cvact01y.ACCT_CURR_BAL).toPlainString())
                .containsExactly("101.00", "202.00");
        assertThat(accounts.get(2)).isEqualTo(third);
        assertThat(f.out.resolve(DataSet.SYSTRAN.fileName())).doesNotExist();
    }

    @Test
    void totalInterestLosesHighOrderDigits() throws Exception {
        BatchFixture f = new BatchFixture(dir);
        f.write(DataSet.ACCTDATA,
                account(1, "0", "0", "0", "0", "2025-05-20", "A000000000"),
                account(2, "0", "0", "0", "0", "2025-05-20", "A000000000"));
        f.write(DataSet.CARDXREF, xref("1111111111111111", 1, 1), xref("2222222222222222", 2, 2));
        f.write(DataSet.DISCGRP, discgrp("A000000000", "01", 1, "9999.99"), discgrp("A000000000", "01", 2, "9999.99"));
        // 999,999,999.99 * 9999.99 / 1200 = 8,333,324,999.9166... -> S9(09)V99 keeps 333,324,999.91
        f.write(DataSet.TCATBAL,
                tcatbal(1, "01", 1, "999999999.99"),
                tcatbal(1, "01", 2, "999999999.99"),
                tcatbal(2, "01", 1, "0"));
        BatchEnvironment env = f.env();
        new Cbact04c().run(env, null);
        env.flush();
        List<String> tx = f.output(DataSet.SYSTRAN);
        assertThat(Rec.of(Cvtra05y.LAYOUT, tx.get(0)).num(Cvtra05y.TRAN_AMT)).isEqualByComparingTo("333324999.91");
        // WS-TOTAL-INT = 333,324,999.91 * 2 = 666,649,999.82
        assertThat(Rec.of(Cvact01y.LAYOUT, f.output(DataSet.ACCTDATA).get(0)).num(Cvact01y.ACCT_CURR_BAL))
                .isEqualByComparingTo("666649999.82");
    }
}
