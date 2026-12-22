package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Csusr01y;
import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Rec;

/**
 * COUSR02C (transaction CU02, map COUSR02): updates a user.
 *
 * <p>UPDATE-USER-INFO does not check the result of READ-USER-SEC-FILE: for a user ID that does
 * not exist, REWRITE is attempted without a record held for update and the final message is
 * "Unable to Update User...".
 */
public final class Cousr02c extends OnlineSupport {

    static final Cocom01y.Paging CU02 = new Cocom01y.Paging("CDEMO-CU02-USRID", 8);

    private static final String[][] REQUIRED = {
        {"USRIDIN", "User ID"}, {"FNAME", "First Name"}, {"LNAME", "Last Name"}, {"PASSWD", "Password"}, {"USRTYPE", "User Type"}};

    private final Rec secUserData = Rec.workingStorage(Csusr01y.LAYOUT);
    private boolean usrModified;

    public Cousr02c() {
        super("COUSR02C", "CU02", "COUSR02", CU02.layout);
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
            map.cursor("USRIDIN");
            String selected = commarea.text(CU02.selected);
            if (!Text.isBlank(selected)) {
                map.set("USRIDIN", selected);
                processEnterKey();
            }
            sendMap();
            return;
        }
        receiveMap();
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> {
                updateUserInfo();
                throw returnToCaller("COADM01C");
            }
            case PF4 -> clearCurrentScreen();
            case PF5 -> updateUserInfo();
            case PF12 -> throw returnTo("COADM01C");
            default -> {
                error(null, CCDA_MSG_INVALID_KEY);
                sendMap();
            }
        }
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        if (map.isBlank("USRIDIN")) {
            error("USRIDIN", "User ID can NOT be empty...");
            sendMap();
            return;
        }
        map.cursor("USRIDIN");
        map.spaces("FNAME", "LNAME", "PASSWD", "USRTYPE");
        readUserSecFile();
        if (!errFlg) {
            map.set("FNAME", secUserData.text(Csusr01y.SEC_USR_FNAME));
            map.set("LNAME", secUserData.text(Csusr01y.SEC_USR_LNAME));
            map.set("PASSWD", secUserData.text(Csusr01y.SEC_USR_PWD));
            map.set("USRTYPE", secUserData.text(Csusr01y.SEC_USR_TYPE));
            sendMap();
        }
    }

    /** UPDATE-USER-INFO. */
    private void updateUserInfo() {
        for (String[] f : REQUIRED) {
            if (map.isBlank(f[0])) {
                error(f[0], f[1] + " can NOT be empty...");
                sendMap();
                return;
            }
        }
        map.cursor("FNAME");
        readUserSecFile();
        change("FNAME", Csusr01y.SEC_USR_FNAME);
        change("LNAME", Csusr01y.SEC_USR_LNAME);
        change("PASSWD", Csusr01y.SEC_USR_PWD);
        change("USRTYPE", Csusr01y.SEC_USR_TYPE);
        if (usrModified) {
            updateUserSecFile();
        } else {
            wsMessage = "Please modify to update ...";
            map.color("ERRMSG", Color.RED);
            sendMap();
        }
    }

    private void change(String screenField, Field field) {
        if (!map.get(screenField).equals(secUserData.text(field))) {
            secUserData.text(field, map.get(screenField));
            usrModified = true;
        }
    }

    /** READ-USER-SEC-FILE (UPDATE). */
    private void readUserSecFile() {
        secUserData.text(Csusr01y.SEC_USR_ID, map.get("USRIDIN"));
        FileControl.Read read = task.files().readUpdate(CicsFile.USRSEC, secUserData.text(Csusr01y.SEC_USR_ID));
        switch (read.resp()) {
            case NORMAL -> {
                secUserData.raw(read.record());
                wsMessage = "Press PF5 key to save your updates ...";
                map.color("ERRMSG", Color.NEUTRAL);
            }
            case NOTFND -> error("USRIDIN", "User ID NOT found...");
            default -> error("FNAME", "Unable to lookup User...");
        }
        sendMap();
    }

    /** UPDATE-USER-SEC-FILE. */
    private void updateUserSecFile() {
        switch (task.files().rewrite(CicsFile.USRSEC, secUserData.raw())) {
            case NORMAL -> {
                map.color("ERRMSG", Color.GREEN);
                wsMessage = "User " + Text.upTo(secUserData.text(Csusr01y.SEC_USR_ID), " ") + " has been updated ...";
            }
            case NOTFND -> error("USRIDIN", "User ID NOT found...");
            default -> error("FNAME", "Unable to Update User...");
        }
        sendMap();
    }

    /** CLEAR-CURRENT-SCREEN and INITIALIZE-ALL-FIELDS. */
    private void clearCurrentScreen() {
        map.cursor("USRIDIN");
        map.spaces("USRIDIN", "FNAME", "LNAME", "PASSWD", "USRTYPE");
        wsMessage = "";
        sendMap();
    }
}
