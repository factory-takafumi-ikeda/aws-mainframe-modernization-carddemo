package com.aws.carddemo.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FailingFileControl.Command;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact02y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Rec;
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

    @Test
    @DisplayName("COACTUPC 9600-WRITE-PROCESSING, REWRITE of ACCTDAT")
    void accountNotRewritten() {
        openChangedAccount();
        t.fail(CicsFile.ACCTDAT, Command.REWRITE).press(Aid.PF5);
        updateFailed();
        nothingSaved();
    }

    @Test
    @DisplayName("COACTUPC 9600-WRITE-PROCESSING, REWRITE of CUSTDAT: SYNCPOINT ROLLBACK leaves the account changed")
    void customerNotRewritten() {
        openChangedAccount();
        t.fail(CicsFile.CUSTDAT, Command.REWRITE).press(Aid.PF5);
        updateFailed();
        assertThat(t.account("00000000001").num(Cvact01y.ACCT_CREDIT_LIMIT)).isEqualByComparingTo("1.00");
        assertThat(t.files.get(DataSet.CUSTDATA).read("000000001").orElseThrow()).doesNotContain("Anna ");
    }

    private void updateFailed() {
        assertThat(t.shown("ERRMSG")).isEqualTo("Update of record failed");
        assertThat(t.shown("INFOMSG")).isEqualTo("Changes unsuccessful. Please try again");
    }

    @ParameterizedTest(name = "COACTUPC 9700-CHECK-CHANGE-IN-REC, {0} changed by someone else")
    @CsvSource({"ACCTDATA", "CUSTDATA"})
    void accountChangedByAnotherUser(DataSet changed) {
        openChangedAccount();
        if (changed == DataSet.ACCTDATA) {
            t.balance("00000000001", "77.00");
        } else {
            Rec customer = t.record(DataSet.CUSTDATA, Cvcus01y.LAYOUT, "000000001");
            customer.text(Cvcus01y.CUST_ADDR_LINE_1, "1 New Street");
            t.files.get(DataSet.CUSTDATA).rewrite(customer.raw());
        }
        t.press(Aid.PF5);
        assertThat(t.shown("ERRMSG")).isEqualTo("Record changed by some one else. Please review");
        nothingSaved();
    }

    @Test
    @DisplayName("COCRDUPC 9300-CHECK-CHANGE-IN-REC, card changed by someone else")
    void cardChangedByAnotherUser() {
        t.start("COCRDUPC").press(Aid.ENTER, "ACCTSID", ACCT, "CARDSID", CARD).press(Aid.ENTER, "CRDNAME", "NEW NAME");
        Rec card = t.record(DataSet.CARDDATA, Cvact02y.LAYOUT, CARD);
        card.text(Cvact02y.CARD_EMBOSSED_NAME, "OTHER NAME");
        t.files.get(DataSet.CARDDATA).rewrite(card.raw());
        t.press(Aid.PF5);
        assertThat(t.shown("ERRMSG")).isEqualTo("Record changed by some one else. Please review");
        assertThat(t.shown("CRDNAME")).isEqualTo("OTHER NAME");
        assertThat(t.files.get(DataSet.CARDDATA).read(CARD)).contains(card.raw());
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

    @ParameterizedTest(name = "COBIL00C {0} of TRANSACT ends with {1}: ENDBR after a failed STARTBR, or ADD 1 to HIGH-VALUES after a failed READPREV")
    @CsvSource({"BROWSE,AEIP", "BROWSE_AFTER_START,ASRA"})
    void lastTransactionNotRead(Command command, String abendCode) {
        t.start("COBIL00C").fail(CicsFile.TRANSACT, command).press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        assertThat(t.terminal.abend()).contains("abend " + abendCode);
        assertThat(t.files.get(DataSet.TRANSACT).records()).isEmpty();
    }

    @Test
    @DisplayName("COBIL00C READ-CXACAIX-FILE: the payment goes on without a card number")
    void crossReferenceNotRead() {
        t.start("COBIL00C").fail(CicsFile.CXACAIX, Command.READ).press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        assertThat(t.shown("ERRMSG")).isEqualTo("Payment successful.  Your Transaction ID is 0000000000000001.");
        assertThat(t.record(DataSet.TRANSACT, Cvtra05y.LAYOUT, "0000000000000001").text(Cvtra05y.TRAN_CARD_NUM)).isBlank();
        assertThat(t.account(ACCT).num(Cvact01y.ACCT_CURR_BAL)).isZero();
    }

    @ParameterizedTest(name = "{0} {2} of {1}: NOTFND")
    @CsvSource({
        "COBIL00C,ACCTDAT,READ_UPDATE,Account ID NOT found...",
        "COBIL00C,ACCTDAT,REWRITE,Account ID NOT found...",
        "COUSR02C,USRSEC,READ_UPDATE,Unable to Update User...",
        "COUSR02C,USRSEC,REWRITE,User ID NOT found...",
        "COUSR03C,USRSEC,READ_UPDATE,Unable to Update User...",
        "COUSR03C,USRSEC,DELETE,User ID NOT found...",
    })
    void recordDeletedByAnotherUser(String program, CicsFile file, Command command, String message) {
        t.start(program);
        if (file == CicsFile.ACCTDAT) {
            t.answer(file, command, Resp.NOTFND).press(Aid.ENTER, "ACTIDIN", ACCT, "CONFIRM", "Y");
        } else {
            t.press(Aid.ENTER, "USRIDIN", "USER0001").answer(file, command, Resp.NOTFND);
            if (program.equals("COUSR02C")) {
                t.press(Aid.PF5, "LNAME", "C");
            } else {
                t.press(Aid.PF5);
            }
        }
        assertThat(t.shown("ERRMSG")).isEqualTo(message);
    }

    @ParameterizedTest(name = "{0} READNEXT and READPREV of {1}")
    @CsvSource({"COTRN00C,TRANSACT,Unable to lookup transaction...", "COUSR00C,USRSEC,Unable to lookup User..."})
    void listInterrupted(String program, CicsFile file, String message) {
        for (int i = 1; i <= 25; i++) {
            t.addTransaction(String.format("%016d", i));
            t.addUser(String.format("Z%07d", i));
        }
        t.start(program).press(Aid.PF8).fail(file, Command.BROWSE_AFTER_START).press(Aid.PF7);
        assertThat(t.shown("ERRMSG")).isEqualTo(message);

        OnlineFixture first = new OnlineFixture();
        first.addTransaction("0000000000000001");
        first.fail(file, Command.BROWSE_AFTER_START).start(program);
        assertThat(first.shown("ERRMSG")).isEqualTo(message);
    }

    @Test
    @DisplayName("COCRDLIC 9000-READ-FORWARD and 9100-READ-BACKWARDS: READNEXT and READPREV of CARDDAT")
    void cardListInterrupted() {
        t.start("COCRDLIC").press(Aid.PF8).press(Aid.PF8).fail(CicsFile.CARDDAT, Command.BROWSE_AFTER_START).press(Aid.PF7);
        assertThat(t.shown("ERRMSG")).isEqualTo(fileError("CARDDAT"));
        assertThat(t.shown("CRDNUM1")).isEmpty();

        OnlineFixture first = new OnlineFixture();
        first.fail(CicsFile.CARDDAT, Command.BROWSE_AFTER_START).start("COCRDLIC");
        assertThat(first.shown("ERRMSG")).isEqualTo(fileError("CARDDAT"));
    }

    @ParameterizedTest(name = "COTRN02C {0} of TRANSACT (STARTBR-TRANSACT-FILE, READPREV-TRANSACT-FILE, WRITE-TRANSACT-FILE)")
    @CsvSource({"BROWSE,Unable to lookup Transaction...", "BROWSE_AFTER_START,Unable to lookup Transaction...", "WRITE,Unable to Add Transaction..."})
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
