package com.aws.carddemo.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.bms.BmsParser;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.Programs;
import com.aws.carddemo.copybook.Cvact02y;
import com.aws.carddemo.record.Rec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Navigation and maintenance screens. */
class ScreensTest {

    private final OnlineFixture t = new OnlineFixture();

    @ParameterizedTest
    @CsvSource({"COMEN01C,COMEN1A", "COADM01C,COADM1A", "COACTVWC,CACTVWA", "COACTUPC,CACTUPA", "COCRDLIC,CCRDLIA",
        "COCRDSLC,CCRDSLA", "COCRDUPC,CCRDUPA", "COTRN00C,COTRN0A", "COTRN01C,COTRN1A", "COTRN02C,COTRN2A",
        "COBIL00C,COBIL0A", "CORPT00C,CORPT0A", "COUSR00C,COUSR0A", "COUSR01C,COUSR1A", "COUSR02C,COUSR2A", "COUSR03C,COUSR3A"})
    void firstDisplay(String program, String map) {
        t.addTransaction("0000000000000001");
        t.start(program);
        assertThat(t.terminal.abend()).isNull();
        assertThat(t.terminal.screen().map().map()).isEqualTo(map);
        assertThat(t.shown("PGMNAME")).isEqualTo(program);
    }

    @Test
    void signOnThenPayFromTheMenu() {
        t.press(Aid.ENTER);
        assertThat(t.terminal.screen().map().map()).isEqualTo("COSGN0A");
        t.press(Aid.ENTER, "USERID", "user0001", "PASSWD", "WRONG");
        assertThat(t.shown("ERRMSG")).isEqualTo("Wrong Password. Try again ...");
        t.press(Aid.ENTER, "USERID", "user0001", "PASSWD", "password").press(Aid.ENTER, "OPTION", "10");
        assertThat(t.shown("PGMNAME")).isEqualTo("COBIL00C");
        t.press(Aid.PF3);
        assertThat(t.shown("PGMNAME")).isEqualTo("COMEN01C");
        t.press(Aid.PF3);
        assertThat(t.shown("PGMNAME")).isEqualTo("COSGN00C");
    }

    @Test
    void savingACardClearsItsCvv() {
        String card = "0500024453765740";
        assertThat(t.record(DataSet.CARDDATA, Cvact02y.LAYOUT, card).text(Cvact02y.CARD_CVV_CD)).isNotEqualTo("000");
        t.start("COCRDUPC").press(Aid.ENTER, "ACCTSID", "00000000050", "CARDSID", card)
                .press(Aid.ENTER, "CRDNAME", "NEW NAME", "EXPMON", "12").press(Aid.PF5);
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes committed to database");
        Rec r = t.record(DataSet.CARDDATA, Cvact02y.LAYOUT, card);
        assertThat(r.text(Cvact02y.CARD_CVV_CD)).isEqualTo("000");
        assertThat(r.text(Cvact02y.CARD_EXPIRAION_DATE)).isEqualTo("2023-12-09");
    }

    @Test
    void cardListPagesForwardAndBack() {
        t.start("COCRDLIC");
        String first = t.shown("CRDNUM1");
        t.press(Aid.PF8);
        assertThat(t.shown("CRDNUM1")).isGreaterThan(first);
        t.press(Aid.PF7);
        assertThat(t.shown("CRDNUM1")).isEqualTo(first);
        t.press(Aid.ENTER, "ACCTSID", "00000000050");
        assertThat(t.shown("CRDNUM1")).isEqualTo("0500024453765740");
        assertThat(t.shown("CRDNUM2")).isEmpty();
    }

    @Test
    void usersAreAddedChangedAndDeleted() {
        t.start("COUSR01C").press(Aid.ENTER, "FNAME", "A", "LNAME", "B", "USERID", "NEWUSER", "PASSWD", "SECRET", "USRTYPE", "U");
        assertThat(t.files.get(DataSet.USRSEC).read("NEWUSER")).isPresent();
        t.start("COUSR02C").press(Aid.ENTER, "USRIDIN", "NEWUSER").press(Aid.PF5, "LNAME", "C");
        assertThat(t.files.get(DataSet.USRSEC).read("NEWUSER").orElseThrow()).startsWith("NEWUSER A                   C ");
        t.start("COUSR03C").press(Aid.ENTER, "USRIDIN", "NEWUSER").press(Aid.PF5);
        assertThat(t.files.get(DataSet.USRSEC).read("NEWUSER")).isEmpty();
        t.start("COUSR03C").press(Aid.PF5, "USRIDIN", "NOBODY");
        assertThat(t.shown("ERRMSG")).isEqualTo("Unable to Update User...");
    }

    @Test
    void reportRequestSubmitsTheJob() {
        t.start("CORPT00C").press(Aid.ENTER, "YEARLY", "X", "CONFIRM", "Y");
        assertThat(t.jobs.stream().map(String::stripTrailing)).contains("PARM-START-DATE,C'2022-01-01'", "2022-01-01 2022-12-31");
    }

    @Test
    void everyProgramHasAParsedMap() {
        for (String mapset : new String[] {"COSGN00", "COMEN01", "COADM01", "COACTVW", "COACTUP", "COCRDLI", "COCRDSL", "COCRDUP",
            "COTRN00", "COTRN01", "COTRN02", "COBIL00", "CORPT00", "COUSR00", "COUSR01", "COUSR02", "COUSR03"}) {
            assertThat(BmsParser.mapset(mapset).named()).containsKeys("TRNNAME", "PGMNAME", "ERRMSG");
        }
        assertThat(Programs.transactionOf("COBIL00C")).isEqualTo("CB00");
    }
    @Test
    void anUninstalledAdministratorOptionResetsTheContext() {
        t.start("COADM01C").press(Aid.ENTER, "OPTION", "6");
        assertThat(t.shown("ERRMSG")).isEqualTo("This option is not installed ...");
        t.press(Aid.ENTER, "OPTION", "2");
        assertThat(t.shown("PGMNAME")).isEqualTo("COADM01C");
        assertThat(t.shown("ERRMSG")).isEmpty();
        t.press(Aid.ENTER, "OPTION", "2");
        assertThat(t.shown("PGMNAME")).isEqualTo("COUSR01C");
    }

    @ParameterizedTest
    @CsvSource({"COTRN00C,TRNIDIN", "COUSR00C,USRIDIN"})
    void pagingKeysPutTheCursorInTheSearchField(String program, String field) {
        t.addTransaction("0000000000000001");
        t.start(program).press(Aid.PF8);
        assertThat(t.shown("ERRMSG")).isEqualTo("You are already at the bottom of the page...");
        assertThat(t.terminal.screen().cursorField()).isEqualTo(field);
        t.press(Aid.PF7);
        assertThat(t.shown("ERRMSG")).isEqualTo("You are already at the top of the page...");
        assertThat(t.terminal.screen().cursorField()).isEqualTo(field);
    }

    @Test
    void anEmptyTransactionFileEndsTheListWithAeip() {
        t.start("COTRN00C");
        assertThat(t.terminal.abend()).contains("abend AEIP");
    }

    @ParameterizedTest
    @CsvSource({"COTRN00C,TRNIDIN,9999999999999999", "COUSR00C,USRIDIN,ZZZZZZZZ"})
    void aStartKeyAfterTheLastRecordEndsTheListWithAeip(String program, String field, String key) {
        t.addTransaction("0000000000000001");
        t.start(program).press(Aid.ENTER, field, key);
        assertThat(t.terminal.abend()).contains("abend AEIP");
        t.press(Aid.ENTER);
        assertThat(t.shown("PGMNAME")).isEqualTo("COSGN00C");
    }

    @Test
    void blanksInARightJustifiedFieldAreData() {
        t.start("COCRDUPC").press(Aid.ENTER, "ACCTSID", "00000000050", "CARDSID", "0500024453765740")
                .press(Aid.ENTER, "CRDNAME", "NEW NAME", "EXPMON", "");
        assertThat(t.shown("EXPMON")).isEqualTo("*");
        t.press(Aid.ENTER);
        assertThat(t.shown("EXPMON")).isEqualTo("*");
        assertThat(t.shown("ERRMSG")).isEqualTo("Card expiry month must be between 1 and 12");
        t.press(Aid.ENTER, "EXPMON", "3");
        assertThat(t.shown("EXPMON")).isEqualTo("03");
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes validated.Press F5 to save");
    }

    @Test
    void lettersInTheExpiryMonthCountByTheirLowOrderHalf() {
        t.start("COCRDUPC").press(Aid.ENTER, "ACCTSID", "00000000050", "CARDSID", "0500024453765740")
                .press(Aid.ENTER, "EXPMON", "AB");
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes validated.Press F5 to save");
    }
}
