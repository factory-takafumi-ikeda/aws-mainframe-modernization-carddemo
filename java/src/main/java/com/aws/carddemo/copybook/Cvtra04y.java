package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVTRA04Y: TRAN-CAT-RECORD, 60 bytes, key TRAN-CAT-KEY (first 6 bytes, TRANCATG VSAM KSDS). */
public final class Cvtra04y {
    private static final Layout.Builder B = Layout.builder("TRAN-CAT-RECORD");
    public static final Field TRAN_TYPE_CD = B.x("TRAN-TYPE-CD", 2);
    public static final Field TRAN_CAT_CD = B.num("TRAN-CAT-CD", "9(04)");
    public static final Field TRAN_CAT_TYPE_DESC = B.x("TRAN-CAT-TYPE-DESC", 50);
    static {
        B.filler(4);
    }
    public static final Layout LAYOUT = B.build(60);
    public static final int KEY_LENGTH = 6;

    private Cvtra04y() {
    }
}
