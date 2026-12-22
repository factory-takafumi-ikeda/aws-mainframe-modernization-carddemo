package com.aws.carddemo.cics;

import com.aws.carddemo.batch.DataSet;

/**
 * CICS FILE definitions of the CARDDEMO group (app/csd/CARDDEMO.CSD) and the data set, or the
 * alternate index path of a data set, behind each one.
 */
public enum CicsFile {
    ACCTDAT(DataSet.ACCTDATA, false),
    CARDDAT(DataSet.CARDDATA, false),
    /** CARDDATA by CARD-ACCT-ID. */
    CARDAIX(DataSet.CARDDATA, true),
    CCXREF(DataSet.CARDXREF, false),
    /** CARDXREF by XREF-ACCT-ID. */
    CXACAIX(DataSet.CARDXREF, true),
    CUSTDAT(DataSet.CUSTDATA, false),
    TRANSACT(DataSet.TRANSACT, false),
    USRSEC(DataSet.USRSEC, false);

    private final DataSet dataSet;
    private final boolean alternate;

    CicsFile(DataSet dataSet, boolean alternate) {
        this.dataSet = dataSet;
        this.alternate = alternate;
    }

    public DataSet dataSet() {
        return dataSet;
    }

    public boolean alternate() {
        return alternate;
    }
}
