package com.aws.carddemo.online;

import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Csusr01y;
import com.aws.carddemo.record.Rec;

/** COSGN00C (transaction CC00, map COSGN00): sign-on. */
public final class Cosgn00c extends OnlineSupport {

    private final Rec secUserData = Rec.workingStorage(Csusr01y.LAYOUT);

    public Cosgn00c() {
        super("COSGN00C", "CC00", "COSGN00");
    }

    @Override
    void procedureDivision() {
        if (noCommarea()) {
            map.lowValues();
            map.cursor("USERID");
            sendSignonScreen();
            return;
        }
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> {
                task.sendText(CCDA_MSG_THANK_YOU);
                throw task.endConversation();
            }
            default -> {
                error(null, CCDA_MSG_INVALID_KEY);
                sendSignonScreen();
            }
        }
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        receiveMap();
        if (map.isBlank("USERID")) {
            error("USERID", "Please enter User ID ...");
            sendSignonScreen();
        } else if (map.isBlank("PASSWD")) {
            error("PASSWD", "Please enter Password ...");
            sendSignonScreen();
        }
        String wsUserId = Text.upperCase(map.get("USERID"));
        commarea.text(Cocom01y.CDEMO_USER_ID, wsUserId);
        String wsUserPwd = Text.upperCase(map.get("PASSWD"));
        if (!errFlg) {
            readUserSecFile(wsUserId, wsUserPwd);
        }
    }

    private void sendSignonScreen() {
        map.set("APPLID", "CARDDEMO");
        map.set("SYSID", "JAVA");
        sendMap();
    }

    /** READ-USER-SEC-FILE. */
    private void readUserSecFile(String wsUserId, String wsUserPwd) {
        FileControl.Read read = task.files().read(CicsFile.USRSEC, wsUserId);
        switch (read.resp()) {
            case NORMAL -> {
                secUserData.raw(read.record());
                if (!secUserData.text(Csusr01y.SEC_USR_PWD).equals(wsUserPwd)) {
                    wsMessage = "Wrong Password. Try again ...";
                    map.cursor("PASSWD");
                    sendSignonScreen();
                    return;
                }
                commarea.text(Cocom01y.CDEMO_FROM_TRANID, wsTranid);
                commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, wsPgmname);
                commarea.text(Cocom01y.CDEMO_USER_ID, wsUserId);
                commarea.text(Cocom01y.CDEMO_USER_TYPE, secUserData.text(Csusr01y.SEC_USR_TYPE));
                commarea.num(Cocom01y.CDEMO_PGM_CONTEXT, 0);
                boolean admin = commarea.text(Cocom01y.CDEMO_USER_TYPE).equals("A");
                throw task.xctl(admin ? "COADM01C" : "COMEN01C", commarea.raw());
            }
            case NOTFND -> error("USERID", "User not found. Try again ...");
            default -> error("USERID", "Unable to verify the User ...");
        }
        sendSignonScreen();
    }
}
