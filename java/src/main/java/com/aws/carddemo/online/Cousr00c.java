package com.aws.carddemo.online;

import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Csusr01y;
import com.aws.carddemo.record.Rec;

/** COUSR00C (transaction CU00, map COUSR00): lists the users of USRSEC. */
public final class Cousr00c extends ListSupport {

    private final Rec secUserData = Rec.workingStorage(Csusr01y.LAYOUT);

    public Cousr00c() {
        super("COUSR00C", "CU00", "COUSR00", new Cocom01y.Paging("CDEMO-CU00-USRID", 8), CicsFile.USRSEC, "USRIDIN", "USRID",
                "Unable to lookup User...");
    }

    @Override
    String previousProgram() {
        return "COADM01C";
    }

    @Override
    String programFor(String selection) {
        return switch (selection) {
            case "U", "u" -> "COUSR02C";
            case "D", "d" -> "COUSR03C";
            default -> null;
        };
    }

    @Override
    String invalidSelectionMessage() {
        return "Invalid selection. Valid values are U and D";
    }

    @Override
    String checkSearchKey(String value) {
        return null;
    }

    @Override
    void record(String data) {
        secUserData.raw(data);
    }

    /** POPULATE-USER-DATA. */
    @Override
    void populate(int row) {
        map.set("FNAME" + two(row), secUserData.text(Csusr01y.SEC_USR_FNAME));
        map.set("LNAME" + two(row), secUserData.text(Csusr01y.SEC_USR_LNAME));
        map.set("UTYPE" + two(row), secUserData.text(Csusr01y.SEC_USR_TYPE));
    }

    /** INITIALIZE-USER-DATA. */
    @Override
    void clear(int row) {
        map.spaces("FNAME" + two(row), "LNAME" + two(row), "UTYPE" + two(row));
    }
}
