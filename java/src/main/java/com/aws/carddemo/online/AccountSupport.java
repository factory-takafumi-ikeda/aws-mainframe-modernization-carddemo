package com.aws.carddemo.online;

import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cobol.EditedPicture;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;

/** The reads that COACTVWC and COACTUPC have in common: card cross-reference, account and customer. */
abstract class AccountSupport extends AccountCardSupport {

    /** PICOUT of the amounts in COACTVW, and WS-EDIT-CURRENCY-9-2-F of COACTUPC. */
    static final EditedPicture AMOUNT = EditedPicture.of("+ZZZ,ZZZ,ZZZ.99");

    final Rec cardXrefRecord = Rec.workingStorage(Cvact03y.LAYOUT);
    final Rec accountRecord = Rec.workingStorage(Cvact01y.LAYOUT);
    final Rec customerRecord = Rec.workingStorage(Cvcus01y.LAYOUT);
    /** FOUND-ACCT-IN-MASTER and FOUND-CUST-IN-MASTER. */
    boolean foundAcct;
    boolean foundCust;

    private final String crossRefText;

    /** @param crossRefText the blanks in "Cross ref file.  Resp:" differ between the programs */
    AccountSupport(String program, String transid, String mapset, Layout progCommarea, String crossRefText) {
        super(program, transid, mapset, progCommarea);
        this.crossRefText = crossRefText;
    }

    /**
     * 9000-READ-ACCT. The customer is read even when the account is missing: the programs test
     * DID-NOT-FIND-ACCT-IN-ACCTDAT, a message text that no statement ever sets.
     *
     * @return false when the cross-reference has no usable record
     */
    boolean readAccount(String acctId) {
        if (!getCardXrefByAcct(acctId)) {
            return false;
        }
        getAcctDataByAcct(acctId);
        getCustDataByCust(commarea.text(Cocom01y.CDEMO_CUST_ID));
        return true;
    }

    /** 9200-GETCARDXREF-BYACCT. An account with several cards gives DUPKEY, which is WHEN OTHER. */
    private boolean getCardXrefByAcct(String acctId) {
        FileControl.Read read = read(CicsFile.CXACAIX, acctId);
        if (read.resp() == Resp.NORMAL) {
            cardXrefRecord.raw(read.record());
            commarea.text(Cocom01y.CDEMO_CUST_ID, cardXrefRecord.text(Cvact03y.XREF_CUST_ID));
            commarea.text(Cocom01y.CDEMO_CARD_NUM, cardXrefRecord.text(Cvact03y.XREF_CARD_NUM));
            return true;
        }
        inputError = true;
        acctFilter = Flag.NOT_OK;
        notRead(CicsFile.CXACAIX, read.resp(), "Account:" + acctId + " not found in" + crossRefText, " Reas:");
        return false;
    }

    /** 9300-GETACCTDATA-BYACCT. */
    private void getAcctDataByAcct(String acctId) {
        FileControl.Read read = read(CicsFile.ACCTDAT, acctId);
        if (read.resp() == Resp.NORMAL) {
            accountRecord.raw(read.record());
            foundAcct = true;
            return;
        }
        inputError = true;
        acctFilter = Flag.NOT_OK;
        notRead(CicsFile.ACCTDAT, read.resp(), "Account:" + acctId + " not found in Acct Master file.Resp:", " Reas:");
    }

    /** 9400-GETCUSTDATA-BYCUST. */
    private void getCustDataByCust(String custId) {
        FileControl.Read read = read(CicsFile.CUSTDAT, custId);
        if (read.resp() == Resp.NORMAL) {
            customerRecord.raw(read.record());
            foundCust = true;
            return;
        }
        inputError = true;
        notRead(CicsFile.CUSTDAT, read.resp(), "CustId:" + custId + " not found in customer master.Resp: ", " REAS:");
    }

    private void notRead(CicsFile file, Resp resp, String notFound, String reasonLabel) {
        if (resp == Resp.NOTFND) {
            firstMsg(notFound + respX(resp.code()) + reasonLabel + respX(resp.code2()));
        } else {
            returnMsg(fileError("READ", file, resp));
        }
    }
}
