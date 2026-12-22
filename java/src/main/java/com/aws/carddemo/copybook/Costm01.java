package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** COSTM01: TRNX-RECORD, 350 bytes, key TRNX-CARD-NUM and TRNX-ID (TRXFL VSAM KSDS). */
public final class Costm01 {
    private static final Layout.Builder B = Layout.builder("TRNX-RECORD");
    public static final Field TRNX_CARD_NUM = B.x("TRNX-CARD-NUM", 16);
    public static final Field TRNX_ID = B.x("TRNX-ID", 16);
    public static final Field TRNX_TYPE_CD = B.x("TRNX-TYPE-CD", 2);
    public static final Field TRNX_CAT_CD = B.num("TRNX-CAT-CD", "9(04)");
    public static final Field TRNX_SOURCE = B.x("TRNX-SOURCE", 10);
    public static final Field TRNX_DESC = B.x("TRNX-DESC", 100);
    public static final Field TRNX_AMT = B.num("TRNX-AMT", "S9(09)V99");
    public static final Field TRNX_MERCHANT_ID = B.num("TRNX-MERCHANT-ID", "9(09)");
    public static final Field TRNX_MERCHANT_NAME = B.x("TRNX-MERCHANT-NAME", 50);
    public static final Field TRNX_MERCHANT_CITY = B.x("TRNX-MERCHANT-CITY", 50);
    public static final Field TRNX_MERCHANT_ZIP = B.x("TRNX-MERCHANT-ZIP", 10);
    public static final Field TRNX_ORIG_TS = B.x("TRNX-ORIG-TS", 26);
    public static final Field TRNX_PROC_TS = B.x("TRNX-PROC-TS", 26);
    static {
        B.filler(20);
    }
    public static final Layout LAYOUT = B.build(350);

    private Costm01() {
    }
}
