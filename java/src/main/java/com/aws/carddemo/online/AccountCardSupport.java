package com.aws.carddemo.online;

import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cics.Task;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Rec;

/**
 * Working storage and paragraphs shared by the account and card programs COACTVWC, COACTUPC,
 * COCRDLIC, COCRDSLC and COCRDUPC: CC-WORK-AREA (CVCRD01Y), WS-THIS-PROGCOMMAREA behind
 * CARDDEMO-COMMAREA, WS-RETURN-MSG and WS-INFO-MSG, and the PF3 transfer.
 */
abstract class AccountCardSupport extends OnlineSupport {

    static final String LIT_MENUPGM = "COMEN01C";
    static final String LIT_MENUTRANID = "CM00";
    static final String LIT_CCLISTPGM = "COCRDLIC";
    static final String LIT_CCLISTMAPSET = "COCRDLI";
    static final String NO_INPUT_RECEIVED = "No input received";

    /** A WS-EDIT-xxx-FLAG item. */
    enum Flag { UNSET, BLANK, NOT_OK, VALID }

    final Rec prog;
    /** CC-ACCT-ID and CC-CARD-NUM. */
    String ccAcctId = " ".repeat(11);
    String ccCardNum = " ".repeat(16);
    /** CCARD-AID, after PF13 to PF24 are folded and keys the program does not accept become ENTER. */
    Aid ccardAid;
    String wsInfoMsg = "";
    boolean inputError;
    /** WS-EDIT-ACCT-FLAG and WS-EDIT-CARD-FLAG: BLANK is VALUE ' ', so INITIALIZE leaves them BLANK. */
    Flag acctFilter = Flag.BLANK;
    Flag cardFilter = Flag.BLANK;

    private final String mapset;

    AccountCardSupport(String program, String transid, String mapset, Layout progCommarea) {
        super(program, transid, mapset);
        this.mapset = mapset;
        this.prog = Rec.workingStorage(progCommarea);
    }

    /** WS-RETURN-MSG-OFF. */
    boolean returnMsgOff() {
        return Text.isSpaces(wsMessage);
    }

    /** MOVE or STRING INTO WS-RETURN-MSG, PIC X(75). */
    void returnMsg(String message) {
        wsMessage = Text.move(message, 75).stripTrailing();
    }

    /** IF WS-RETURN-MSG-OFF ... END-IF. */
    void firstMsg(String message) {
        if (returnMsgOff()) {
            returnMsg(message);
        }
    }

    /** The commarea of both parts; a caller that passes only CARDDEMO-COMMAREA leaves the second part blank. */
    void loadBothCommareas() {
        String passed = task.commarea();
        commarea.raw(passed);
        prog.raw(passed.length() > 160 ? passed.substring(160) : "");
    }

    /** COMMON-RETURN. */
    @Override
    Task.Exit returnToCics() {
        return task.returnTransid(wsTranid, commarea.raw() + prog.raw());
    }

    /** CDEMO-PGM-ENTER. */
    void setEnter() {
        commarea.num(Cocom01y.CDEMO_PGM_CONTEXT, 0);
    }

    boolean from(String program) {
        return commarea.text(Cocom01y.CDEMO_FROM_PROGRAM).equals(program);
    }

    boolean lastMapset(String name) {
        return commarea.text(Cocom01y.CDEMO_LAST_MAPSET).equals(Text.move(name, 7));
    }

    /** WHEN CCARD-AID-PFK03: back to the calling program, or to the main menu. */
    Task.Exit exitToCaller() {
        String tranid = commarea.text(Cocom01y.CDEMO_FROM_TRANID);
        String program = commarea.text(Cocom01y.CDEMO_FROM_PROGRAM);
        return transfer(Text.isBlank(program) ? LIT_MENUPGM : program, Text.isBlank(tranid) ? LIT_MENUTRANID : tranid);
    }

    /** Sets the FROM, LAST and context items of the commarea for {@code program} and transfers control to it. */
    Task.Exit transfer(String program, String tranid) {
        commarea.text(Cocom01y.CDEMO_TO_TRANID, tranid);
        commarea.text(Cocom01y.CDEMO_TO_PROGRAM, program);
        commarea.text(Cocom01y.CDEMO_FROM_TRANID, wsTranid);
        commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, wsPgmname);
        commarea.text(Cocom01y.CDEMO_USER_TYPE, "U");
        setEnter();
        commarea.text(Cocom01y.CDEMO_LAST_MAPSET, mapset);
        commarea.text(Cocom01y.CDEMO_LAST_MAP, map.definition().map());
        return task.xctl(program, commarea.raw());
    }

    /** WS-FILE-ERROR-MESSAGE. */
    static String fileError(String operation, CicsFile file, Resp resp) {
        return "File Error: " + Text.move(operation, 8) + " on " + Text.move(file.name(), 9) + " returned RESP " + respX(resp.code())
                + ",RESP2 " + respX(resp.code2());
    }

    /** MOVE WS-RESP-CD (PIC S9(9) COMP) TO ERROR-RESP (PIC X(10)). */
    static String respX(int code) {
        return String.format("%09d ", code);
    }

    /** The screen item, or LOW-VALUES when it is blank or '*'. */
    String received(String field) {
        String value = map.get(field);
        return Text.isSpaces(value) || value.stripTrailing().equals("*") ? Text.lowValues(value.length()) : value;
    }

    /** {@code CC-ACCT-ID-N EQUAL ZEROS} and the like, for an item that may hold any characters. */
    static boolean isZero(String item) {
        return Zoned.lowOrderDigits(item).signum() == 0;
    }

    /** MOVE WS-INFO-MSG and WS-RETURN-MSG to the map; the map itself is sent by {@link #sendScreen}. */
    void setMessages() {
        map.set("INFOMSG", wsInfoMsg);
        map.set("ERRMSG", wsMessage);
    }

    /** The attribute of a message or key legend that becomes visible. It stays protected. */
    static final FieldAttribute SHOWN = FieldAttribute.DFHBMASB;

    /** SEND-SCREEN: the header was set by SCREEN-INIT. */
    void sendScreen() {
        task.sendMap(map, true);
    }

    /** SCREEN-INIT. */
    void screenInit() {
        map.lowValues();
        populateHeaderInfo();
    }

    FileControl.Read read(CicsFile file, String key) {
        return task.files().read(file, key);
    }
}
