package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** CSUSR01Y: SEC-USER-DATA, 80 bytes, key SEC-USR-ID (USRSEC VSAM KSDS). */
public final class Csusr01y {
    private static final Layout.Builder B = Layout.builder("SEC-USER-DATA");
    public static final Field SEC_USR_ID = B.x("SEC-USR-ID", 8);
    public static final Field SEC_USR_FNAME = B.x("SEC-USR-FNAME", 20);
    public static final Field SEC_USR_LNAME = B.x("SEC-USR-LNAME", 20);
    public static final Field SEC_USR_PWD = B.x("SEC-USR-PWD", 8);
    public static final Field SEC_USR_TYPE = B.x("SEC-USR-TYPE", 1);
    public static final Field SEC_USR_FILLER = B.x("SEC-USR-FILLER", 23);
    public static final Layout LAYOUT = B.build(80);

    private Csusr01y() {
    }
}
