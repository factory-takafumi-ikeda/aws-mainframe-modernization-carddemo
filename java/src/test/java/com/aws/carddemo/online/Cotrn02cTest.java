package com.aws.carddemo.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.copybook.Cvtra05y;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class Cotrn02cTest {

    private final OnlineFixture t = new OnlineFixture();

    private OnlineFixture enter(String keyField, String key, String amount) {
        return t.start("COTRN02C").press(Aid.ENTER, keyField, key, "TTYPCD", "01", "TCATCD", "0001", "TRNSRC", "POS TERM",
                "TDESC", "Test", "TRNAMT", amount, "TORIGDT", "2022-07-18", "TPROCDT", "2022-07-19", "MID", "123456789",
                "MNAME", "Shop", "MCITY", "Town", "MZIP", "12345", "CONFIRM", "Y");
    }

    @ParameterizedTest
    @CsvSource({"+99999999.99, 0000999999999I", "-99999999.99, 0000999999999R", "-00000000.01, 0000000000000J", "-00000000.00, 0000000000000{"})
    void storesTheAmountExactly(String amount, String zoned) {
        enter("ACTIDIN", "00000000001", amount);
        assertThat(t.shown("ERRMSG")).isEqualTo("Transaction added successfully.  Your Tran ID is 0000000000000001.");
        assertThat("000" + t.record(DataSet.TRANSACT, Cvtra05y.LAYOUT, "0000000000000001").text(Cvtra05y.TRAN_AMT)).isEqualTo(zoned);
    }

    @ParameterizedTest
    @ValueSource(strings = {"100.00", "00000100.00", "+0000100.000", "+00000100,00", "+1"})
    void rejectsAnyOtherAmountFormat(String amount) {
        enter("ACTIDIN", "00000000001", amount);
        assertThat(t.shown("ERRMSG")).isEqualTo("Amount should be in format -99999999.99");
        assertThat(t.files.get(DataSet.TRANSACT).size()).isZero();
    }

    @Test
    void accountWithTwoCardsCanOnlyBeUsedThroughACardNumber() {
        t.addXref("0000000000000009", "000000001", "00000000001");
        enter("ACTIDIN", "00000000001", "+00000001.00");
        assertThat(t.shown("ERRMSG")).startsWith("Unable to lookup Acct in XREF");
        assertThat(t.files.get(DataSet.TRANSACT).size()).isZero();
        enter("CARDNIN", "0000000000000009", "+00000001.00");
        assertThat(t.files.get(DataSet.TRANSACT).size()).isEqualTo(1);
    }

    @Test
    void transactionIdFollowsTheHighestOne() {
        enter("ACTIDIN", "00000000001", "+00000001.00");
        enter("ACTIDIN", "00000000002", "+00000002.00");
        assertThat(t.shown("ERRMSG")).endsWith("0000000000000002.");
    }
}
