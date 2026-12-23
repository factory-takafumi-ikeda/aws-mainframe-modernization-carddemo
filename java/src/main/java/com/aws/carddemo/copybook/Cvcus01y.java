package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVCUS01Y: CUSTOMER-RECORD, 500 bytes, key CUST-ID (CUSTDATA VSAM KSDS). */
public final class Cvcus01y {
    private static final Layout.Builder B = Layout.builder("CUSTOMER-RECORD");
    public static final Field CUST_ID = B.num("CUST-ID", "9(09)");
    public static final Field CUST_FIRST_NAME = B.x("CUST-FIRST-NAME", 25);
    public static final Field CUST_MIDDLE_NAME = B.x("CUST-MIDDLE-NAME", 25);
    public static final Field CUST_LAST_NAME = B.x("CUST-LAST-NAME", 25);
    public static final Field CUST_ADDR_LINE_1 = B.x("CUST-ADDR-LINE-1", 50);
    public static final Field CUST_ADDR_LINE_2 = B.x("CUST-ADDR-LINE-2", 50);
    public static final Field CUST_ADDR_LINE_3 = B.x("CUST-ADDR-LINE-3", 50);
    public static final Field CUST_ADDR_STATE_CD = B.x("CUST-ADDR-STATE-CD", 2);
    public static final Field CUST_ADDR_COUNTRY_CD = B.x("CUST-ADDR-COUNTRY-CD", 3);
    public static final Field CUST_ADDR_ZIP = B.x("CUST-ADDR-ZIP", 10);
    public static final Field CUST_PHONE_NUM_1 = B.x("CUST-PHONE-NUM-1", 15);
    public static final Field CUST_PHONE_NUM_2 = B.x("CUST-PHONE-NUM-2", 15);
    public static final Field CUST_SSN = B.num("CUST-SSN", "9(09)");
    public static final Field CUST_GOVT_ISSUED_ID = B.x("CUST-GOVT-ISSUED-ID", 20);
    public static final Field CUST_DOB_YYYY_MM_DD = B.x("CUST-DOB-YYYY-MM-DD", 10);
    public static final Field CUST_EFT_ACCOUNT_ID = B.x("CUST-EFT-ACCOUNT-ID", 10);
    public static final Field CUST_PRI_CARD_HOLDER_IND = B.x("CUST-PRI-CARD-HOLDER-IND", 1);
    public static final Field CUST_FICO_CREDIT_SCORE = B.num("CUST-FICO-CREDIT-SCORE", "9(03)");
    static {
        B.filler(168);
    }
    public static final Layout LAYOUT = B.build(500);

    private Cvcus01y() {
    }
}
