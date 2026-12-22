package com.aws.carddemo.online;

import com.aws.carddemo.cics.Browse;
import com.aws.carddemo.cics.CicsFile;
import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cics.Task;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;

/**
 * The common structure of the list programs COTRN00C and COUSR00C, which differ only in the
 * file, the field names and the messages: ten records per page, PF7 backward, PF8 forward.
 *
 * <p>SEND does not return to CICS, so a message set while the page is read is sent at once and
 * the page is sent after it. When STARTBR finds no record (an empty file, or a start key after
 * the last one) the programs still reach ENDBR, which ends the task with AEIP.
 */
abstract class ListSupport extends OnlineSupport {

    static final int PAGE_SIZE = 10;
    static final String HIGH_VALUES = "\u00ff";

    private final CicsFile file;
    final Cocom01y.Paging paging;
    /** TRNIDIN or USRIDIN: the start key typed by the user. */
    private final String searchField;
    /** TRNID or USRID: prefix of the key column. */
    private final String keyColumn;
    private final String lookupError;

    private boolean eof;
    private boolean sendErase = true;
    /** RIDFLD: TRAN-ID or SEC-USR-ID. */
    private String key = "";
    private Browse browse;

    ListSupport(String program, String transid, String mapset, Cocom01y.Paging paging, CicsFile file, String searchField,
            String keyColumn, String lookupError) {
        super(program, transid, mapset, paging.layout);
        this.paging = paging;
        this.file = file;
        this.searchField = searchField;
        this.keyColumn = keyColumn;
        this.lookupError = lookupError;
    }

    /** PF3 target. */
    abstract String previousProgram();

    /** The XCTL for a selection character, or null when it is not valid. */
    abstract String programFor(String selection);

    abstract String invalidSelectionMessage();

    /** Message when the start key is not acceptable, or null. */
    abstract String checkSearchKey(String value);

    /** INTO the record area. */
    abstract void record(String data);

    /** POPULATE-xxx-DATA for every column except the key. */
    abstract void populate(int row);

    /** INITIALIZE-xxx-DATA for every column except the key. */
    abstract void clear(int row);

    static String two(int row) {
        return row < 10 ? "0" + row : "" + row;
    }

    @Override
    void procedureDivision() {
        map.cursor(searchField);
        if (noCommarea()) {
            throw returnTo("COSGN00C");
        }
        loadCommarea();
        if (!reenter()) {
            setReenter();
            map.lowValues();
            processEnterKey();
            sendListScreen();
            return;
        }
        receiveMap();
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> throw returnTo(previousProgram());
            case PF7 -> processPf7Key();
            case PF8 -> processPf8Key();
            default -> {
                error(searchField, CCDA_MSG_INVALID_KEY);
                sendListScreen();
            }
        }
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        commarea.text(paging.selectionFlag, "");
        commarea.text(paging.selected, "");
        for (int row = 1; row <= PAGE_SIZE; row++) {
            if (!map.isBlank("SEL00" + two(row))) {
                commarea.text(paging.selectionFlag, map.get("SEL00" + two(row)));
                commarea.text(paging.selected, map.get(keyColumn + two(row)));
                break;
            }
        }
        String selection = commarea.text(paging.selectionFlag);
        if (!Text.isBlank(selection) && !Text.isBlank(commarea.text(paging.selected))) {
            String program = programFor(selection);
            if (program != null) {
                throw transferTo(program);
            }
            wsMessage = invalidSelectionMessage();
        }
        if (map.isBlank(searchField)) {
            key = Text.lowValues(file.dataSet().keyLength());
        } else {
            String message = checkSearchKey(map.get(searchField));
            if (message == null) {
                key = map.get(searchField);
            } else {
                error(searchField, message);
                sendListScreen();
            }
        }
        map.cursor(searchField);
        commarea.num(paging.pageNum, 0);
        processPageForward();
        if (!errFlg) {
            map.set(searchField, "");
        }
    }

    private Task.Exit transferTo(String program) {
        commarea.text(Cocom01y.CDEMO_TO_PROGRAM, program);
        return returnToPrevScreen();
    }

    /** PROCESS-PF7-KEY. */
    private void processPf7Key() {
        String first = commarea.text(paging.first);
        key = Text.isBlank(first) ? Text.lowValues(first.length()) : first;
        nextPage(true);
        map.cursor(searchField);
        if (pageNum() > 1) {
            processPageBackward();
        } else {
            wsMessage = "You are already at the top of the page...";
            sendErase = false;
            sendListScreen();
        }
    }

    /** PROCESS-PF8-KEY. */
    private void processPf8Key() {
        String last = commarea.text(paging.last);
        key = Text.isBlank(last) ? HIGH_VALUES.repeat(last.length()) : last;
        map.cursor(searchField);
        if (nextPage()) {
            processPageForward();
        } else {
            wsMessage = "You are already at the bottom of the page...";
            sendErase = false;
            sendListScreen();
        }
    }

    /** PROCESS-PAGE-FORWARD. */
    private void processPageForward() {
        startBrowse();
        if (errFlg) {
            return;
        }
        switch (task.aid()) {
            case ENTER, PF7, PF3 -> { }
            default -> readNext();
        }
        initializeRows();
        int wsIdx = 1;
        while (wsIdx < 11 && more()) {
            readNext();
            if (more()) {
                populateRow(wsIdx);
                wsIdx++;
            }
        }
        if (more()) {
            commarea.num(paging.pageNum, pageNum() + 1);
            readNext();
            nextPage(more());
        } else {
            nextPage(false);
            if (wsIdx > 1) {
                commarea.num(paging.pageNum, pageNum() + 1);
            }
        }
        browse.end();
        map.set("PAGENUM", commarea.text(paging.pageNum));
        map.set(searchField, "");
        sendListScreen();
    }

    /** PROCESS-PAGE-BACKWARD. */
    private void processPageBackward() {
        startBrowse();
        if (errFlg) {
            return;
        }
        switch (task.aid()) {
            case ENTER, PF8 -> { }
            default -> readPrev();
        }
        initializeRows();
        int wsIdx = 10;
        while (wsIdx > 0 && more()) {
            readPrev();
            if (more()) {
                populateRow(wsIdx);
                wsIdx--;
            }
        }
        if (more()) {
            readPrev();
            if (nextPage()) {
                commarea.num(paging.pageNum, more() && pageNum() > 1 ? pageNum() - 1 : 1);
            }
        }
        browse.end();
        map.set("PAGENUM", commarea.text(paging.pageNum));
        sendListScreen();
    }

    private boolean more() {
        return !eof && !errFlg;
    }

    private long pageNum() {
        return commarea.num(paging.pageNum).longValueExact();
    }

    private boolean nextPage() {
        return commarea.text(paging.nextPageFlag).equals("Y");
    }

    private void nextPage(boolean yes) {
        commarea.text(paging.nextPageFlag, yes ? "Y" : "N");
    }

    private void initializeRows() {
        if (more()) {
            for (int row = 1; row <= PAGE_SIZE; row++) {
                map.set(keyColumn + two(row), "");
                clear(row);
            }
        }
    }

    private void populateRow(int row) {
        map.set(keyColumn + two(row), key);
        populate(row);
        if (row == 1) {
            commarea.text(paging.first, key);
        } else if (row == PAGE_SIZE) {
            commarea.text(paging.last, key);
        }
    }

    private void sendListScreen() {
        sendMap(sendErase);
    }

    /** STARTBR-xxx-FILE. */
    private void startBrowse() {
        browse = task.files().startBrowse(file, key);
        switch (browse.startResp()) {
            case NORMAL -> { }
            case NOTFND -> endOfFile("You are at the top of the page...");
            default -> lookupFailed();
        }
    }

    /** READNEXT-xxx-FILE. */
    private void readNext() {
        read(browse.readNext(), "You have reached the bottom of the page...");
    }

    /** READPREV-xxx-FILE. */
    private void readPrev() {
        read(browse.readPrev(), "You have reached the top of the page...");
    }

    private void read(FileControl.Read read, String endMessage) {
        if (read.resp() == Resp.NORMAL) {
            record(read.record());
            key = FileControl.keyOf(file, read.record());
        } else if (read.resp() == Resp.ENDFILE) {
            endOfFile(endMessage);
        } else {
            lookupFailed();
        }
    }

    private void endOfFile(String message) {
        eof = true;
        wsMessage = message;
        map.cursor(searchField);
        sendListScreen();
    }

    private void lookupFailed() {
        error(searchField, lookupError);
        sendListScreen();
    }
}
