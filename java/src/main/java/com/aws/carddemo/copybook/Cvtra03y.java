package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CVTRA03Y: TRAN-TYPE-RECORD, 60 bytes, key TRAN-TYPE (TRANTYPE VSAM KSDS). */
public final class Cvtra03y {
    private static final Layout.Builder B = Layout.builder("TRAN-TYPE-RECORD");
    public static final Field TRAN_TYPE = B.x("TRAN-TYPE", 2);
    public static final Field TRAN_TYPE_DESC = B.x("TRAN-TYPE-DESC", 50);
    static {
        B.filler(8);
    }
    public static final Layout LAYOUT = B.build(60);

    private Cvtra03y() {
    }
}
