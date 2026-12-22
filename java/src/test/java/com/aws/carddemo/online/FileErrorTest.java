package com.aws.carddemo.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FailingFileControl.Command;
import com.aws.carddemo.copybook.Cvact01y;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The WHEN OTHER branches after a file command. Each display name gives the program and the paragraph. */
class FileErrorTest {

    private static final String ACCT = "00000000050";
    private static final String CARD = "0500024453765740";
    private final OnlineFixture t = new OnlineFixture();

    private static String fileError(String file) {
        return "File Error: READ     on " + file + "   returned RESP 000000017 ,RESP2 000000120";
    }

    private void openChangedAccount() {
        t.makeAcceptable("000000001");
        t.start("COACTUPC").press(Aid.ENTER, "ACCTSID", "00000000001").press(Aid.ENTER, "ACRDLIM", "1.00", "ACSFNAM", "Anna");
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes validated.Press F5 to save");
    }

    private void nothingSaved() {
        assertThat(t.account("00000000001").num(Cvact01y.ACCT_CREDIT_LIMIT)).isNotEqualByComparingTo("1.00");
        assertThat(t.files.get(DataSet.CUSTDATA).read("000000001").orElseThrow()).doesNotContain("Anna ");
    }

    @Test
    @DisplayName("COACTUPC 9600-WRITE-PROCESSING, READ UPDATE of ACCTDAT")
    void accountNotLocked() {
        openChangedAccount();
        t.fail(CicsFile.ACCTDAT, Command.READ_UPDATE).press(Aid.PF5);
        assertThat(t.shown("ERRMSG")).isEqualTo("Could not lock account record for update");
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes unsuccessful. Please try again");
        nothingSaved();
    }

    @Test
    @DisplayName("COACTUPC 9600-WRITE-PROCESSING, READ UPDATE of CUSTDAT: reported as saved although nothing is")
    void customerNotLocked() {
        openChangedAccount();
        t.fail(CicsFile.CUSTDAT, Command.READ_UPDATE).press(Aid.PF5);
        assertThat(t.shown("ERRMSG")).isEqualTo("Could not lock customer record for update");
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes committed to database");
        nothingSaved();
    }

    @ParameterizedTest(name = "COACTUPC 9600-WRITE-PROCESSING, REWRITE of {0}")
    @CsvSource({"ACCTDAT", "CUSTDAT"})
    void accountUpdateFails(CicsFile file) {
        openChangedAccount();
        t.fail(file, Command.REWRITE).press(Aid.PF5);
        assertThat(t.shown("ERRMSG")).isEqualTo("Update of record failed");
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes unsuccessful. Please try again");
        nothingSaved();
    }

    @ParameterizedTest(name = "{0} 9200-GETCARDXREF-BYACCT, 9300-GETACCTDATA-BYACCT, 9400-GETCUSTDATA-BYCUST: READ of {1}")
    @CsvSource({"COACTVWC,CXACAIX", "COACTVWC,ACCTDAT", "COACTVWC,CUSTDAT", "COACTUPC,CXACAIX", "COACTUPC,ACCTDAT", "COACTUPC,CUSTDAT"})
    void accountDetailsNotRead(String program, CicsFile file) {
        t.start(program).fail(file, Command.READ).press(Aid.ENTER, "ACCTSID", ACCT);
        assertThat(t.shown("ERRMSG")).isEqualTo(fileError(file.name()));
    }

    @ParameterizedTest(name = "{0} 9100-GETCARD-BYACCTCARD, READ of CARDDAT")
    @CsvSource({"COCRDSLC", "COCRDUPC"})
    void cardNotRead(String program) {
        t.start(program).fail(CicsFile.CARDDAT, Command.READ).press(Aid.ENTER, "ACCTSID", ACCT, "CARDSID", CARD);
        assertThat(t.shown("ERRMSG")).isEqualTo(fileError("CARDDAT"));
    }

    @ParameterizedTest(name = "COCRDUPC 9200-WRITE-PROCESSING, {0} of CARDDAT")
    @CsvSource({"READ_UPDATE,Could not lock record for update", "REWRITE,Update of record failed"})
    void cardNotSaved(Command command, String message) {
        String before = t.files.get(DataSet.CARDDATA).read(CARD).orElseThrow();
        t.start("COCRDUPC").press(Aid.ENTER, "ACCTSID", ACCT, "CARDSID", CARD).press(Aid.ENTER, "CRDNAME", "NEW NAME");
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes validated.Press F5 to save");
        t.fail(CicsFile.CARDDAT, command).press(Aid.PF5);
        assertThat(t.shown("ERRMSG")).isEqualTo(message);
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes unsuccessful. Please try again");
        assertThat(t.files.get(DataSet.CARDDATA).read(CARD)).contains(before);
    }

    @ParameterizedTest(name = "{0} 9000-READ-FORWARD: ENDBR after the failed STARTBR ends the task with AEIP")
    @CsvSource({"COCRDLIC,CARDDAT"})
    void cardListNotRead(String program, CicsFile file) {
        t.fail(file, Command.BROWSE).start(program);
        assertThat(t.terminal.abend()).contains("abend AEIP");
    }

    @ParameterizedTest(name = "{0} STARTBR-xxx-FILE")
    @CsvSource({"COTRN00C,TRANSACT,Unable to lookup transaction...", "COUSR00C,USRSEC,Unable to lookup User..."})
    void listNotRead(String program, CicsFile file, String message) {
        t.fail(file, Command.BROWSE).start(program);
        assertThat(t.shown("ERRMSG")).isEqualTo(message);
    }

    @ParameterizedTest(name = "{0} {1} of {2}: {3}")
    @CsvSource({
        "COTRN01C,READ_UPDATE,TRANSACT,Unable to lookup Transaction...,TRNIDIN,0000000000000001",
        "COUSR02C,READ_UPDATE,USRSEC,Unable to lookup User...,USRIDIN,USER0001",
        "COUSR03C,READ_UPDATE,USRSEC,Unable to lookup User...,USRIDIN,USER0001",
        "COBIL00C,READ_UPDATE,ACCTDAT,Unable to lookup Account...,ACTIDIN,00000000050",
        "COTRN02C,READ,CXACAIX,Unable to lookup Acct in XREF AIX file...,ACTIDIN,00000000050",
        "COTRN02C,READ,CCXREF,Unable to lookup Card # in XREF file...,CARDNIN,0500024453765740",
    })
    void detailsNotRead(String program, Command command, CicsFile file, String message, String field, String value) {
        t.start(program).fail(file, command).press(Aid.ENTER, field, value);
        assertThat(t.shown("ERRMSG")).isEqualTo(message);
    }

    @Test
    @DisplayName("COSGN00C READ-USER-SEC-FILE")
    void userNotVerified() {
        t.press(Aid.ENTER).fail(CicsFile.USRSEC, Command.READ).press(Aid.ENTER, "USERID", "USER0001", "PASSWD", "PASSWORD");
        assertThat(t.shown("ERRMSG")).isEqualTo("Unable to verify the User ...");
    }

    @Test
    @DisplayName("COUSR01C WRITE-USER-SEC-FILE")
    void userNotAdded() {
        t.start("COUSR01C").fail(CicsFile.USRSEC, Command.WRITE)
                .press(Aid.ENTER, "FNAME", "A", "LNAME", "B", "USERID", "NEWUSER", "PASSWD", "SECRET", "USRTYPE", "U");
        assertThat(t.shown("ERRMSG")).isEqualTo("Unable to Add User...");
    }

    @ParameterizedTest(name = "{0} {1} of USRSEC (UPDATE-USER-SEC-FILE, DELETE-USER-SEC-FILE)")
    @CsvSource({"COUSR02C,REWRITE", "COUSR03C,DELETE"})
    void userNotChanged(String program, Command command) {
        t.start(program).press(Aid.ENTER, "USRIDIN", "USER0001").fail(CicsFile.USRSEC, command);
        if (command == Command.REWRITE) {
            t.press(Aid.PF5, "LNAME", "C");
        } else {
            t.press(Aid.PF5);
        }
        assertThat(t.shown("ERRMSG")).isEqualTo("Unable to Update User...");
        assertThat(t.files.get(DataSet.USRSEC).read("USER0001")).isPresent();
    }

    @Test
    @DisplayName("COBIL00C UPDATE-ACCTDAT-FILE: the transaction stays although the balance is not updated")
    void balanceNotUpdated() {
        t.start("COBIL00C").fail(CicsFile.ACCTDAT, Command.REWRITE).press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        assertThat(t.shown("ERRMSG")).isEqualTo("Unable to Update Account...");
        assertThat(t.files.get(DataSet.TRANSACT).records()).hasSize(1);
    }

    @Test
    @DisplayName("COBIL00C WRITE-TRANSACT-FILE: the balance is reduced although the transaction is not written")
    void paymentNotWritten() {
        t.start("COBIL00C").fail(CicsFile.TRANSACT, Command.WRITE).press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        assertThat(t.shown("ERRMSG")).isEqualTo("Unable to Add Bill pay Transaction...");
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CURR_BAL)).isZero();
    }

    @Test
    @DisplayName("COBIL00C READPREV-TRANSACT-FILE: TRAN-ID stays HIGH-VALUES and the ADD fails")
    void lastTransactionNotRead() {
        t.start("COBIL00C").fail(CicsFile.TRANSACT, Command.BROWSE).press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        assertThat(t.terminal.abend()).contains("abend ASRA");
        assertThat(t.files.get(DataSet.TRANSACT).records()).isEmpty();
    }

    @ParameterizedTest(name = "COTRN02C {0} of TRANSACT (READPREV-TRANSACT-FILE, WRITE-TRANSACT-FILE)")
    @CsvSource({"BROWSE,Unable to lookup Transaction...", "WRITE,Unable to Add Transaction..."})
    void transactionNotAdded(Command command, String message) {
        t.start("COTRN02C").fail(CicsFile.TRANSACT, command).press(Aid.ENTER, "ACTIDIN", ACCT, "TTYPCD", "01", "TCATCD", "0001",
                "TRNSRC", "POS", "TDESC", "X", "TRNAMT", "+00000001.00", "TORIGDT", "2022-07-18", "TPROCDT", "2022-07-18",
                "MID", "000000001", "MNAME", "M", "MCITY", "C", "MZIP", "1", "CONFIRM", "Y");
        assertThat(t.shown("ERRMSG")).isEqualTo(message);
        assertThat(t.files.get(DataSet.TRANSACT).records()).isEmpty();
    }

    @Test
    @DisplayName("CORPT00C WIRTE-JOBSUB-TDQ")
    void jobNotSubmitted() {
        t.internalReaderFails = true;
        t.start("CORPT00C").press(Aid.ENTER, "YEARLY", "X", "CONFIRM", "Y");
        assertThat(t.shown("ERRMSG")).isEqualTo("Unable to Write TDQ (JOBS)...");
    }
}
