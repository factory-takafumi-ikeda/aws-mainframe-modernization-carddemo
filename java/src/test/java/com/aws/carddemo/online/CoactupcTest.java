package com.aws.carddemo.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.record.Rec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CoactupcTest {

    private static final String ACCT = "00000000001";
    private static final String CUST = "000000001";
    private final OnlineFixture t = new OnlineFixture();

    @BeforeEach
    void acceptableCustomer() {
        t.makeAcceptable(CUST);
    }

    private OnlineFixture open() {
        return t.start("COACTUPC").press(Aid.ENTER, "ACCTSID", ACCT);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "1.239|1.24|+          1.24",
        "-1.239|-1.24|-          1.24",
        "1.234|1.23|+          1.23",
        "1.235|1.24|+          1.24",
        "9999999999.99|9999999999.99|+999,999,999.99",
        "9999999999.999|0.00|+           .00",
        "$1,234.5|1234.50|+      1,234.50",
        "12.5CR|-12.50|-         12.50",
    })
    void roundsAmountsHalfAwayFromZeroThenDropsHighOrderDigits(String typed, String stored, String shown) {
        open().press(Aid.ENTER, "ACRDLIM", typed);
        assertThat(t.shown("ERRMSG")).isEmpty();
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes validated.Press F5 to save");
        assertThat(t.shown("ACRDLIM")).isEqualTo(shown);
        t.press(Aid.PF5);
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes committed to database");
        // F5 reads the amount back from the screen, whose picture has nine integer digits.
        String expected = stored.equals("9999999999.99") ? "999999999.99" : stored;
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CREDIT_LIMIT)).isEqualByComparingTo(expected);
    }

    @Test
    void savingMovesTheGroupIdIntoTheZipPosition() {
        t.group(ACCT, "12546", "GROUPX");
        open().press(Aid.ENTER, "ACRDLIM", "1.00").press(Aid.PF5);
        assertThat(t.account(ACCT).text(Cvact01y.ACCT_ADDR_ZIP)).isEqualTo("GROUPX    ");
        assertThat(t.account(ACCT).text(Cvact01y.ACCT_GROUP_ID)).isEqualTo("          ");
    }

    @Test
    void invalidAmountIsNotSaved() {
        open().press(Aid.ENTER, "ACRDLIM", "12A");
        assertThat(t.shown("ERRMSG")).isEqualTo("Credit Limit is not valid");
        t.press(Aid.PF5);
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CREDIT_LIMIT)).isEqualByComparingTo("2020.00");
    }

    @Test
    void unchangedDataIsReported() {
        t.group(ACCT, "12546", "GROUPX");
        open().press(Aid.ENTER);
        assertThat(t.shown("ERRMSG")).isEqualTo("No change detected with respect to values fetched.");
    }

    @Test
    void blankGroupIdCountsAsAChangeAndIsSavedAsLowValues() {
        open().press(Aid.ENTER);
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes validated.Press F5 to save");
        t.press(Aid.PF5);
        assertThat(t.account(ACCT).text(Cvact01y.ACCT_ADDR_ZIP)).isEqualTo("\0".repeat(10));
    }

    @Test
    void changeByAnotherUserIsDetected() {
        open().press(Aid.ENTER, "ACRDLIM", "1.00");
        t.balance(ACCT, "7.77");
        t.press(Aid.PF5);
        assertThat(t.shown("ERRMSG")).isEqualTo("Record changed by some one else. Please review");
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CREDIT_LIMIT)).isEqualByComparingTo("2020.00");
    }

    @Test
    void customerFieldsAreSaved() {
        open().press(Aid.ENTER, "ACSFNAM", "Anna", "ACSPH1A", "201", "ACSPH1B", "555", "ACSPH1C", "0100").press(Aid.PF5);
        Rec c = t.record(DataSet.CUSTDATA, Cvcus01y.LAYOUT, CUST);
        assertThat(c.text(Cvcus01y.CUST_FIRST_NAME)).isEqualTo("Anna" + " ".repeat(21));
        assertThat(c.text(Cvcus01y.CUST_PHONE_NUM_1)).isEqualTo("(201)555-0100  ");
        assertThat(c.num(Cvcus01y.CUST_FICO_CREDIT_SCORE)).isEqualByComparingTo("700");
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CURR_BAL)).isEqualByComparingTo("194.00");
    }
    @ParameterizedTest
    @CsvSource({"'1,'", "'1,,000'"})
    void aCommaNeedsADigitOnBothSides(String typed) {
        open().press(Aid.ENTER, "ACRDLIM", typed);
        assertThat(t.shown("ERRMSG")).isEqualTo("Credit Limit is not valid");
    }

    @ParameterizedTest
    @CsvSource({"OPNYEAR,Open Date : Year must be supplied.", "ACSPH1A,Phone Number 1: Area code must be supplied."})
    void anErasedRightJustifiedFieldKeepsItsAsterisk(String field, String message) {
        open().press(Aid.ENTER, field, "");
        assertThat(t.shown("ERRMSG")).isEqualTo(message);
        t.press(Aid.PF5);
        assertThat(t.shown(field)).isEqualTo("*");
        assertThat(t.shown("ERRMSG")).isEqualTo(message);
    }

    @ParameterizedTest
    @CsvSource({"COACTVWC", "COACTUPC"})
    void missingAccount(String program) {
        t.start(program).press(Aid.ENTER, "ACCTSID", "00000000999");
        assertThat(t.shown("ERRMSG")).startsWith("Account:00000000999 not found in Cross ref file.  Resp:000000013");
    }
}
