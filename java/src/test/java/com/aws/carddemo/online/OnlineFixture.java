package com.aws.carddemo.online;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.batch.RecordFiles;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FailingFileControl;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Programs;
import com.aws.carddemo.cics.Region;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cics.Terminal;
import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One terminal on the data of app/data/ASCII, which a test can change before it starts a program. */
final class OnlineFixture {

    private static final Path ASCII = Path.of("../app/data/ASCII");

    final Map<DataSet, IndexedFile> files = new EnumMap<>(DataSet.class);
    final List<String> jobs = new ArrayList<>();
    final Terminal terminal = new Terminal();
    private final Region region = new Region(CobolClock.fixed("2022071812345678"), this::submit);
    private final FailingFileControl fileControl = new FailingFileControl(files::get);
    boolean internalReaderFails;

    OnlineFixture() {
        for (DataSet ds : List.of(DataSet.ACCTDATA, DataSet.CARDDATA, DataSet.CARDXREF, DataSet.CUSTDATA)) {
            IndexedFile f = ds.newIndexedFile();
            f.load(RecordFiles.read(ASCII.resolve(ds.fileName()), ds.recordLength()));
            files.put(ds, f);
        }
        files.put(DataSet.TRANSACT, DataSet.TRANSACT.newIndexedFile());
        IndexedFile users = DataSet.USRSEC.newIndexedFile();
        users.load(InitialUsers.records());
        files.put(DataSet.USRSEC, users);
    }

    private void submit(List<String> jcl) {
        if (internalReaderFails) {
            throw new FileControl.IoError("JOBS", null);
        }
        jobs.addAll(jcl);
    }

    OnlineFixture fail(CicsFile file, FailingFileControl.Command command) {
        fileControl.fail(file, command);
        return this;
    }

    OnlineFixture answer(CicsFile file, FailingFileControl.Command command, Resp resp) {
        fileControl.answer(file, command, resp);
        return this;
    }

    void addTransaction(String id) {
        Rec r = Rec.workingStorage(Cvtra05y.LAYOUT);
        r.text(Cvtra05y.TRAN_ID, id);
        files.get(DataSet.TRANSACT).write(r.raw());
    }

    void addUser(String id) {
        files.get(DataSet.USRSEC).write(Text.move(id, 8) + Text.move("First", 20) + Text.move("Last", 20) + "PASSWORDU" + " ".repeat(23));
    }

    /** Enters the program from the main menu. */
    OnlineFixture start(String program) {
        Rec commarea = Rec.workingStorage(Cocom01y.LAYOUT);
        commarea.text(Cocom01y.CDEMO_FROM_TRANID, "CM00");
        commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, "COMEN01C");
        commarea.text(Cocom01y.CDEMO_USER_ID, "USER0001");
        commarea.text(Cocom01y.CDEMO_USER_TYPE, "U");
        terminal.next(Programs.transactionOf(program), commarea.raw());
        return press(Aid.ENTER);
    }

    /** Presses a key after typing {@code fieldsAndValues} (name, value, name, value, ...). */
    OnlineFixture press(Aid aid, String... fieldsAndValues) {
        Map<String, String> typed = new LinkedHashMap<>();
        for (int i = 0; i < fieldsAndValues.length; i += 2) {
            typed.put(fieldsAndValues[i], fieldsAndValues[i + 1]);
        }
        region.run(terminal, aid, typed, fileControl);
        return this;
    }

    String shown(String field) {
        return terminal.screen().cell(field).value();
    }

    Rec record(DataSet ds, Layout layout, String key) {
        return Rec.of(layout, files.get(ds).read(key).orElseThrow());
    }

    Rec account(String id) {
        return record(DataSet.ACCTDATA, Cvact01y.LAYOUT, id);
    }

    void balance(String accountId, String amount) {
        Rec r = account(accountId);
        r.num(Cvact01y.ACCT_CURR_BAL, new BigDecimal(amount));
        files.get(DataSet.ACCTDATA).rewrite(r.raw());
    }

    void addAccount(String id, String balance) {
        Rec r = account("00000000001");
        r.text(Cvact01y.ACCT_ID, id);
        r.num(Cvact01y.ACCT_CURR_BAL, new BigDecimal(balance));
        files.get(DataSet.ACCTDATA).write(r.raw());
    }

    void addXref(String card, String customerId, String accountId) {
        Rec r = Rec.workingStorage(Cvact03y.LAYOUT);
        r.text(Cvact03y.XREF_CARD_NUM, card);
        r.text(Cvact03y.XREF_CUST_ID, customerId);
        r.text(Cvact03y.XREF_ACCT_ID, accountId);
        files.get(DataSet.CARDXREF).write(r.raw());
    }

    /** Gives a customer a FICO score, phone numbers and a ZIP code that COACTUPC accepts. */
    void makeAcceptable(String customerId) {
        Rec r = record(DataSet.CUSTDATA, Cvcus01y.LAYOUT, customerId);
        r.num(Cvcus01y.CUST_FICO_CREDIT_SCORE, 700);
        r.text(Cvcus01y.CUST_PHONE_NUM_1, "(908)555-0100");
        r.text(Cvcus01y.CUST_PHONE_NUM_2, "(908)555-0101");
        r.text(Cvcus01y.CUST_ADDR_ZIP, "27601");
        files.get(DataSet.CUSTDATA).rewrite(r.raw());
    }

    void group(String accountId, String zip, String group) {
        Rec r = account(accountId);
        r.text(Cvact01y.ACCT_ADDR_ZIP, zip);
        r.text(Cvact01y.ACCT_GROUP_ID, group);
        files.get(DataSet.ACCTDATA).rewrite(r.raw());
    }
}
