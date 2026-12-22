package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Csusr01y;
import com.aws.carddemo.record.Rec;

/** COUSR01C (transaction CU01, map COUSR01): adds a user. */
public final class Cousr01c extends OnlineSupport {

    private static final String[][] REQUIRED = {
        {"FNAME", "First Name"}, {"LNAME", "Last Name"}, {"USERID", "User ID"}, {"PASSWD", "Password"}, {"USRTYPE", "User Type"}};

    private final Rec secUserData = Rec.workingStorage(Csusr01y.LAYOUT);

    public Cousr01c() {
        super("COUSR01C", "CU01", "COUSR01");
    }

    @Override
    void procedureDivision() {
        if (noCommarea()) {
            throw returnTo("COSGN00C");
        }
        loadCommarea();
        if (!reenter()) {
            setReenter();
            map.lowValues();
            map.cursor("FNAME");
            sendMap();
            return;
        }
        receiveMap();
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> throw returnTo("COADM01C");
            case PF4 -> {
                initializeAllFields();
                sendMap();
            }
            default -> {
                error("FNAME", CCDA_MSG_INVALID_KEY);
                sendMap();
            }
        }
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        for (String[] f : REQUIRED) {
            if (map.isBlank(f[0])) {
                error(f[0], f[1] + " can NOT be empty...");
                sendMap();
                return;
            }
        }
        map.cursor("FNAME");
        secUserData.text(Csusr01y.SEC_USR_ID, map.get("USERID"));
        secUserData.text(Csusr01y.SEC_USR_FNAME, map.get("FNAME"));
        secUserData.text(Csusr01y.SEC_USR_LNAME, map.get("LNAME"));
        secUserData.text(Csusr01y.SEC_USR_PWD, map.get("PASSWD"));
        secUserData.text(Csusr01y.SEC_USR_TYPE, map.get("USRTYPE"));
        writeUserSecFile();
    }

    /** WRITE-USER-SEC-FILE. */
    private void writeUserSecFile() {
        switch (task.files().write(CicsFile.USRSEC, secUserData.raw())) {
            case NORMAL -> {
                initializeAllFields();
                map.color("ERRMSG", Color.GREEN);
                wsMessage = "User " + Text.upTo(secUserData.text(Csusr01y.SEC_USR_ID), " ") + " has been added ...";
            }
            case DUPKEY, DUPREC -> error("USERID", "User ID already exist...");
            default -> error("FNAME", "Unable to Add User...");
        }
        sendMap();
    }

    /** INITIALIZE-ALL-FIELDS. */
    private void initializeAllFields() {
        map.cursor("FNAME");
        map.spaces("USERID", "FNAME", "LNAME", "PASSWD", "USRTYPE");
        wsMessage = "";
    }
}
