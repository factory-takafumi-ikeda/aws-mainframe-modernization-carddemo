package com.aws.carddemo.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
import org.junit.jupiter.api.Test;

class Cobil00cTest {

    private static final String ACCT = "00000000001";
    private final OnlineFixture t = new OnlineFixture();

    private Rec transaction(String id) {
        return t.record(DataSet.TRANSACT, Cvtra05y.LAYOUT, id);
    }

    @Test
    void paysTheWholeBalance() {
        t.start("COBIL00C").press(Aid.ENTER, "ACTIDIN", ACCT);
        assertThat(t.shown("CURBAL")).isEqualTo("+0000000194.00");
        assertThat(t.shown("ERRMSG")).isEqualTo("Confirm to make a bill payment...");
        assertThat(t.files.get(DataSet.TRANSACT).size()).isZero();

        t.press(Aid.ENTER, "CONFIRM", "Y");
        assertThat(t.shown("ERRMSG")).isEqualTo("Payment successful.  Your Transaction ID is 0000000000000001.");
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("0");
        assertThat(transaction("0000000000000001").num(Cvtra05y.TRAN_AMT)).isEqualByComparingTo("194.00");
        assertThat(transaction("0000000000000001").text(Cvtra05y.TRAN_ORIG_TS)).isEqualTo("2022-07-18 12:34:56.000000");
    }

    @Test
    void tenDigitBalanceLosesItsHighOrderDigitInTheTransactionAndTheRestStaysOwed() {
        t.balance(ACCT, "1234567890.12");
        t.start("COBIL00C").press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        assertThat(transaction("0000000000000001").num(Cvtra05y.TRAN_AMT)).isEqualByComparingTo("234567890.12");
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("1000000000.00");
    }

    @Test
    void theEndOfTheLastTransactionIsCarriedOver() {
        Rec last = Rec.workingStorage(Cvtra05y.LAYOUT);
        last.text(Cvtra05y.TRAN_ID, "0000000000000041");
        String filler = "ABCDEFGHIJ1234567890";
        t.files.get(DataSet.TRANSACT).write(last.raw().substring(0, 330) + filler);
        t.start("COBIL00C").press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        Rec paid = transaction("0000000000000042");
        assertThat(paid.raw().substring(330)).isEqualTo(filler);
        assertThat(paid.text(Cvtra05y.TRAN_MERCHANT_NAME).strip()).isEqualTo("BILL PAYMENT");
    }

    @Test
    void creditBalanceHasNothingToPay() {
        t.balance(ACCT, "-0.01");
        t.start("COBIL00C").press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        assertThat(t.shown("CURBAL")).isEqualTo("-0000000000.01");
        assertThat(t.shown("ERRMSG")).isEqualTo("You have nothing to pay...");
        assertThat(t.files.get(DataSet.TRANSACT).size()).isZero();
    }

    @Test
    void shortAccountNumberIsFilledWithZerosOnTheRight() {
        t.addAccount("10000000000", "5.55");
        t.start("COBIL00C").press(Aid.ENTER, "ACTIDIN", "1");
        assertThat(t.shown("CURBAL")).isEqualTo("+0000000005.55");
    }

    @Test
    void accountWithTwoCardsIsPaidWithTheFirstCard() {
        t.addXref("0000000000000009", "000000001", ACCT);
        t.start("COBIL00C").press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        assertThat(transaction("0000000000000001").text(Cvtra05y.TRAN_CARD_NUM)).isEqualTo("0000000000000009");
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("0");
    }

    @Test
    void confirmNClearsTheScreen() {
        t.start("COBIL00C").press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "n");
        assertThat(t.shown("ACTIDIN")).isEmpty();
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("194.00");
    }
}
