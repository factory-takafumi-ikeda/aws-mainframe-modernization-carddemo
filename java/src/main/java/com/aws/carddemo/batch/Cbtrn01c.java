package com.aws.carddemo.batch;

import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvtra06y;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.util.List;
import java.util.Optional;

/**
 * CBTRN01C: checks the card and account of every daily transaction and displays the result.
 * No JCL runs it.
 *
 * <p>The lookup is not skipped at end of file, so the last transaction is checked twice.
 * CUSTFILE, CARDFILE and TRANFILE are only opened and closed by the original.
 */
public final class Cbtrn01c implements BatchProgram {

    @Override
    public String programId() {
        return "CBTRN01C";
    }

    /** MAIN-PARA. */
    @Override
    public int run(BatchEnvironment env, String parm) {
        env.display("START OF EXECUTION OF PROGRAM CBTRN01C");
        List<String> dalytranFile = env.readSequential(DataSet.DALYTRAN);
        IndexedFile xrefFile = env.openInput(DataSet.CARDXREF);
        IndexedFile accountFile = env.openInput(DataSet.ACCTDATA);
        Rec dalytranRecord = Rec.workingStorage(Cvtra06y.LAYOUT);
        for (String record : dalytranFile) {
            dalytranRecord.raw(record);
            env.display(record);
            verify(env, dalytranRecord, xrefFile, accountFile);
        }
        verify(env, dalytranRecord, xrefFile, accountFile);
        env.display("END OF EXECUTION OF PROGRAM CBTRN01C");
        return 0;
    }

    private static void verify(BatchEnvironment env, Rec dalytran, IndexedFile xrefFile, IndexedFile accountFile) {
        String cardNum = dalytran.text(Cvtra06y.DALYTRAN_CARD_NUM);
        // 2000-LOOKUP-XREF
        Optional<String> found = xrefFile.read(cardNum);
        if (found.isEmpty()) {
            env.display("INVALID CARD NUMBER FOR XREF");
            env.display("CARD NUMBER " + cardNum + " COULD NOT BE VERIFIED. SKIPPING TRANSACTION ID-"
                    + dalytran.text(Cvtra06y.DALYTRAN_ID));
            return;
        }
        Rec xref = Rec.of(Cvact03y.LAYOUT, found.get());
        String acctId = xref.text(Cvact03y.XREF_ACCT_ID);
        env.display("SUCCESSFUL READ OF XREF");
        env.display("CARD NUMBER: " + xref.text(Cvact03y.XREF_CARD_NUM));
        env.display("ACCOUNT ID : " + acctId);
        env.display("CUSTOMER ID: " + xref.text(Cvact03y.XREF_CUST_ID));
        // 3000-READ-ACCOUNT
        if (accountFile.read(acctId).isPresent()) {
            env.display("SUCCESSFUL READ OF ACCOUNT FILE");
        } else {
            env.display("INVALID ACCOUNT NUMBER FOUND");
            env.display("ACCOUNT " + acctId + " NOT FOUND");
        }
    }
}
