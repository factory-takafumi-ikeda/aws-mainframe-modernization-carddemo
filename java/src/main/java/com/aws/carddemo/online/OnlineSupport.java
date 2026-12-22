package com.aws.carddemo.online;

import com.aws.carddemo.bms.BmsParser;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cics.SymbolicMap;
import com.aws.carddemo.cics.Task;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;

/**
 * Working storage and paragraphs that the CardDemo online programs repeat: WS-MESSAGE,
 * WS-ERR-FLG, CARDDEMO-COMMAREA, POPULATE-HEADER-INFO, RETURN-TO-PREV-SCREEN, SEND and RECEIVE.
 *
 * <p>In most programs the SEND paragraph does not return to CICS, so statements after a
 * {@code PERFORM SEND-...} still run; those programs only call {@link #sendMap}. Programs whose SEND
 * paragraph also returns throw {@link #returnToCics()}.
 */
abstract class OnlineSupport implements OnlineProgram {

    /** COTTL01Y. */
    static final String CCDA_TITLE01 = "      AWS Mainframe Modernization       ";
    static final String CCDA_TITLE02 = "              CardDemo                  ";
    /** CSMSG01Y. */
    static final String CCDA_MSG_THANK_YOU = "Thank you for using CardDemo application...";
    static final String CCDA_MSG_INVALID_KEY = "Invalid key pressed. Please see below...";

    final String wsPgmname;
    final String wsTranid;
    final SymbolicMap map;
    final Rec commarea;
    Task task;
    String wsMessage = "";
    boolean errFlg;

    OnlineSupport(String program, String transid, String mapset, Layout commareaLayout) {
        this.wsPgmname = program;
        this.wsTranid = transid;
        this.map = new SymbolicMap(BmsParser.mapset(mapset));
        this.commarea = Rec.workingStorage(commareaLayout);
    }

    OnlineSupport(String program, String transid, String mapset) {
        this(program, transid, mapset, Cocom01y.LAYOUT);
    }

    @Override
    public final void run(Task t) {
        task = t;
        procedureDivision();
        throw returnToCics();
    }

    /** MAIN-PARA up to the final EXEC CICS RETURN. */
    abstract void procedureDivision();

    /** EIBCALEN = 0. */
    boolean noCommarea() {
        return task.commarea() == null;
    }

    /** MOVE DFHCOMMAREA(1:EIBCALEN) TO CARDDEMO-COMMAREA. */
    void loadCommarea() {
        commarea.raw(task.commarea());
    }

    /** CDEMO-PGM-REENTER. */
    boolean reenter() {
        return commarea.text(Cocom01y.CDEMO_PGM_CONTEXT).equals("1");
    }

    void setReenter() {
        commarea.num(Cocom01y.CDEMO_PGM_CONTEXT, 1);
    }

    /** EXEC CICS RETURN TRANSID(WS-TRANID) COMMAREA(CARDDEMO-COMMAREA). */
    Task.Exit returnToCics() {
        return task.returnTransid(wsTranid, commarea.raw());
    }

    /** RETURN-TO-PREV-SCREEN. */
    Task.Exit returnToPrevScreen() {
        if (Text.isBlank(commarea.text(Cocom01y.CDEMO_TO_PROGRAM))) {
            commarea.text(Cocom01y.CDEMO_TO_PROGRAM, "COSGN00C");
        }
        commarea.text(Cocom01y.CDEMO_FROM_TRANID, wsTranid);
        commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, wsPgmname);
        commarea.num(Cocom01y.CDEMO_PGM_CONTEXT, 0);
        return task.xctl(commarea.text(Cocom01y.CDEMO_TO_PROGRAM), commarea.raw());
    }

    /** MOVE {@code program} TO CDEMO-TO-PROGRAM, PERFORM RETURN-TO-PREV-SCREEN. */
    Task.Exit returnTo(String program) {
        commarea.text(Cocom01y.CDEMO_TO_PROGRAM, program);
        return returnToPrevScreen();
    }

    /** PF3 in the programs that go back to the caller, or to {@code fallback} when there is none. */
    Task.Exit returnToCaller(String fallback) {
        String from = commarea.text(Cocom01y.CDEMO_FROM_PROGRAM);
        return returnTo(Text.isBlank(from) ? fallback : from);
    }

    /** POPULATE-HEADER-INFO. */
    void populateHeaderInfo() {
        String now = task.clock().currentDate();
        map.set("TITLE01", CCDA_TITLE01);
        map.set("TITLE02", CCDA_TITLE02);
        map.set("TRNNAME", wsTranid);
        map.set("PGMNAME", wsPgmname);
        map.set("CURDATE", now.substring(4, 6) + "/" + now.substring(6, 8) + "/" + now.substring(2, 4));
        map.set("CURTIME", now.substring(8, 10) + ":" + now.substring(10, 12) + ":" + now.substring(12, 14));
    }

    /** SEND-xxx-SCREEN: header, WS-MESSAGE and EXEC CICS SEND MAP. */
    void sendMap(boolean erase) {
        populateHeaderInfo();
        map.set("ERRMSG", wsMessage);
        task.sendMap(map, erase);
    }

    void sendMap() {
        sendMap(true);
    }

    /** RECEIVE-xxx-SCREEN. The programs do not check the response. */
    Resp receiveMap() {
        return task.receiveMap(map);
    }

    /** MOVE 'Y' TO WS-ERR-FLG, the message to WS-MESSAGE and -1 to the length item of {@code field}. */
    void error(String field, String message) {
        errFlg = true;
        wsMessage = message;
        if (field != null) {
            map.cursor(field);
        }
    }
}
