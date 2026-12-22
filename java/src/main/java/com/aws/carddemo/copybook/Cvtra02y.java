package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVTRA02Y: DIS-GROUP-RECORD, 50 bytes, key DIS-GROUP-KEY (first 16 bytes, DISCGRP VSAM KSDS). */
public final class Cvtra02y {
    private static final Layout.Builder B = Layout.builder("DIS-GROUP-RECORD");
    public static final Field DIS_ACCT_GROUP_ID = B.x("DIS-ACCT-GROUP-ID", 10);
    public static final Field DIS_TRAN_TYPE_CD = B.x("DIS-TRAN-TYPE-CD", 2);
    public static final Field DIS_TRAN_CAT_CD = B.num("DIS-TRAN-CAT-CD", "9(04)");
    public static final Field DIS_INT_RATE = B.num("DIS-INT-RATE", "S9(04)V99");
    static {
        B.filler(28);
    }
    public static final Layout LAYOUT = B.build(50);
    public static final int KEY_LENGTH = 16;

    private Cvtra02y() {
    }
}
