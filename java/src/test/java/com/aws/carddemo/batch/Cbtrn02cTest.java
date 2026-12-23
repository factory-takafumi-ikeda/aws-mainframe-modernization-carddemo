package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchFixture.account;
import static com.aws.carddemo.batch.BatchFixture.dalytran;
import static com.aws.carddemo.batch.BatchFixture.tcatbal;
import static com.aws.carddemo.batch.BatchFixture.transaction;
import static com.aws.carddemo.batch.BatchFixture.xref;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvtra01y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Cbtrn02cTest {

    private static final String CARD = "4859452612877065";
    private static final String TS = "2022-06-10 19:27:53.000000";

    @TempDir
    Path dir;

    private BatchFixture fixture(String accountRecord, String... dalytran) throws Exception {
        BatchFixture f = new BatchFixture(dir);
        f.write(DataSet.ACCTDATA, accountRecord);
        f.write(DataSet.CARDXREF, xref(CARD, 1, 1));
        f.write(DataSet.TCATBAL, tcatbal(1, "01", 1, "0"));
        f.write(DataSet.DALYTRAN, dalytran);
        return f;
    }

    private static Rec acct(List<String> lines) {
        return Rec.of(Cvact01y.LAYOUT, lines.get(0));
    }

    @Test
    void postsAndUpdatesBalances() throws Exception {
        BatchFixture f = fixture(account(1, "100.00", "1000.00", "50.00", "-20.00", "2025-05-20", "A000000000"),
                dalytran("0000000000000001", "01", 1, "10.25", CARD, TS),
                dalytran("0000000000000002", "02", 2, "-5.10", CARD, TS));
        BatchEnvironment env = f.env();
        int rc = new Cbtrn02c().run(env, null);
        env.flush();
        assertThat(rc).isZero();
        Rec a = acct(f.output(DataSet.ACCTDATA));
        assertThat(a.num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("105.15");
        assertThat(a.num(Cvact01y.ACCT_CURR_CYC_CREDIT)).isEqualByComparingTo("60.25");
        assertThat(a.num(Cvact01y.ACCT_CURR_CYC_DEBIT)).isEqualByComparingTo("-25.10");
        List<String> tran = f.output(DataSet.TRANSACT);
        assertThat(tran).hasSize(2);
        assertThat(Rec.of(Cvtra05y.LAYOUT, tran.get(0)).text(Cvtra05y.TRAN_PROC_TS)).isEqualTo("2022-07-18-12.34.56.780000");
        List<String> cat = f.output(DataSet.TCATBAL);
        assertThat(cat).hasSize(2);
        // created record: key, balance, FILLER copied from the last TCATBAL record read
        assertThat(cat.get(1)).isEqualTo("00000000001020002" + "0000000051}" + "0".repeat(22));
        assertThat(f.sysout()).contains("TCATBAL record not found for key : 00000000001020002.. Creating.");
    }

    @Test
    void createdCategoryRecordHasSpaceFillerWhenNoneWasReadBefore() throws Exception {
        BatchFixture f = fixture(account(1, "0", "1000.00", "0", "0", "2025-05-20", "A000000000"),
                dalytran("0000000000000001", "03", 9, "1.00", CARD, TS));
        BatchEnvironment env = f.env();
        new Cbtrn02c().run(env, null);
        env.flush();
        assertThat(f.output(DataSet.TCATBAL).get(1)).isEqualTo("00000000001030009" + "0000000010{" + " ".repeat(22));
    }

    @Test
    void creditLimitCheckUsesNineIntegerDigits() throws Exception {
        // 1,000,000,000.00 + 0.01 stored in WS-TEMP-BAL S9(09)V99 is 0.01, so the limit check passes.
        BatchFixture f = fixture(account(1, "0", "100.00", "1000000000.00", "0", "2025-05-20", "A000000000"),
                dalytran("0000000000000001", "01", 1, "0.01", CARD, TS));
        assertThat(new Cbtrn02c().run(f.env(), null)).isZero();
    }

    @Test
    void overlimitAndExpiredRejectWithReason103Winning() throws Exception {
        BatchFixture f = fixture(account(1, "0", "100.00", "0", "0", "2022-06-09", "A000000000"),
                dalytran("0000000000000001", "01", 1, "100.01", CARD, TS),
                dalytran("0000000000000002", "01", 1, "100.00", CARD, "2022-06-09 00:00:00.000000"),
                dalytran("0000000000000003", "01", 1, "1.00", "9999999999999999", TS));
        BatchEnvironment env = f.env();
        int rc = new Cbtrn02c().run(env, null);
        env.flush();
        assertThat(rc).isEqualTo(4);
        List<String> rejects = f.output(DataSet.DALYREJS);
        assertThat(rejects).hasSize(2);
        assertThat(rejects.get(0).substring(350)).isEqualTo(pad("0103TRANSACTION RECEIVED AFTER ACCT EXPIRATION", 80));
        assertThat(rejects.get(1).substring(350)).isEqualTo(pad("0100INVALID CARD NUMBER FOUND", 80));
        assertThat(rejects.get(0)).hasSize(430);
        assertThat(f.output(DataSet.TRANSACT)).hasSize(1);
    }

    @Test
    void accountNotFoundRejectsWith101() throws Exception {
        BatchFixture f = new BatchFixture(dir);
        f.write(DataSet.ACCTDATA, account(2, "0", "100.00", "0", "0", "2025-05-20", "A000000000"));
        f.write(DataSet.CARDXREF, xref(CARD, 1, 1));
        f.write(DataSet.TCATBAL, tcatbal(1, "01", 1, "0"));
        f.write(DataSet.DALYTRAN, dalytran("0000000000000001", "01", 1, "1.00", CARD, TS));
        BatchEnvironment env = f.env();
        new Cbtrn02c().run(env, null);
        env.flush();
        assertThat(f.output(DataSet.DALYREJS).get(0).substring(350, 378)).isEqualTo("0101ACCOUNT RECORD NOT FOUND");
    }

    @Test
    void balancesLoseHighOrderDigitsOnOverflow() throws Exception {
        BatchFixture f = new BatchFixture(dir);
        f.write(DataSet.ACCTDATA, account(1, "9999999999.99", "9999999999.99", "0", "0", "2025-05-20", "A000000000"));
        f.write(DataSet.CARDXREF, xref(CARD, 1, 1));
        f.write(DataSet.TCATBAL, tcatbal(1, "01", 1, "999999999.99"));
        f.write(DataSet.DALYTRAN, dalytran("0000000000000001", "01", 1, "0.02", CARD, TS));
        BatchEnvironment env = f.env();
        new Cbtrn02c().run(env, null);
        env.flush();
        Rec a = acct(f.output(DataSet.ACCTDATA));
        assertThat(a.num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("0.01");
        assertThat(Rec.of(Cvtra01y.LAYOUT, f.output(DataSet.TCATBAL).get(0)).num(Cvtra01y.TRAN_CAT_BAL)).isEqualByComparingTo("0.01");
    }

    @Test
    void duplicateTransactionIdAbendsAfterUpdatingBalances() throws Exception {
        BatchFixture f = fixture(account(1, "0", "1000.00", "0", "0", "2025-05-20", "A000000000"),
                dalytran("0000000000000001", "01", 1, "1.00", CARD, TS),
                dalytran("0000000000000001", "01", 1, "2.00", CARD, TS));
        BatchEnvironment env = f.env();
        assertThatThrownBy(() -> new Cbtrn02c().run(env, null))
                .isInstanceOfSatisfying(AbendException.class, e -> assertThat(e.abendCode()).isEqualTo("U0999"));
        env.flush();
        assertThat(acct(f.output(DataSet.ACCTDATA)).num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo(new BigDecimal("3.00"));
        assertThat(f.sysout()).contains("ERROR WRITING TO TRANSACTION FILE", "FILE STATUS IS: NNNN0022", "ABENDING PROGRAM");
    }

    @Test
    void aTransactionMasterWithRecordsCannotBeOpened() throws Exception {
        BatchFixture f = fixture(account(1, "0", "1000.00", "0", "0", "2025-05-20", "A000000000"),
                dalytran("0000000000000002", "01", 1, "1.00", CARD, TS));
        f.write(DataSet.TRANSACT, transaction("0000000000000001", "1.00", CARD, "2022-01-01"));
        f.write(DataSet.DALYREJS, "rejects of the day before");
        BatchEnvironment env = f.env();
        assertThatThrownBy(() -> Jobs.run("POSTTRAN", env, null))
                .isInstanceOfSatisfying(AbendException.class, e -> assertThat(e.abendCode()).isEqualTo("U0999"));
        env.flush();
        assertThat(f.sysout()).isEqualTo("""
                START OF EXECUTION OF PROGRAM CBTRN02C
                ERROR OPENING TRANSACTION FILE
                FILE STATUS IS: NNNN0037
                ABENDING PROGRAM
                """);
        assertThat(f.out).doesNotExist();
    }

    @Test
    void theTransactionMasterCanBeOpenedAfterTheBackup() throws Exception {
        BatchFixture f = fixture(account(1, "0", "1000.00", "0", "0", "2025-05-20", "A000000000"),
                dalytran("0000000000000002", "01", 1, "1.00", CARD, TS));
        f.write(DataSet.TRANSACT, transaction("0000000000000001", "1.00", CARD, "2022-01-01"));
        BatchEnvironment env = f.env();
        Jobs.run("TRANBKP", env, null);
        assertThat(Jobs.run("POSTTRAN", env, null)).isZero();
        env.flush();
        assertThat(f.output(DataSet.TRANSACT)).singleElement().asString().startsWith("0000000000000002");
    }

    private static String pad(String s, int n) {
        return s + " ".repeat(n - s.length());
    }
}
