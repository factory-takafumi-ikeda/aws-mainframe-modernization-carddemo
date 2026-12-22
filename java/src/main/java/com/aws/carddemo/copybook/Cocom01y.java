package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** COCOM01Y: CARDDEMO-COMMAREA, 160 bytes, passed between all online programs. */
public final class Cocom01y {
    private static final Layout.Builder B = Layout.builder("CARDDEMO-COMMAREA");
    public static final Field CDEMO_FROM_TRANID = B.x("CDEMO-FROM-TRANID", 4);
    public static final Field CDEMO_FROM_PROGRAM = B.x("CDEMO-FROM-PROGRAM", 8);
    public static final Field CDEMO_TO_TRANID = B.x("CDEMO-TO-TRANID", 4);
    public static final Field CDEMO_TO_PROGRAM = B.x("CDEMO-TO-PROGRAM", 8);
    public static final Field CDEMO_USER_ID = B.x("CDEMO-USER-ID", 8);
    public static final Field CDEMO_USER_TYPE = B.x("CDEMO-USER-TYPE", 1);
    public static final Field CDEMO_PGM_CONTEXT = B.num("CDEMO-PGM-CONTEXT", "9(01)");
    public static final Field CDEMO_CUST_ID = B.num("CDEMO-CUST-ID", "9(09)");
    public static final Field CDEMO_CUST_FNAME = B.x("CDEMO-CUST-FNAME", 25);
    public static final Field CDEMO_CUST_MNAME = B.x("CDEMO-CUST-MNAME", 25);
    public static final Field CDEMO_CUST_LNAME = B.x("CDEMO-CUST-LNAME", 25);
    public static final Field CDEMO_ACCT_ID = B.num("CDEMO-ACCT-ID", "9(11)");
    public static final Field CDEMO_ACCT_STATUS = B.x("CDEMO-ACCT-STATUS", 1);
    public static final Field CDEMO_CARD_NUM = B.num("CDEMO-CARD-NUM", "9(16)");
    public static final Field CDEMO_LAST_MAP = B.x("CDEMO-LAST-MAP", 7);
    public static final Field CDEMO_LAST_MAPSET = B.x("CDEMO-LAST-MAPSET", 7);
    public static final Layout LAYOUT = B.build(160);

    private Cocom01y() {
    }

    /**
     * The commarea of COTRN00C, COTRN01C, COTRN02C, COBIL00C (CDEMO-CTnn-INFO) and of
     * COUSR00C, COUSR02C, COUSR03C (CDEMO-CUnn-INFO): 05 levels declared after the COPY, so
     * they extend CARDDEMO-COMMAREA. The programs declare the same shape under different names.
     */
    public static final class Paging {
        public final Field first;
        public final Field last;
        public final Field pageNum;
        public final Field nextPageFlag;
        public final Field selectionFlag;
        public final Field selected;
        public final Layout layout;

        /** @param keyLength 16 for transaction IDs, 8 for user IDs. */
        public Paging(String prefix, int keyLength) {
            Layout.Builder b = Layout.builder("CARDDEMO-COMMAREA+" + prefix);
            for (Field f : LAYOUT.fields()) {
                if (f.numeric()) {
                    b.num(f.name(), "9(" + f.length() + ")");
                } else {
                    b.x(f.name(), f.length());
                }
            }
            first = b.x(prefix + "-FIRST", keyLength);
            last = b.x(prefix + "-LAST", keyLength);
            pageNum = b.num(prefix + "-PAGE-NUM", "9(08)");
            nextPageFlag = b.x(prefix + "-NEXT-PAGE-FLG", 1);
            selectionFlag = b.x(prefix + "-SEL-FLG", 1);
            selected = b.x(prefix + "-SELECTED", keyLength);
            layout = b.build(160 + 3 * keyLength + 10);
        }
    }
}
