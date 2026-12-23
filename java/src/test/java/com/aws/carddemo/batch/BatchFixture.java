package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvtra01y;
import com.aws.carddemo.copybook.Cvtra02y;
import com.aws.carddemo.copybook.Cvtra06y;
import com.aws.carddemo.record.Rec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Builds small fixed-length input files for batch program tests. */
final class BatchFixture {

    static final String CURRENT_DATE = "2022071812345678";

    final Path in;
    final Path out;
    final ByteArrayOutputStream sysout = new ByteArrayOutputStream();

    BatchFixture(Path dir) throws IOException {
        this.in = Files.createDirectories(dir.resolve("in"));
        this.out = dir.resolve("out");
    }

    BatchEnvironment env() {
        return new BatchEnvironment(in, out, CobolClock.fixed(CURRENT_DATE), new PrintStream(sysout, true, StandardCharsets.ISO_8859_1));
    }

    String sysout() {
        return sysout.toString(StandardCharsets.ISO_8859_1);
    }

    void write(DataSet ds, String... records) throws IOException {
        Files.write(in.resolve(ds.fileName()), List.of(records), StandardCharsets.ISO_8859_1);
    }

    List<String> output(DataSet ds) throws IOException {
        return Files.readAllLines(out.resolve(ds.fileName()), StandardCharsets.ISO_8859_1);
    }

    static String account(long id, String currBal, String creditLimit, String cycCredit, String cycDebit, String expiry, String group) {
        Rec r = Rec.workingStorage(Cvact01y.LAYOUT);
        r.num(Cvact01y.ACCT_ID, id);
        r.text(Cvact01y.ACCT_ACTIVE_STATUS, "Y");
        r.num(Cvact01y.ACCT_CURR_BAL, new BigDecimal(currBal));
        r.num(Cvact01y.ACCT_CREDIT_LIMIT, new BigDecimal(creditLimit));
        r.num(Cvact01y.ACCT_CASH_CREDIT_LIMIT, BigDecimal.ZERO);
        r.text(Cvact01y.ACCT_OPEN_DATE, "2014-11-20");
        r.text(Cvact01y.ACCT_EXPIRAION_DATE, expiry);
        r.text(Cvact01y.ACCT_REISSUE_DATE, "2025-05-20");
        r.num(Cvact01y.ACCT_CURR_CYC_CREDIT, new BigDecimal(cycCredit));
        r.num(Cvact01y.ACCT_CURR_CYC_DEBIT, new BigDecimal(cycDebit));
        r.text(Cvact01y.ACCT_GROUP_ID, group);
        return r.raw();
    }

    static String xref(String card, long cust, long acct) {
        Rec r = Rec.workingStorage(Cvact03y.LAYOUT);
        r.text(Cvact03y.XREF_CARD_NUM, card);
        r.num(Cvact03y.XREF_CUST_ID, cust);
        r.num(Cvact03y.XREF_ACCT_ID, acct);
        return r.raw();
    }

    static String dalytran(String id, String type, int cat, String amount, String card, String origTs) {
        Rec r = Rec.workingStorage(Cvtra06y.LAYOUT);
        r.text(Cvtra06y.DALYTRAN_ID, id);
        r.text(Cvtra06y.DALYTRAN_TYPE_CD, type);
        r.num(Cvtra06y.DALYTRAN_CAT_CD, cat);
        r.text(Cvtra06y.DALYTRAN_SOURCE, "POS TERM");
        r.text(Cvtra06y.DALYTRAN_DESC, "Test purchase");
        r.num(Cvtra06y.DALYTRAN_AMT, new BigDecimal(amount));
        r.num(Cvtra06y.DALYTRAN_MERCHANT_ID, 800000000);
        r.text(Cvtra06y.DALYTRAN_MERCHANT_NAME, "Merchant");
        r.text(Cvtra06y.DALYTRAN_MERCHANT_CITY, "City");
        r.text(Cvtra06y.DALYTRAN_MERCHANT_ZIP, "12345");
        r.text(Cvtra06y.DALYTRAN_CARD_NUM, card);
        r.text(Cvtra06y.DALYTRAN_ORIG_TS, origTs);
        return r.raw();
    }

    static String transaction(String id, String amount, String card, String procDate) {
        String ts = procDate + "-00.00.00.000000";
        return Text.move(dalytran(id, "01", 1, amount, card, ts).substring(0, 304) + ts, 350);
    }

    static String tcatbal(long acct, String type, int cat, String bal) {
        Rec r = Rec.workingStorage(Cvtra01y.LAYOUT);
        r.num(Cvtra01y.TRANCAT_ACCT_ID, acct);
        r.text(Cvtra01y.TRANCAT_TYPE_CD, type);
        r.num(Cvtra01y.TRANCAT_CD, cat);
        r.num(Cvtra01y.TRAN_CAT_BAL, new BigDecimal(bal));
        return r.raw().substring(0, 28) + "0".repeat(22);
    }

    static String discgrp(String group, String type, int cat, String rate) {
        Rec r = Rec.workingStorage(Cvtra02y.LAYOUT);
        r.text(Cvtra02y.DIS_ACCT_GROUP_ID, group);
        r.text(Cvtra02y.DIS_TRAN_TYPE_CD, type);
        r.num(Cvtra02y.DIS_TRAN_CAT_CD, cat);
        r.num(Cvtra02y.DIS_INT_RATE, new BigDecimal(rate));
        return r.raw();
    }
}
