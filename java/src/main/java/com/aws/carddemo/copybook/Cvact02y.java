package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVACT02Y: CARD-RECORD, 150 bytes, key CARD-NUM (CARDDATA VSAM KSDS). */
public final class Cvact02y {
    private static final Layout.Builder B = Layout.builder("CARD-RECORD");
    public static final Field CARD_NUM = B.x("CARD-NUM", 16);
    public static final Field CARD_ACCT_ID = B.num("CARD-ACCT-ID", "9(11)");
    public static final Field CARD_CVV_CD = B.num("CARD-CVV-CD", "9(03)");
    public static final Field CARD_EMBOSSED_NAME = B.x("CARD-EMBOSSED-NAME", 50);
    public static final Field CARD_EXPIRAION_DATE = B.x("CARD-EXPIRAION-DATE", 10);
    public static final Field CARD_ACTIVE_STATUS = B.x("CARD-ACTIVE-STATUS", 1);
    static {
        B.filler(59);
    }
    public static final Layout LAYOUT = B.build(150);

    private Cvact02y() {
    }
}
