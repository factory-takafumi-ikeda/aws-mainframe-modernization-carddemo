package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVTRA05Y: TRAN-RECORD, 350 bytes, key TRAN-ID (TRANSACT VSAM KSDS and the SYSTRAN/backup files). */
public final class Cvtra05y {
    private static final Layout.Builder B = Layout.builder("TRAN-RECORD");
    public static final Field TRAN_ID = B.x("TRAN-ID", 16);
    public static final Field TRAN_TYPE_CD = B.x("TRAN-TYPE-CD", 2);
    public static final Field TRAN_CAT_CD = B.num("TRAN-CAT-CD", "9(04)");
    public static final Field TRAN_SOURCE = B.x("TRAN-SOURCE", 10);
    public static final Field TRAN_DESC = B.x("TRAN-DESC", 100);
    public static final Field TRAN_AMT = B.num("TRAN-AMT", "S9(09)V99");
    public static final Field TRAN_MERCHANT_ID = B.num("TRAN-MERCHANT-ID", "9(09)");
    public static final Field TRAN_MERCHANT_NAME = B.x("TRAN-MERCHANT-NAME", 50);
    public static final Field TRAN_MERCHANT_CITY = B.x("TRAN-MERCHANT-CITY", 50);
    public static final Field TRAN_MERCHANT_ZIP = B.x("TRAN-MERCHANT-ZIP", 10);
    public static final Field TRAN_CARD_NUM = B.x("TRAN-CARD-NUM", 16);
    public static final Field TRAN_ORIG_TS = B.x("TRAN-ORIG-TS", 26);
    public static final Field TRAN_PROC_TS = B.x("TRAN-PROC-TS", 26);
    static {
        B.filler(20);
    }
    public static final Layout LAYOUT = B.build(350);

    private Cvtra05y() {
    }
}
