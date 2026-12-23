package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVTRA06Y: DALYTRAN-RECORD, 350 bytes (daily transaction input, same layout as TRAN-RECORD). */
public final class Cvtra06y {
    private static final Layout.Builder B = Layout.builder("DALYTRAN-RECORD");
    public static final Field DALYTRAN_ID = B.x("DALYTRAN-ID", 16);
    public static final Field DALYTRAN_TYPE_CD = B.x("DALYTRAN-TYPE-CD", 2);
    public static final Field DALYTRAN_CAT_CD = B.num("DALYTRAN-CAT-CD", "9(04)");
    public static final Field DALYTRAN_SOURCE = B.x("DALYTRAN-SOURCE", 10);
    public static final Field DALYTRAN_DESC = B.x("DALYTRAN-DESC", 100);
    public static final Field DALYTRAN_AMT = B.num("DALYTRAN-AMT", "S9(09)V99");
    public static final Field DALYTRAN_MERCHANT_ID = B.num("DALYTRAN-MERCHANT-ID", "9(09)");
    public static final Field DALYTRAN_MERCHANT_NAME = B.x("DALYTRAN-MERCHANT-NAME", 50);
    public static final Field DALYTRAN_MERCHANT_CITY = B.x("DALYTRAN-MERCHANT-CITY", 50);
    public static final Field DALYTRAN_MERCHANT_ZIP = B.x("DALYTRAN-MERCHANT-ZIP", 10);
    public static final Field DALYTRAN_CARD_NUM = B.x("DALYTRAN-CARD-NUM", 16);
    public static final Field DALYTRAN_ORIG_TS = B.x("DALYTRAN-ORIG-TS", 26);
    public static final Field DALYTRAN_PROC_TS = B.x("DALYTRAN-PROC-TS", 26);
    static {
        B.filler(20);
    }
    public static final Layout LAYOUT = B.build(350);

    private Cvtra06y() {
    }
}
