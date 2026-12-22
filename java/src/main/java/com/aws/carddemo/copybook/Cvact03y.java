package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVACT03Y: CARD-XREF-RECORD, 50 bytes, key XREF-CARD-NUM, alternate key XREF-ACCT-ID. */
public final class Cvact03y {
    private static final Layout.Builder B = Layout.builder("CARD-XREF-RECORD");
    public static final Field XREF_CARD_NUM = B.x("XREF-CARD-NUM", 16);
    public static final Field XREF_CUST_ID = B.num("XREF-CUST-ID", "9(09)");
    public static final Field XREF_ACCT_ID = B.num("XREF-ACCT-ID", "9(11)");
    static {
        B.filler(14);
    }
    public static final Layout LAYOUT = B.build(50);

    private Cvact03y() {
    }
}
