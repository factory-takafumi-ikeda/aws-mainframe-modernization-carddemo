package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVACT01Y: ACCOUNT-RECORD, 300 bytes, key ACCT-ID (ACCTDATA VSAM KSDS). */
public final class Cvact01y {
    private static final Layout.Builder B = Layout.builder("ACCOUNT-RECORD");
    public static final Field ACCT_ID = B.num("ACCT-ID", "9(11)");
    public static final Field ACCT_ACTIVE_STATUS = B.x("ACCT-ACTIVE-STATUS", 1);
    public static final Field ACCT_CURR_BAL = B.num("ACCT-CURR-BAL", "S9(10)V99");
    public static final Field ACCT_CREDIT_LIMIT = B.num("ACCT-CREDIT-LIMIT", "S9(10)V99");
    public static final Field ACCT_CASH_CREDIT_LIMIT = B.num("ACCT-CASH-CREDIT-LIMIT", "S9(10)V99");
    public static final Field ACCT_OPEN_DATE = B.x("ACCT-OPEN-DATE", 10);
    public static final Field ACCT_EXPIRAION_DATE = B.x("ACCT-EXPIRAION-DATE", 10);
    public static final Field ACCT_REISSUE_DATE = B.x("ACCT-REISSUE-DATE", 10);
    public static final Field ACCT_CURR_CYC_CREDIT = B.num("ACCT-CURR-CYC-CREDIT", "S9(10)V99");
    public static final Field ACCT_CURR_CYC_DEBIT = B.num("ACCT-CURR-CYC-DEBIT", "S9(10)V99");
    public static final Field ACCT_ADDR_ZIP = B.x("ACCT-ADDR-ZIP", 10);
    public static final Field ACCT_GROUP_ID = B.x("ACCT-GROUP-ID", 10);
    static {
        B.filler(178);
    }
    public static final Layout LAYOUT = B.build(300);

    private Cvact01y() {
    }
}
