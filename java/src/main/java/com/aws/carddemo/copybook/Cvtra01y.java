package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVTRA01Y: TRAN-CAT-BAL-RECORD, 50 bytes, key TRAN-CAT-KEY (first 17 bytes, TCATBALF VSAM KSDS). */
public final class Cvtra01y {
    private static final Layout.Builder B = Layout.builder("TRAN-CAT-BAL-RECORD");
    public static final Field TRANCAT_ACCT_ID = B.num("TRANCAT-ACCT-ID", "9(11)");
    public static final Field TRANCAT_TYPE_CD = B.x("TRANCAT-TYPE-CD", 2);
    public static final Field TRANCAT_CD = B.num("TRANCAT-CD", "9(04)");
    public static final Field TRAN_CAT_BAL = B.num("TRAN-CAT-BAL", "S9(09)V99");
    static {
        B.filler(22);
    }
    public static final Layout LAYOUT = B.build(50);
    public static final int KEY_LENGTH = 17;

    private Cvtra01y() {
    }
}
