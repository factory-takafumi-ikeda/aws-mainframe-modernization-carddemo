package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Csusr01y;
import com.aws.carddemo.record.Rec;

/**
 * COUSR03C (transaction CU03, map COUSR03): deletes a user.
 *
 * <p>DELETE-USER-INFO does not check the result of READ-USER-SEC-FILE, and a failed DELETE
 * reports "Unable to Update User...", as in the original program.
 */
public final class Cousr03c extends OnlineSupport {

    static final Cocom01y.Paging CU03 = new Cocom01y.Paging("CDEMO-CU03-USRID", 8);

    private final Rec secUserData = Rec.workingStorage(Csusr01y.LAYOUT);

    public Cousr03c() {
        super("COUSR03C", "CU03", "COUSR03", CU03.layout);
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
            String selected = commarea.text(CU03.selected);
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
            case PF3 -> throw returnToCaller("COADM01C");
            case PF4 -> {
                initializeAllFields();
                sendMap();
            }
            case PF5 -> deleteUserInfo();
            case PF12 -> throw returnTo("COADM01C");
            default -> {
                error(null, CCDA_MSG_INVALID_KEY);
                sendMap();
            }
        }
    }

    private boolean userIdMissing() {
        map.cursor("USRIDIN");
        if (map.isBlank("USRIDIN")) {
            error("USRIDIN", "User ID can NOT be empty...");
            sendMap();
        }
        return errFlg;
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        if (userIdMissing()) {
            return;
        }
        map.spaces("FNAME", "LNAME", "USRTYPE");
        readUserSecFile();
        if (!errFlg) {
            map.set("FNAME", secUserData.text(Csusr01y.SEC_USR_FNAME));
            map.set("LNAME", secUserData.text(Csusr01y.SEC_USR_LNAME));
            map.set("USRTYPE", secUserData.text(Csusr01y.SEC_USR_TYPE));
            sendMap();
        }
    }

    /** DELETE-USER-INFO. */
    private void deleteUserInfo() {
        if (userIdMissing()) {
            return;
        }
        readUserSecFile();
        deleteUserSecFile();
    }

    /** READ-USER-SEC-FILE (UPDATE). */
    private void readUserSecFile() {
        secUserData.text(Csusr01y.SEC_USR_ID, map.get("USRIDIN"));
        FileControl.Read read = task.files().readUpdate(CicsFile.USRSEC, secUserData.text(Csusr01y.SEC_USR_ID));
        switch (read.resp()) {
            case NORMAL -> {
                secUserData.raw(read.record());
                wsMessage = "Press PF5 key to delete this user ...";
                map.color("ERRMSG", Color.NEUTRAL);
            }
            case NOTFND -> error("USRIDIN", "User ID NOT found...");
            default -> error("FNAME", "Unable to lookup User...");
        }
        sendMap();
    }

    /** DELETE-USER-SEC-FILE. */
    private void deleteUserSecFile() {
        switch (task.files().delete(CicsFile.USRSEC)) {
            case NORMAL -> {
                initializeAllFields();
                map.color("ERRMSG", Color.GREEN);
                wsMessage = "User " + Text.upTo(secUserData.text(Csusr01y.SEC_USR_ID), " ") + " has been deleted ...";
            }
            case NOTFND -> error("USRIDIN", "User ID NOT found...");
            default -> error("FNAME", "Unable to Update User...");
        }
        sendMap();
    }

    /** INITIALIZE-ALL-FIELDS. */
    private void initializeAllFields() {
        map.cursor("USRIDIN");
        map.spaces("USRIDIN", "FNAME", "LNAME", "USRTYPE");
        wsMessage = "";
    }
}
